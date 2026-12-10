package kz.polytech.schedule.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kz.polytech.schedule.data.AppStorage
import kz.polytech.schedule.model.BellSettings
import kz.polytech.schedule.model.ChangeType
import kz.polytech.schedule.model.CountdownFormat
import kz.polytech.schedule.model.CurrentMomentState
import kz.polytech.schedule.model.DayChangesRecord
import kz.polytech.schedule.model.DurationMode
import kz.polytech.schedule.model.PairTimeSlot
import kz.polytech.schedule.model.PolytechData
import kz.polytech.schedule.model.ResolvedPairItem
import kz.polytech.schedule.ui.theme.AccentTheme
import kz.polytech.schedule.ui.theme.AppFont
import kz.polytech.schedule.ui.theme.appFontFamily
import kz.polytech.schedule.widget.WidgetFormatters
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private val RU = Locale("ru")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: ScheduleViewModel) {
    val state by vm.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(state.syncStatusMessage) {
        state.syncStatusMessage?.let {
            snackbar.showSnackbar(it)
            vm.clearSyncMessage()
        }
    }

    val bellBadgeLabel = when (state.bellSettings.mode) {
        DurationMode.MIN_90 -> "90 мин"
        DurationMode.MIN_60 -> "60 мин"
        DurationMode.CUSTOM -> "${state.bellSettings.customDurationMinutes} мин"
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = cs.surface,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cs.surface,
                    scrolledContainerColor = cs.surfaceContainer
                ),
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = PolytechData.GROUP_NAME,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = cs.surfaceContainerHigh,
                                contentColor = cs.onSurfaceVariant,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = bellBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = formatDateLong(state.selectedDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (state.isSyncing) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    } else {
                        IconButton(onClick = { vm.syncFromTelegram(forceReparse = false) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Обновить из ТГК")
                        }
                    }
                    FilledTonalIconButton(
                        onClick = { showSettings = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.surfaceContainerHigh,
                            contentColor = cs.onSurface
                        )
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Настройки")
                    }
                    Spacer(Modifier.width(4.dp))
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        val pairs = state.pairsForSelectedDate
        val isTodaySelected = state.selectedDate == state.todayDate
        val activePairs = pairs.filter { !it.isEmptySlot && !it.isCancelled }
        val remainingPairsCount = activePairs.count { !isPairPast(it, isTodaySelected, state.nowTime) }
        val scheduleCountText = if (isTodaySelected) {
            if (remainingPairsCount > 0) "ещё ${pluralPairs(remainingPairsCount)}" else "пары закончились"
        } else {
            pluralPairs(activePairs.size)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "now_card") {
                NowCard(state.todayMoment, state.countdownFormat)
            }

            item(key = "week_selector") {
                WeekDaySelector(
                    today = state.todayDate,
                    selected = state.selectedDate,
                    datesWithChanges = state.datesWithChanges,
                    onSelect = vm::selectDate
                )
            }

            item(key = "changes_row") {
                ChangesInfoRow(
                    record = state.changesRecordForSelectedDate,
                    changesCount = state.teacherSummaryForSelectedDate.size,
                    onOpenSummary = vm::openTeacherSummaryForSelectedDate,
                    onOpenSheet = { showSheet = true },
                    hasSheet = state.cachedSheetFile != null
                )
            }

            if (pairs.isEmpty()) {
                item(key = "empty_day") {
                    val monday = targetWeekMonday(state.todayDate)
                    EmptyDay(
                        date = state.selectedDate,
                        onOpenMonday = { vm.selectDate(monday) }
                    )
                }
            } else {
                item(key = "pair_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "РАСПИСАНИЕ ДНЯ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurfaceVariant,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = scheduleCountText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurfaceVariant
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            pairs.forEachIndexed { index, item ->
                                val isNow = isTodaySelected &&
                                    (state.todayMoment as? CurrentMomentState.InClass)?.current?.pairNumber == item.pairNumber
                                val isPast = isPairPast(item, isTodaySelected, state.nowTime)
                                PairRow(
                                    item = item,
                                    isNow = isNow,
                                    isPast = isPast,
                                    shape = pairGroupShape(index, pairs.size),
                                    dateKey = state.selectedDate
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showTeacherSummaryDialog) {
        TeacherSummaryDialog(
            todayDate = state.todayDate,
            date = state.summaryDialogDate,
            postId = state.changesRecordForSelectedDate?.postId,
            lines = state.summaryDialogLines,
            hasSheet = state.cachedSheetFile != null,
            onOpenSheet = {
                vm.dismissTeacherSummaryDialog()
                showSheet = true
            },
            onDismiss = vm::dismissTeacherSummaryDialog
        )
    }

    if (showSettings) {
        SettingsSheet(
            bell = state.bellSettings,
            accentTheme = state.accentTheme,
            appFont = state.appFont,
            countdownFormat = state.countdownFormat,
            geminiKey = state.geminiApiKey,
            onBellChange = vm::updateBellSettings,
            onAccentChange = vm::updateAccentTheme,
            onAppFontChange = vm::updateAppFont,
            onCountdownFormatChange = vm::updateCountdownFormat,
            onKeyChange = vm::updateGeminiApiKey,
            onForceReparse = {
                vm.syncFromTelegram(forceReparse = true)
                showSettings = false
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showSheet && state.cachedSheetFile != null) {
        SheetImageDialog(
            file = state.cachedSheetFile!!,
            postId = state.changesRecordForSelectedDate?.postId,
            onDismiss = { showSheet = false }
        )
    }
}

// ---------------------------------------------------------------- Hero card

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NowCard(
    moment: CurrentMomentState,
    countdownFormat: CountdownFormat
) {
    val cs = MaterialTheme.colorScheme
    val cardKey = when (moment) {
        is CurrentMomentState.InClass -> "in_${moment.current.pairNumber}"
        is CurrentMomentState.OnBreak -> "break_${moment.nextPair.pairNumber}_${moment.isWindow}"
        is CurrentMomentState.BeforeClasses -> "before_${moment.firstPair.pairNumber}"
        is CurrentMomentState.ClassesFinished -> "finished"
        CurrentMomentState.DayOffNoClasses -> "dayoff"
    }

    AnimatedContent(
        targetState = cardKey,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "nowCard"
    ) { _ ->
        val m = moment
        val (container, onContainer) = when (m) {
            is CurrentMomentState.InClass -> cs.primaryContainer to cs.onPrimaryContainer
            is CurrentMomentState.OnBreak, is CurrentMomentState.BeforeClasses ->
                cs.secondaryContainer to cs.onSecondaryContainer
            else -> cs.surfaceContainerHigh to cs.onSurface
        }

        Surface(
            color = container,
            contentColor = onContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (m) {
                    is CurrentMomentState.InClass -> {
                        val p = m.current
                        val animatedProgress by animateFloatAsState(
                            targetValue = m.progressFraction.coerceIn(0f, 1f),
                            animationSpec = tween(350),
                            label = "inClassProgress"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(cs.primary)
                                )
                                Text(
                                    text = "СЕЙЧАС · ${p.pairNumber} ПАРА",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp
                                )
                            }
                            Text(
                                text = p.timeSlot.formatRange(),
                                style = MaterialTheme.typography.labelMedium,
                                color = onContainer.copy(alpha = 0.85f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = p.shortTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                val countdownText = WidgetFormatters.formatCountdown(
                                    seconds = m.secondsRemaining,
                                    minutes = m.minutesRemaining,
                                    format = countdownFormat
                                )
                                val isLong = WidgetFormatters.isLongCountdown(countdownText)
                                Text(
                                    text = countdownText,
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = if (isLong) 22.sp else 28.sp,
                                        lineHeight = if (isLong) 26.sp else 32.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "до конца",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RoomPill(
                                room = p.room,
                                isOnline = p.isOnline,
                                containerColor = cs.primary,
                                contentColor = cs.onPrimary,
                                showRoomIcon = true
                            )
                            MetaPill(
                                icon = Icons.Outlined.Person,
                                text = p.teacherFull.ifBlank { "—" },
                                containerColor = onContainer.copy(alpha = 0.10f),
                                contentColor = onContainer
                            )
                            if (p.changeType != ChangeType.ONLINE) {
                                p.changeBadgeText?.let { ChangeBadge(p.changeType, it) }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(onContainer.copy(alpha = 0.14f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.03f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(cs.primary)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 3.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(cs.primary.copy(alpha = 0.7f))
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val nextHint = m.nextPair?.let {
                                    val nextLoc = if (it.isOnline) "онлайн" else formatRoomBadgeText(it.room)
                                    "Дальше: ${it.pairNumber} пара · ${it.teacherSurname}, $nextLoc"
                                } ?: "Дальше: пары закончились"
                                Text(
                                    text = nextHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${(animatedProgress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = onContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    is CurrentMomentState.OnBreak -> {
                        UpcomingMomentContent(
                            label = if (m.isWindow) "ОКНО" else "ПЕРЕМЕНА",
                            showClockIcon = true,
                            minutesUntilStart = m.minutesUntilStart,
                            secondsUntilStart = m.secondsUntilStart,
                            countdownFormat = countdownFormat,
                            pair = m.nextPair,
                            onContainer = onContainer
                        )
                    }

                    is CurrentMomentState.BeforeClasses -> {
                        UpcomingMomentContent(
                            label = "ДО НАЧАЛА ПАР",
                            showClockIcon = false,
                            minutesUntilStart = m.minutesUntilStart,
                            secondsUntilStart = m.secondsUntilStart,
                            countdownFormat = countdownFormat,
                            pair = m.firstPair,
                            onContainer = onContainer
                        )
                    }

                    is CurrentMomentState.ClassesFinished -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "НА СЕГОДНЯ ВСЁ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurfaceVariant,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = "Пары закончились",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                m.lastFinishedPair?.let {
                                    Text(
                                        text = "Последней была ${it.pairNumber} пара · до ${formatTime(it.timeSlot.end)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = cs.onPrimaryContainer
                                )
                            }
                        }
                    }

                    CurrentMomentState.DayOffNoClasses -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "СЕГОДНЯ · ВЫХОДНОЙ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurfaceVariant,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = "Пар нет",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Text(
                                    text = "Можно спокойно отдохнуть",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Weekend,
                                    contentDescription = null,
                                    tint = cs.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpcomingMomentContent(
    label: String,
    showClockIcon: Boolean,
    minutesUntilStart: Long,
    secondsUntilStart: Long,
    countdownFormat: CountdownFormat,
    pair: ResolvedPairItem,
    onContainer: Color
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showClockIcon) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = onContainer.copy(alpha = 0.85f)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = onContainer.copy(alpha = 0.85f),
                letterSpacing = 0.6.sp
            )
        }
        Surface(
            color = cs.surfaceContainerLowest,
            contentColor = cs.onSurface,
            shape = CircleShape
        ) {
            Text(
                text = "${pair.pairNumber} пара · ${formatStartTime(pair.timeSlot)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "Начнётся через",
            style = MaterialTheme.typography.labelMedium,
            color = onContainer.copy(alpha = 0.8f)
        )
        Text(
            text = WidgetFormatters.formatCountdown(
                seconds = secondsUntilStart,
                minutes = minutesUntilStart,
                format = countdownFormat
            ),
            style = MaterialTheme.typography.displaySmall,
            maxLines = 1,
            softWrap = false
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = pair.shortTitle,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoomPill(
                room = pair.room,
                isOnline = pair.isOnline,
                containerColor = cs.surfaceContainerLowest,
                contentColor = cs.onSurface,
                showRoomIcon = true
            )
            MetaPill(
                icon = Icons.Outlined.Person,
                text = pair.teacherFull.ifBlank { "—" },
                containerColor = onContainer.copy(alpha = 0.08f),
                contentColor = onContainer
            )
            if (pair.changeType != ChangeType.ONLINE) {
                pair.changeBadgeText?.let { ChangeBadge(pair.changeType, it) }
            }
        }
    }
}

@Composable
private fun RoomPill(
    room: String,
    isOnline: Boolean,
    containerColor: Color,
    contentColor: Color,
    showRoomIcon: Boolean
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isOnline && showRoomIcon) {
                Icon(
                    imageVector = Icons.Outlined.MeetingRoom,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = if (isOnline) "онлайн" else formatRoomBadgeText(room),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MetaPill(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------- Days row

@Composable
private fun WeekDaySelector(
    today: LocalDate,
    selected: LocalDate,
    datesWithChanges: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit
) {
    val monday = targetWeekMonday(today)
    val days = (0..4).map { monday.plusDays(it.toLong()) }
    val cs = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { d ->
            val isSelected = d == selected
            val isToday = d == today
            val hasChanges = d in datesWithChanges
            val short = d.dayOfWeek.getDisplayName(TextStyle.SHORT, RU)
                .replaceFirstChar { it.uppercase() }

            val bg by animateColorAsState(
                targetValue = if (isSelected) cs.primary else cs.surfaceContainerLow,
                animationSpec = tween(180),
                label = "dayBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) cs.onPrimary else cs.onSurface,
                animationSpec = tween(180),
                label = "dayFg"
            )
            val subFg = if (isSelected) cs.onPrimary.copy(alpha = 0.85f) else cs.onSurfaceVariant
            val dotColor = if (isSelected) cs.onPrimary else cs.primary

            Surface(
                onClick = { onSelect(d) },
                color = bg,
                contentColor = fg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 58.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = short,
                        style = MaterialTheme.typography.labelSmall,
                        color = subFg
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = d.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier.height(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isToday -> Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            hasChanges -> Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(dotColor.copy(alpha = 0.6f))
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Changes info

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangesInfoRow(
    record: DayChangesRecord?,
    changesCount: Int,
    onOpenSummary: () -> Unit,
    onOpenSheet: () -> Unit,
    hasSheet: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val hasGroupChanges = record != null && changesCount > 0

    if (!hasGroupChanges) {
        Surface(
            color = cs.surfaceContainerLow,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (record == null) "По основному расписанию" else "Для группы изменений нет",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (record == null) {
                            "@${PolytechData.TELEGRAM_CHANNEL}"
                        } else {
                            "Пост №${record.postId} · @${PolytechData.TELEGRAM_CHANNEL}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                if (hasSheet) {
                    Surface(
                        onClick = onOpenSheet,
                        color = cs.surfaceContainerLowest,
                        contentColor = cs.onSurface,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Оригинал", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Surface(
                        color = cs.surfaceContainerHigh,
                        contentColor = cs.onSurfaceVariant,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Актуально",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
        return
    }

    Surface(
        color = cs.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = "Замены из ТГК · ${pluralChanges(changesCount)}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Пост №${record!!.postId} · @${PolytechData.TELEGRAM_CHANNEL}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenSummary,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Сводка изменений", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }

                if (hasSheet) {
                    FilledTonalButton(
                        onClick = onOpenSheet,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.surfaceContainerLowest,
                            contentColor = cs.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Оригинал", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Pair list

@Composable
private fun PairRow(
    item: ResolvedPairItem,
    isNow: Boolean,
    isPast: Boolean,
    shape: Shape,
    dateKey: LocalDate
) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember(item.pairNumber, dateKey) { mutableStateOf(false) }

    if (item.isEmptySlot) {
        Surface(
            color = cs.surfaceContainerLowest,
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(0.7f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PairLeftRail(
                    pairNumber = item.pairNumber,
                    startTime = formatStartTime(item.timeSlot),
                    circleBg = cs.surfaceContainerHigh,
                    circleFg = cs.onSurfaceVariant,
                    timeColor = cs.onSurfaceVariant,
                    showCheckmark = false
                )
                Text(
                    text = "Окно",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
        return
    }

    val cardBg = when {
        isNow -> cs.primaryContainer
        item.isCancelled || isPast -> cs.surfaceContainerLowest
        else -> cs.surfaceContainerLow
    }
    val cardAlpha = when {
        isNow -> 1f
        item.isCancelled -> 0.78f
        isPast -> 0.58f
        else -> 1f
    }
    val titleColor = when {
        isNow -> cs.onPrimaryContainer
        item.isCancelled -> cs.onSurfaceVariant
        else -> cs.onSurface
    }
    val metaColor = if (isNow) cs.onPrimaryContainer else cs.onSurfaceVariant

    val circleBg = when {
        isNow -> cs.primary
        isPast || item.isCancelled -> cs.surfaceContainerHigh
        else -> cs.surfaceContainerHighest
    }
    val circleFg = when {
        isNow -> cs.onPrimary
        isPast || item.isCancelled -> cs.onSurfaceVariant
        else -> cs.onSurface
    }

    val roomBg = if (isNow) cs.primary else cs.surfaceContainerHigh
    val roomFg = if (isNow) cs.onPrimary else cs.onSurface
    val hasFullTitle = item.subjectTitle.isNotBlank() && item.subjectTitle != item.shortTitle

    Surface(
        onClick = { if (hasFullTitle) expanded = !expanded },
        color = cardBg,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PairLeftRail(
                pairNumber = item.pairNumber,
                startTime = formatStartTime(item.timeSlot),
                circleBg = circleBg,
                circleFg = circleFg,
                timeColor = metaColor,
                showCheckmark = isPast
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = item.shortTitle,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (item.isCancelled) TextDecoration.LineThrough else null,
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!item.isCancelled) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = roomBg,
                            contentColor = roomFg,
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (item.isOnline) "онлайн" else item.room.ifBlank { "—" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = item.teacherFull.ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall,
                    color = metaColor.copy(alpha = 0.85f),
                    textDecoration = if (item.isCancelled) TextDecoration.LineThrough else null
                )

                AnimatedVisibility(
                    visible = expanded && hasFullTitle,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        HorizontalDivider(color = cs.outlineVariant)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.subjectTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = metaColor.copy(alpha = 0.9f)
                        )
                    }
                }

                if (item.changeType != ChangeType.ONLINE) {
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
private fun PairLeftRail(
    pairNumber: Int,
    startTime: String,
    circleBg: Color,
    circleFg: Color,
    timeColor: Color,
    showCheckmark: Boolean
) {
    Column(
        modifier = Modifier.width(44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(circleBg),
            contentAlignment = Alignment.Center
        ) {
            if (showCheckmark) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Завершена",
                    tint = circleFg,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = pairNumber.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = circleFg
                )
            }
        }
        Text(
            text = startTime,
            style = MaterialTheme.typography.labelSmall,
            color = timeColor.copy(alpha = 0.85f),
            maxLines = 1
        )
    }
}

@Composable
private fun ChangeBadge(type: ChangeType, text: String) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (type) {
        ChangeType.CANCELLED -> Triple(cs.errorContainer, cs.onErrorContainer, Icons.Outlined.EventBusy)
        ChangeType.REPLACED -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, Icons.Outlined.SwapHoriz)
        ChangeType.ADDED -> Triple(cs.primaryContainer, cs.onPrimaryContainer, Icons.Outlined.AddCircleOutline)
        ChangeType.ROOM_CHANGED -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, Icons.Outlined.MeetingRoom)
        ChangeType.ONLINE -> Triple(cs.surfaceContainerHigh, cs.onSurfaceVariant, Icons.Outlined.Info)
        ChangeType.NONE -> Triple(cs.surfaceVariant, cs.onSurfaceVariant, Icons.Outlined.Info)
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun EmptyDay(
    date: LocalDate,
    onOpenMonday: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(cs.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Weekend,
                    contentDescription = null,
                    tint = cs.onSecondaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Свободный день",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${formatDateLong(date)} — занятий нет. Можно спокойно отдохнуть или посмотреть расписание новой недели.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(
                onClick = onOpenMonday,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer
                ),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Открыть понедельник")
            }
        }
    }
}

// ---------------------------------------------------------------- Summary modal

@Composable
private fun TeacherSummaryDialog(
    todayDate: LocalDate,
    date: LocalDate,
    postId: Int?,
    lines: List<String>,
    hasSheet: Boolean,
    onOpenSheet: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Campaign,
                    contentDescription = null,
                    tint = cs.onSecondaryContainer
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (date == todayDate) "Что сегодня поменяли" else "Изменения на ${formatDateLong(date)}",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge
                )
                val subtitle = if (postId != null) {
                    "${formatDateLong(date)} · пост №$postId"
                } else {
                    formatDateLong(date)
                }
                Text(
                    text = subtitle,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = cs.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (lines.isEmpty()) {
                            Text(
                                text = "Для ${PolytechData.GROUP_NAME} изменений нет — всё по основному расписанию.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            lines.forEach { line ->
                                val dotColor = when {
                                    line.contains("отменили", ignoreCase = true) -> cs.error
                                    line.contains("онлайн", ignoreCase = true) -> cs.tertiary
                                    else -> cs.primary
                                }
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 7.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    val colonIdx = line.indexOf(':')
                                    if (colonIdx > 0) {
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                                    append(line.substring(0, colonIdx + 1))
                                                }
                                                append(line.substring(colonIdx + 1))
                                            },
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    } else {
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (hasSheet) {
                TextButton(onClick = onOpenSheet) {
                    Text("Ориг изменений")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Окей, босс")
            }
        }
    )
}

// ---------------------------------------------------------------- Settings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    bell: BellSettings,
    accentTheme: AccentTheme,
    appFont: AppFont,
    countdownFormat: CountdownFormat,
    geminiKey: String,
    onBellChange: (BellSettings) -> Unit,
    onAccentChange: (AccentTheme) -> Unit,
    onAppFontChange: (AppFont) -> Unit,
    onCountdownFormatChange: (CountdownFormat) -> Unit,
    onKeyChange: (String) -> Unit,
    onForceReparse: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.titleLarge
            )

            // Section 1: Bell schedule
            Surface(
                color = cs.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "ДЛИТЕЛЬНОСТЬ ПАР",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.primary,
                        letterSpacing = 0.6.sp
                    )

                    val modes = listOf(
                        DurationMode.MIN_90 to "90 мин",
                        DurationMode.MIN_60 to "60 мин",
                        DurationMode.CUSTOM to "Свои"
                    )
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { i, (mode, label) ->
                            SegmentedButton(
                                selected = bell.mode == mode,
                                onClick = { onBellChange(bell.copy(mode = mode)) },
                                shape = SegmentedButtonDefaults.itemShape(i, modes.size)
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = bell.mode == DurationMode.CUSTOM,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Длина пары", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${bell.customDurationMinutes} мин",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Slider(
                                value = bell.customDurationMinutes.toFloat(),
                                onValueChange = {
                                    onBellChange(bell.copy(customDurationMinutes = (it / 5).toInt() * 5))
                                },
                                valueRange = 30f..120f,
                                steps = 17
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Начало 1 пары", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "%02d:%02d".format(bell.customFirstStartHour, bell.customFirstStartMinute),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(-30, -10, +10, +30).forEach { delta ->
                                    OutlinedButton(
                                        onClick = {
                                            val total = (bell.customFirstStartHour * 60 + bell.customFirstStartMinute + delta)
                                                .coerceIn(6 * 60, 14 * 60)
                                            onBellChange(
                                                bell.copy(
                                                    customFirstStartHour = total / 60,
                                                    customFirstStartMinute = total % 60
                                                )
                                            )
                                        },
                                        modifier = Modifier
                                            .widthIn(min = 70.dp)
                                            .heightIn(min = 44.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(if (delta > 0) "+$delta" else "$delta")
                                    }
                                }
                            }
                        }
                    }

                    val slots = PolytechData.buildTimeSlots(bell)
                    Surface(
                        color = cs.surfaceContainerLowest,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            slots.chunked(2).forEach { pairRow ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    pairRow.forEach { slot ->
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${slot.pairNumber} пара",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = cs.onSurfaceVariant
                                            )
                                            Text(
                                                text = slot.formatRange(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    if (pairRow.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Accent / Material You theme
            Surface(
                color = cs.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ОФОРМЛЕНИЕ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            letterSpacing = 0.6.sp
                        )
                        Surface(
                            color = cs.surfaceContainerHighest,
                            contentColor = cs.onSurfaceVariant,
                            shape = CircleShape
                        ) {
                            Text(
                                text = accentTheme.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "«Авто» берёт цвета обоев (Material You на Android 12+), или выберите фиксированный акцент.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentTheme.entries.forEach { preset ->
                            val selected = preset == accentTheme
                            Surface(
                                onClick = { onAccentChange(preset) },
                                color = if (selected) cs.secondaryContainer else cs.surfaceContainerLowest,
                                contentColor = if (selected) cs.onSecondaryContainer else cs.onSurface,
                                shape = CircleShape,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) cs.primary else cs.outlineVariant
                                ),
                                modifier = Modifier.heightIn(min = 42.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (preset.swatchColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.swatchColor)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ШРИФТ ПРИЛОЖЕНИЯ И ВИДЖЕТОВ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                            letterSpacing = 0.5.sp
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppFont.entries.forEach { preset ->
                                val selected = preset == appFont
                                Surface(
                                    onClick = { onAppFontChange(preset) },
                                    color = if (selected) cs.secondaryContainer else cs.surfaceContainerLowest,
                                    contentColor = if (selected) cs.onSecondaryContainer else cs.onSurface,
                                    shape = CircleShape,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) cs.primary else cs.outlineVariant
                                    ),
                                    modifier = Modifier.heightIn(min = 42.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = appFontFamily(preset)
                                            ),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ВИД ОТСЧЁТА ВРЕМЕНИ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                            letterSpacing = 0.5.sp
                        )
                        val formats = CountdownFormat.entries
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            formats.forEachIndexed { idx, fmt ->
                                SegmentedButton(
                                    selected = countdownFormat == fmt,
                                    onClick = { onCountdownFormatChange(fmt) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, formats.size)
                                ) {
                                    Text("${fmt.label} · ${fmt.example}", maxLines = 1)
                                }
                            }
                        }
                        Text(
                            text = "Применяется на главном экране и в виджетах рабочего стола.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 3: OCR / Gemini
            Surface(
                color = cs.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val hasSavedKey = geminiKey.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "РАСПОЗНАВАНИЕ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            letterSpacing = 0.6.sp
                        )
                        Surface(
                            color = if (hasSavedKey) cs.tertiaryContainer else cs.surfaceContainerHighest,
                            contentColor = if (hasSavedKey) cs.onTertiaryContainer else cs.onSurfaceVariant,
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (hasSavedKey) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = if (hasSavedKey) "Gemini AI" else "Офлайн OCR",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    Text(
                        text = "По умолчанию фото из ТГК распознаётся прямо на телефоне (офлайн OCR). Можно указать ключ Gemini API — тогда будет использоваться нейросеть (точнее на сложных фото).",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )

                    var keyDraft by remember(geminiKey) { mutableStateOf(geminiKey) }
                    var showKey by remember { mutableStateOf(false) }

                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("Gemini API key (необязательно)") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onKeyChange(keyDraft) }),
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (keyDraft != geminiKey) {
                                    IconButton(onClick = { onKeyChange(keyDraft) }) {
                                        Icon(Icons.Outlined.Check, contentDescription = "Сохранить")
                                    }
                                }
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showKey) "Скрыть ключ" else "Показать ключ"
                                    )
                                }
                            }
                        }
                    )

                    FilledTonalButton(
                        onClick = onForceReparse,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Перераспознать посты из ТГК")
                    }
                }
            }

            val ctx = LocalContext.current
            val versionLabel = remember(ctx) {
                runCatching {
                    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
                }.getOrNull() ?: "?"
            }
            Text(
                text = "PolySchedule v$versionLabel · парсер v${AppStorage.PARSER_VERSION}",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

// ---------------------------------------------------------------- Sheet image

@Composable
private fun SheetImageDialog(
    file: File,
    postId: Int?,
    onDismiss: () -> Unit
) {
    val bmp = remember(file) { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val darkCanvas = Color(0xFF0E1014)
    val lightInk = Color(0xFFF1F3F8)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = darkCanvas) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Оригинал листа замен",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.5f
                                        }
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    offset = if (scale == 1f) Offset.Zero else offset + pan
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        contentColor = lightInk,
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (postId != null) "Оригинал · пост №$postId" else "Оригинал листа замен",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onDismiss,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = lightInk
                        )
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Закрыть")
                    }
                }

                Surface(
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    },
                    color = Color.White.copy(alpha = 0.14f),
                    contentColor = lightInk,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        text = if (scale > 1.05f) "Сбросить масштаб (${"%.1f".format(scale)}×)" else "Pinch-to-zoom или двойной тап",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- utils

private fun targetWeekMonday(today: LocalDate): LocalDate =
    if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) {
        today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
    } else {
        today.with(DayOfWeek.MONDAY)
    }

private fun isPairPast(
    item: ResolvedPairItem,
    isToday: Boolean,
    nowTime: LocalTime
): Boolean = isToday && !item.isEmptySlot && !item.isCancelled && !nowTime.isBefore(item.timeSlot.end)

private fun pairGroupShape(index: Int, totalCount: Int): Shape = when {
    totalCount <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    index == totalCount - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(8.dp)
}

private fun formatRoomBadgeText(room: String): String {
    val trimmed = room.trim()
    return when {
        trimmed.isEmpty() -> "—"
        trimmed.first().isDigit() -> "Каб. $trimmed"
        else -> trimmed
    }
}

private fun formatStartTime(slot: PairTimeSlot): String = formatTime(slot.start)

private fun formatTime(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

private fun formatDateLong(d: LocalDate): String {
    val dow = d.dayOfWeek.getDisplayName(TextStyle.FULL, RU).replaceFirstChar { it.uppercase() }
    val month = d.month.getDisplayName(TextStyle.FULL, RU)
    return "$dow, ${d.dayOfMonth} $month"
}

private fun pluralChanges(n: Int): String {
    val mod10 = n % 10
    val mod100 = n % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "$n изменение"
        mod10 in 2..4 && mod100 !in 12..14 -> "$n изменения"
        else -> "$n изменений"
    }
}

private fun pluralPairs(n: Int): String {
    val mod10 = n % 10
    val mod100 = n % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "$n пара"
        mod10 in 2..4 && mod100 !in 12..14 -> "$n пары"
        else -> "$n пар"
    }
}
