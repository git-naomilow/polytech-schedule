package kz.polytech.schedule.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kz.polytech.schedule.data.AppStorage
import kz.polytech.schedule.model.*
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val RU = Locale("ru")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: ScheduleViewModel) {
    val state by vm.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.syncStatusMessage) {
        state.syncStatusMessage?.let {
            snackbar.showSnackbar(it)
            vm.clearSyncMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(PolytechData.GROUP_NAME, fontWeight = FontWeight.SemiBold)
                        Text(
                            formatDateLong(state.todayDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(12.dp).size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(onClick = { vm.syncFromTelegram(forceReparse = false) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Обновить из ТГК")
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Настройки")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { NowCard(state.todayMoment) }

            item {
                WeekDaySelector(
                    today = state.todayDate,
                    selected = state.selectedDate,
                    onSelect = vm::selectDate
                )
            }

            item {
                ChangesInfoRow(
                    record = state.changesRecordForSelectedDate,
                    changesCount = state.teacherSummaryForSelectedDate.size,
                    onOpenSummary = vm::openTeacherSummaryForSelectedDate,
                    onOpenSheet = { showSheet = true },
                    hasSheet = state.cachedSheetFile != null
                )
            }

            val pairs = state.pairsForSelectedDate
            if (pairs.isEmpty()) {
                item {
                    EmptyDay(state.selectedDate)
                }
            } else {
                items(pairs, key = { it.pairNumber }) { item ->
                    val isNow = state.selectedDate == state.todayDate &&
                        (state.todayMoment as? CurrentMomentState.InClass)?.current?.pairNumber == item.pairNumber
                    PairRow(item, isNow)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (state.showTeacherSummaryDialog) {
        TeacherSummaryDialog(
            date = state.summaryDialogDate,
            lines = state.summaryDialogLines,
            lineup = state.summaryDialogLineup,
            onDismiss = vm::dismissTeacherSummaryDialog
        )
    }

    if (showSettings) {
        SettingsSheet(
            bell = state.bellSettings,
            geminiKey = state.geminiApiKey,
            onBellChange = vm::updateBellSettings,
            onKeyChange = vm::updateGeminiApiKey,
            onForceReparse = {
                vm.syncFromTelegram(forceReparse = true)
                showSettings = false
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showSheet && state.cachedSheetFile != null) {
        SheetImageDialog(state.cachedSheetFile!!) { showSheet = false }
    }
}

// ---------------------------------------------------------------- Hero card

@Composable
private fun NowCard(moment: CurrentMomentState) {
    val cs = MaterialTheme.colorScheme
    val (container, onContainer) = when (moment) {
        is CurrentMomentState.InClass -> cs.primaryContainer to cs.onPrimaryContainer
        is CurrentMomentState.OnBreak, is CurrentMomentState.BeforeClasses ->
            cs.secondaryContainer to cs.onSecondaryContainer
        else -> cs.surfaceVariant to cs.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = onContainer),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(24.dp)) {
            when (moment) {
                is CurrentMomentState.InClass -> {
                    val p = moment.current
                    Label("Сейчас идёт")
                    Text(
                        "${p.pairNumber} пара",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    PairDetails(p)
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { moment.progressFraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "До конца ${formatMinutes(moment.minutesRemaining)} · ${p.timeSlot.formatRange()}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    moment.nextPair?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Дальше: ${it.pairNumber} пара — ${it.teacherSurname}, ${it.room}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                is CurrentMomentState.OnBreak -> {
                    Label(if (moment.isWindow) "Окно" else "Перемена")
                    Text(
                        "До ${moment.nextPair.pairNumber} пары",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        formatMinutes(moment.minutesUntilStart),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    PairDetails(moment.nextPair)
                }

                is CurrentMomentState.BeforeClasses -> {
                    Label("Пары ещё не начались")
                    Text(
                        "До ${moment.firstPair.pairNumber} пары",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        formatMinutes(moment.minutesUntilStart),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    PairDetails(moment.firstPair)
                }

                is CurrentMomentState.ClassesFinished -> {
                    Label("На сегодня всё")
                    Text("Пары закончились", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    moment.lastFinishedPair?.let {
                        Text(
                            "Последней была ${it.pairNumber} пара (до ${it.timeSlot.end})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                CurrentMomentState.DayOffNoClasses -> {
                    Label("Сегодня")
                    Text("Пар нет", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Отдыхай 🙂", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun PairDetails(p: ResolvedPairItem) {
    Text(
        p.subjectTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        IconText(if (p.isOnline) Icons.Outlined.Wifi else Icons.Outlined.MeetingRoom, p.room.ifBlank { "—" })
        IconText(Icons.Outlined.Person, p.teacherFull.ifBlank { "—" })
    }
    p.changeBadgeText?.let {
        Spacer(Modifier.height(8.dp))
        ChangeBadge(p.changeType, it)
    }
}

@Composable
private fun IconText(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------- Days row

@Composable
private fun WeekDaySelector(today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    // Пн–Пт текущей недели; в выходные показываем следующую неделю
    val monday = if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) {
        today.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY))
    } else {
        today.with(DayOfWeek.MONDAY)
    }
    val days = (0..4).map { monday.plusDays(it.toLong()) }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        days.forEach { d ->
            val short = d.dayOfWeek.getDisplayName(TextStyle.SHORT, RU).replaceFirstChar { it.uppercase() }
            FilterChip(
                selected = d == selected,
                onClick = { onSelect(d) },
                label = {
                    Text(if (d == today) "$short · сегодня" else "$short ${d.dayOfMonth}")
                }
            )
        }
    }
}

// ---------------------------------------------------------------- Changes info

@Composable
private fun ChangesInfoRow(
    record: DayChangesRecord?,
    changesCount: Int,
    onOpenSummary: () -> Unit,
    onOpenSheet: () -> Unit,
    hasSheet: Boolean
) {
    OutlinedCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (record == null) Icons.Outlined.CloudOff else Icons.Outlined.EventNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        record == null -> "Изменений из ТГК пока нет"
                        changesCount == 0 -> "Для группы изменений нет"
                        else -> "Изменений: $changesCount"
                    },
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (record == null) "Показано основное расписание"
                    else "Пост №${record.postId} в @${PolytechData.TELEGRAM_CHANNEL}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (record != null && changesCount > 0) {
                IconButton(onClick = onOpenSummary) {
                    Icon(Icons.Outlined.Campaign, contentDescription = "Сводка изменений")
                }
            }
            if (hasSheet) {
                IconButton(onClick = onOpenSheet) {
                    Icon(Icons.Outlined.Image, contentDescription = "Фото из ТГК")
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Pair list

@Composable
private fun PairRow(item: ResolvedPairItem, isNow: Boolean) {
    val cs = MaterialTheme.colorScheme
    val container = when {
        isNow -> cs.primaryContainer
        item.isEmptySlot -> cs.surface
        else -> cs.surfaceContainerLow
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(
                    if (item.isCancelled || item.isEmptySlot) cs.surfaceVariant else cs.primary
                ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${item.pairNumber}",
                    color = if (item.isCancelled || item.isEmptySlot) cs.onSurfaceVariant else cs.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.timeSlot.formatRange(),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
                if (item.isEmptySlot) {
                    Text("Окно", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
                } else {
                    Text(
                        item.shortTitle,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (item.isCancelled) TextDecoration.LineThrough else null,
                        color = if (item.isCancelled) cs.onSurfaceVariant else cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (item.isCancelled) item.teacherFull
                        else "${item.teacherFull} · ${item.room}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textDecoration = if (item.isCancelled) TextDecoration.LineThrough else null
                    )
                    item.changeBadgeText?.let {
                        Spacer(Modifier.height(6.dp))
                        ChangeBadge(item.changeType, it)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeBadge(type: ChangeType, text: String) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (type) {
        ChangeType.CANCELLED -> Triple(cs.errorContainer, cs.onErrorContainer, Icons.Outlined.EventBusy)
        ChangeType.ONLINE -> Triple(cs.tertiaryContainer, cs.onTertiaryContainer, Icons.Outlined.Wifi)
        ChangeType.REPLACED -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, Icons.Outlined.SwapHoriz)
        ChangeType.ADDED -> Triple(cs.primaryContainer, cs.onPrimaryContainer, Icons.Outlined.AddCircleOutline)
        ChangeType.ROOM_CHANGED -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, Icons.Outlined.MeetingRoom)
        ChangeType.NONE -> Triple(cs.surfaceVariant, cs.onSurfaceVariant, Icons.Outlined.Info)
    }
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(8.dp)) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun EmptyDay(date: LocalDate) {
    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
        Text(
            "${formatDateLong(date)}: пар нет",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- Morning dialog

@Composable
private fun TeacherSummaryDialog(
    date: LocalDate,
    lines: List<String>,
    lineup: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Campaign, contentDescription = null) },
        title = { Text(if (date == LocalDate.now()) "Что сегодня поменяли" else "Изменения на ${formatDateLong(date)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lines.isEmpty()) {
                    Text("Для ${PolytechData.GROUP_NAME} изменений нет — всё по основному расписанию.")
                } else {
                    lines.forEach { line ->
                        Row {
                            Text("•  ", fontWeight = FontWeight.Bold)
                            Text(line, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                if (lineup.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Итого по парам:", style = MaterialTheme.typography.labelLarge)
                    lineup.forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Понятно") } }
    )
}

// ---------------------------------------------------------------- Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    bell: BellSettings,
    geminiKey: String,
    onBellChange: (BellSettings) -> Unit,
    onKeyChange: (String) -> Unit,
    onForceReparse: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Длительность пар", style = MaterialTheme.typography.titleLarge)

            val modes = listOf(DurationMode.MIN_90 to "90 мин", DurationMode.MIN_60 to "60 мин", DurationMode.CUSTOM to "Custom")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = bell.mode == mode,
                        onClick = { onBellChange(bell.copy(mode = mode)) },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size)
                    ) { Text(label) }
                }
            }

            if (bell.mode == DurationMode.CUSTOM) {
                Text("Длина пары: ${bell.customDurationMinutes} мин", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = bell.customDurationMinutes.toFloat(),
                    onValueChange = { onBellChange(bell.copy(customDurationMinutes = (it / 5).toInt() * 5)) },
                    valueRange = 30f..120f,
                    steps = 17
                )
                Text(
                    "Начало 1 пары: %02d:%02d".format(bell.customFirstStartHour, bell.customFirstStartMinute),
                    style = MaterialTheme.typography.bodyLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-30, -10, +10, +30).forEach { delta ->
                        OutlinedButton(onClick = {
                            val total = (bell.customFirstStartHour * 60 + bell.customFirstStartMinute + delta)
                                .coerceIn(6 * 60, 14 * 60)
                            onBellChange(bell.copy(customFirstStartHour = total / 60, customFirstStartMinute = total % 60))
                        }) { Text(if (delta > 0) "+$delta" else "$delta") }
                    }
                }
            }

            // Превью звонков
            val slots = PolytechData.buildTimeSlots(bell)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slots.forEach {
                        Row {
                            Text("${it.pairNumber} пара", Modifier.width(72.dp), fontWeight = FontWeight.Medium)
                            Text(it.formatRange())
                        }
                    }
                }
            }

            HorizontalDivider()

            Text("Распознавание изменений", style = MaterialTheme.typography.titleLarge)
            Text(
                "По умолчанию фото из ТГК распознаётся прямо на телефоне (офлайн OCR). " +
                    "Можно указать ключ Gemini API — тогда будет использоваться нейросеть (точнее на кривых фото).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            var keyDraft by remember { mutableStateOf(geminiKey) }
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text("Gemini API key (необязательно)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    if (keyDraft != geminiKey) {
                        IconButton(onClick = { onKeyChange(keyDraft) }) {
                            Icon(Icons.Outlined.Check, contentDescription = "Сохранить")
                        }
                    }
                }
            )
            FilledTonalButton(onClick = onForceReparse, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Sync, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Перераспознать посты из ТГК")
            }

            val ctx = LocalContext.current
            val versionLabel = remember(ctx) {
                runCatching {
                    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
                }.getOrNull() ?: "?"
            }
            Text(
                "PolySchedule v$versionLabel · парсер v${AppStorage.PARSER_VERSION}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

// ---------------------------------------------------------------- Sheet image

@Composable
private fun SheetImageDialog(file: File, onDismiss: () -> Unit) {
    val bmp = remember(file) { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.fillMaxSize()) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Изменения из ТГК",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                translationX = offset.x; translationY = offset.y
                            }
                    )
                }
                FilledTonalIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
                ) { Icon(Icons.Outlined.Close, contentDescription = "Закрыть") }
            }
        }
    }
}

// ---------------------------------------------------------------- utils

private fun formatDateLong(d: LocalDate): String {
    val dow = d.dayOfWeek.getDisplayName(TextStyle.FULL, RU).replaceFirstChar { it.uppercase() }
    val month = d.month.getDisplayName(TextStyle.FULL, RU)
    return "$dow, ${d.dayOfMonth} $month"
}

private fun formatMinutes(total: Long): String {
    val h = total / 60
    val m = total % 60
    return when {
        h > 0 && m > 0 -> "$h ч $m мин"
        h > 0 -> "$h ч"
        else -> "$m мин"
    }
}
