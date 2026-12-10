package kz.polytech.schedule.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import kz.polytech.schedule.MainActivity
import kz.polytech.schedule.R
import kz.polytech.schedule.data.AppStorage
import kz.polytech.schedule.domain.ScheduleResolver
import kz.polytech.schedule.model.BellSettings
import kz.polytech.schedule.model.CountdownFormat
import kz.polytech.schedule.model.CurrentMomentState
import kz.polytech.schedule.model.DayChangesRecord
import kz.polytech.schedule.model.DurationMode
import kz.polytech.schedule.model.PolytechData
import kz.polytech.schedule.model.ResolvedPairItem
import kz.polytech.schedule.ui.theme.AccentTheme
import kz.polytech.schedule.ui.theme.AppFont
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

class PolyScheduleWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    private data class WidgetSnapshot(
        val todayDate: LocalDate,
        val nowTime: LocalTime,
        val bellSettings: BellSettings,
        val changesRecord: DayChangesRecord?,
        val pairs: List<ResolvedPairItem>,
        val moment: CurrentMomentState,
        val remainingCount: Int,
        val accentTheme: AccentTheme,
        val appFont: AppFont,
        val countdownFormat: CountdownFormat
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            val size = LocalSize.current
            val palette = WidgetColors.resolvePalette(snapshot.accentTheme)
            WidgetRoot(snapshot = snapshot, size = size, palette = palette)
        }
    }

    private fun loadSnapshot(context: Context): WidgetSnapshot {
        val storage = AppStorage(context.applicationContext)
        val bellSettings = storage.loadBellSettings()
        val accentTheme = runCatching {
            AccentTheme.valueOf(storage.getAccentThemeName())
        }.getOrDefault(AccentTheme.DYNAMIC)
        val appFont = runCatching {
            AppFont.valueOf(storage.getAppFontName())
        }.getOrDefault(AppFont.SYSTEM)
        val countdownFormat = runCatching {
            CountdownFormat.valueOf(storage.getCountdownFormatName())
        }.getOrDefault(CountdownFormat.MINUTES)

        val today = LocalDate.now()
        val now = LocalTime.now()
        val changes = storage.loadDayChanges(today)
        val pairs = ScheduleResolver.resolveDaySchedule(today, bellSettings, changes)
        val moment = ScheduleResolver.evaluateCurrentMoment(pairs, now)
        val activePairs = pairs.filter { !it.isEmptySlot && !it.isCancelled }
        val remainingCount = activePairs.count { now.isBefore(it.timeSlot.end) }

        return WidgetSnapshot(
            todayDate = today,
            nowTime = now,
            bellSettings = bellSettings,
            changesRecord = changes,
            pairs = pairs,
            moment = moment,
            remainingCount = remainingCount,
            accentTheme = accentTheme,
            appFont = appFont,
            countdownFormat = countdownFormat
        )
    }

    @Composable
    private fun WidgetRoot(
        snapshot: WidgetSnapshot,
        size: DpSize,
        palette: WidgetPalette
    ) {
        val isCompact = size.width < 220.dp
        val isMediumSplit = !isCompact && size.height < 215.dp
        val isLarge4x3 = !isCompact && !isMediumSplit && size.height < 315.dp

        val shellBg = when {
            snapshot.moment is CurrentMomentState.DayOffNoClasses -> palette.surfaceContainer
            isCompact -> when (snapshot.moment) {
                is CurrentMomentState.InClass -> palette.primaryContainer
                is CurrentMomentState.OnBreak,
                is CurrentMomentState.BeforeClasses -> palette.secondaryContainer
                is CurrentMomentState.ClassesFinished -> palette.surfaceHigh
                CurrentMomentState.DayOffNoClasses -> palette.surfaceContainer
            }
            else -> palette.surfaceContainer
        }

        val baseModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(shellBg)
                .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                .clickable(actionStartActivity<MainActivity>())
        } else {
            GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(
                    imageProvider = ImageProvider(R.drawable.bg_widget_shell),
                    colorFilter = ColorFilter.tint(shellBg)
                )
                .clickable(actionStartActivity<MainActivity>())
        }

        Box(modifier = baseModifier) {
            when {
                snapshot.moment is CurrentMomentState.DayOffNoClasses -> {
                    DayOffContent(
                        snapshot = snapshot,
                        size = size,
                        palette = palette,
                        showRefresh = !isCompact
                    )
                }
                isCompact -> {
                    Compact2x2Content(snapshot = snapshot, size = size, palette = palette)
                }
                isMediumSplit -> {
                    Medium4x2SplitContent(snapshot = snapshot, size = size, palette = palette)
                }
                isLarge4x3 -> {
                    Large4x3Content(snapshot = snapshot, size = size, palette = palette)
                }
                else -> {
                    Full4x4Content(snapshot = snapshot, size = size, palette = palette)
                }
            }
        }
    }

    // --------------------------------------------------------- Day Off (Full Widget Minimal)

    @Composable
    private fun DayOffContent(
        snapshot: WidgetSnapshot,
        size: DpSize,
        palette: WidgetPalette,
        showRefresh: Boolean
    ) {
        val allCancelled = snapshot.pairs.isNotEmpty() && snapshot.pairs.all { it.isEmptySlot || it.isCancelled }
        val kicker = when {
            !showRefresh -> if (allCancelled) "ТГК · ОТМЕНА" else "СЕГОДНЯ"
            allCancelled -> "П-24-67Б · ТГК"
            else -> "СЕГОДНЯ · П-24-67Б"
        }
        val subtitle = when {
            !showRefresh -> if (allCancelled) "Все отменены" else "Выходной"
            allCancelled -> "Все пары дня отменены"
            else -> "Выходной · можно отдохнуть"
        }
        val titleSize = when {
            !showRefresh -> 22.sp
            size.height < 215.dp -> 26.sp
            else -> 30.sp
        }
        val maxW = (size.width - 28.dp).coerceAtLeast(100.dp)

        Box(modifier = GlanceModifier.fillMaxSize().padding(14.dp)) {
            if (showRefresh) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    WidgetRefreshButton(
                        backgroundColor = palette.surfaceHigh,
                        iconColor = palette.onSurfaceVariant,
                        sizeDp = 26.dp
                    )
                }
            }
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetText(
                    text = kicker,
                    appFont = snapshot.appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = if (showRefresh) 10.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxWidth = maxW,
                    textAlign = TextAlign.Center
                )
                Spacer(GlanceModifier.height(4.dp))
                WidgetText(
                    text = "Нет пар",
                    appFont = snapshot.appFont,
                    color = palette.onSurface,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    maxWidth = maxW,
                    textAlign = TextAlign.Center
                )
                Spacer(GlanceModifier.height(6.dp))
                WidgetText(
                    text = subtitle,
                    appFont = snapshot.appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = if (showRefresh) 12.5.sp else 11.sp,
                    maxWidth = maxW,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // --------------------------------------------------------- 2x2 Compact

    @Composable
    private fun Compact2x2Content(
        snapshot: WidgetSnapshot,
        size: DpSize,
        palette: WidgetPalette
    ) {
        val contentMaxW = (size.width - 28.dp).coerceAtLeast(100.dp)
        val appFont = snapshot.appFont

        when (val m = snapshot.moment) {
            is CurrentMomentState.InClass -> {
                val p = m.current
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(13.dp)
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(7.dp)
                                .background(
                                    imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                                    colorFilter = ColorFilter.tint(palette.primary)
                                )
                        ) {}
                        Spacer(GlanceModifier.width(5.dp))
                        WidgetText(
                            text = "${p.pairNumber} ПАРА",
                            appFont = appFont,
                            color = palette.onPrimaryContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxWidth = (contentMaxW - 56.dp).coerceAtLeast(48.dp),
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Spacer(GlanceModifier.width(4.dp))
                        WidgetRoomPill(
                            text = WidgetFormatters.formatRoomRow(p),
                            appFont = appFont,
                            backgroundColor = palette.primary,
                            contentColor = palette.onPrimary,
                            compact = true,
                            maxTextWidth = 60.dp
                        )
                    }

                    Spacer(GlanceModifier.defaultWeight())

                    WidgetText(
                        text = p.shortTitle,
                        appFont = appFont,
                        color = palette.onPrimaryContainer,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxWidth = contentMaxW,
                        maxLines = 2
                    )

                    Spacer(GlanceModifier.defaultWeight())

                    WidgetCountdown(
                        remainingSeconds = m.secondsRemaining,
                        remainingMinutes = m.minutesRemaining,
                        countdownFormat = snapshot.countdownFormat,
                        appFont = appFont,
                        color = palette.onPrimaryContainer,
                        shortFontSize = 20.sp,
                        longFontSize = 17.sp,
                        maxWidth = contentMaxW
                    )
                    Spacer(GlanceModifier.height(2.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WidgetText(
                            text = "до ${WidgetFormatters.formatTime(p.timeSlot.end)}",
                            appFont = appFont,
                            color = palette.onPrimaryContainerMuted,
                            fontSize = 10.sp,
                            maxWidth = 64.dp,
                            tabularNums = true,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        WidgetText(
                            text = "${(m.progressFraction * 100).roundToInt()}%",
                            appFont = appFont,
                            color = palette.onPrimaryContainerMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxWidth = 36.dp,
                            textAlign = TextAlign.End,
                            tabularNums = true
                        )
                    }
                    Spacer(GlanceModifier.height(5.dp))
                    WidgetProgressBar(
                        progressFraction = m.progressFraction,
                        widthDp = contentMaxW,
                        heightDp = 6.dp,
                        trackColor = palette.track,
                        fillColor = palette.primary,
                        stopDotColor = palette.stopDot
                    )
                }
            }

            is CurrentMomentState.OnBreak, is CurrentMomentState.BeforeClasses -> {
                val nextPair = if (m is CurrentMomentState.OnBreak) m.nextPair else (m as CurrentMomentState.BeforeClasses).firstPair
                val label = when {
                    m is CurrentMomentState.OnBreak && m.isWindow -> "ОКНО"
                    m is CurrentMomentState.OnBreak -> "ПЕРЕМЕНА"
                    else -> "ДО ПАР"
                }
                val remMin = if (m is CurrentMomentState.OnBreak) m.minutesUntilStart else (m as CurrentMomentState.BeforeClasses).minutesUntilStart
                val remSec = if (m is CurrentMomentState.OnBreak) m.secondsUntilStart else (m as CurrentMomentState.BeforeClasses).secondsUntilStart

                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(13.dp)
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (m is CurrentMomentState.OnBreak) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_clock),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(palette.onSecondaryContainerMuted),
                                modifier = GlanceModifier.size(12.dp)
                            )
                            Spacer(GlanceModifier.width(4.dp))
                        }
                        WidgetText(
                            text = label,
                            appFont = appFont,
                            color = palette.onSecondaryContainerMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxWidth = (contentMaxW - 56.dp).coerceAtLeast(48.dp),
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Spacer(GlanceModifier.width(4.dp))
                        WidgetRoomPill(
                            text = WidgetFormatters.formatRoomRow(nextPair),
                            appFont = appFont,
                            backgroundColor = palette.surfaceLowest,
                            contentColor = palette.onSurface,
                            compact = true,
                            maxTextWidth = 60.dp
                        )
                    }

                    Spacer(GlanceModifier.defaultWeight())

                    WidgetText(
                        text = "Через",
                        appFont = appFont,
                        color = palette.onSecondaryContainerMuted,
                        fontSize = 10.sp,
                        maxWidth = contentMaxW
                    )
                    WidgetCountdown(
                        remainingSeconds = remSec,
                        remainingMinutes = remMin,
                        countdownFormat = snapshot.countdownFormat,
                        appFont = appFont,
                        color = palette.onSecondaryContainer,
                        shortFontSize = 22.sp,
                        longFontSize = 18.sp,
                        maxWidth = contentMaxW
                    )

                    Spacer(GlanceModifier.defaultWeight())

                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.subtleDividerOnSecondary)
                    ) {}
                    Spacer(GlanceModifier.height(5.dp))
                    WidgetText(
                        text = "${nextPair.pairNumber} пара · ${WidgetFormatters.formatTime(nextPair.timeSlot.start)}",
                        appFont = appFont,
                        color = palette.onSecondaryContainerMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxWidth = contentMaxW,
                        tabularNums = true
                    )
                    Spacer(GlanceModifier.height(1.dp))
                    WidgetText(
                        text = nextPair.shortTitle,
                        appFont = appFont,
                        color = palette.onSecondaryContainer,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxWidth = contentMaxW,
                        maxLines = 2
                    )
                }
            }

            is CurrentMomentState.ClassesFinished -> {
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(14.dp)
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WidgetText(
                            text = PolytechData.GROUP_NAME,
                            appFont = appFont,
                            color = palette.onSurfaceVariant,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxWidth = 80.dp,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Box(
                            modifier = GlanceModifier
                                .size(28.dp)
                                .background(
                                    imageProvider = ImageProvider(R.drawable.bg_widget_badge_12),
                                    colorFilter = ColorFilter.tint(palette.primaryContainer)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_check),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                                modifier = GlanceModifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    WidgetText(
                        text = "Пары закончились",
                        appFont = appFont,
                        color = palette.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxWidth = contentMaxW,
                        maxLines = 2
                    )
                    m.lastFinishedPair?.let { last ->
                        Spacer(GlanceModifier.height(3.dp))
                        WidgetText(
                            text = "${last.pairNumber} пара · до ${WidgetFormatters.formatTime(last.timeSlot.end)}",
                            appFont = appFont,
                            color = palette.onSurfaceVariant,
                            fontSize = 10.5.sp,
                            maxWidth = contentMaxW,
                            tabularNums = true
                        )
                    }
                }
            }

            CurrentMomentState.DayOffNoClasses -> Unit
        }
    }

    // --------------------------------------------------------- 4x2 Left Hero + Right Schedule

    @Composable
    private fun Medium4x2SplitContent(
        snapshot: WidgetSnapshot,
        size: DpSize,
        palette: WidgetPalette
    ) {
        val leftWidth = 132.dp
        val leftInnerW = leftWidth - 20.dp
        val rightColumnW = (size.width - leftWidth - 28.dp).coerceAtLeast(110.dp)
        val rightRowTitleMaxW = (rightColumnW - 76.dp).coerceAtLeast(54.dp)
        val appFont = snapshot.appFont

        Row(
            modifier = GlanceModifier.fillMaxSize().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Hero Block
            val leftCardBg = when (snapshot.moment) {
                is CurrentMomentState.InClass -> palette.primaryContainer
                is CurrentMomentState.OnBreak,
                is CurrentMomentState.BeforeClasses -> palette.secondaryContainer
                is CurrentMomentState.ClassesFinished,
                CurrentMomentState.DayOffNoClasses -> palette.surfaceHigh
            }

            Box(
                modifier = GlanceModifier
                    .width(leftWidth)
                    .fillMaxHeight()
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_card_18),
                        colorFilter = ColorFilter.tint(leftCardBg)
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                when (val m = snapshot.moment) {
                    is CurrentMomentState.InClass -> {
                        val p = m.current
                        Column(modifier = GlanceModifier.fillMaxSize()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(6.dp)
                                        .background(
                                            imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                                            colorFilter = ColorFilter.tint(palette.primary)
                                        )
                                ) {}
                                Spacer(GlanceModifier.width(4.dp))
                                WidgetText(
                                    text = "${p.pairNumber} ПАРА",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainer,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = 54.dp,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                WidgetRoomPill(
                                    text = WidgetFormatters.formatRoomRow(p),
                                    appFont = appFont,
                                    backgroundColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                    compact = true,
                                    maxTextWidth = 48.dp
                                )
                            }
                            Spacer(GlanceModifier.defaultWeight())
                            WidgetText(
                                text = p.shortTitle,
                                appFont = appFont,
                                color = palette.onPrimaryContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxWidth = leftInnerW,
                                maxLines = 2
                            )
                            Spacer(GlanceModifier.defaultWeight())
                            WidgetCountdown(
                                remainingSeconds = m.secondsRemaining,
                                remainingMinutes = m.minutesRemaining,
                                countdownFormat = snapshot.countdownFormat,
                                appFont = appFont,
                                color = palette.onPrimaryContainer,
                                shortFontSize = 18.sp,
                                longFontSize = 15.5.sp,
                                maxWidth = leftInnerW
                            )
                            Spacer(GlanceModifier.height(2.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetText(
                                    text = "до ${WidgetFormatters.formatTime(p.timeSlot.end)}",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainerMuted,
                                    fontSize = 9.5.sp,
                                    maxWidth = 60.dp,
                                    tabularNums = true,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                WidgetText(
                                    text = "${(m.progressFraction * 100).roundToInt()}%",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainerMuted,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxWidth = 32.dp,
                                    textAlign = TextAlign.End,
                                    tabularNums = true
                                )
                            }
                            Spacer(GlanceModifier.height(4.dp))
                            WidgetProgressBar(
                                progressFraction = m.progressFraction,
                                widthDp = leftInnerW,
                                heightDp = 6.dp,
                                trackColor = palette.track,
                                fillColor = palette.primary,
                                stopDotColor = palette.stopDot
                            )
                        }
                    }

                    is CurrentMomentState.OnBreak, is CurrentMomentState.BeforeClasses -> {
                        val nextPair = if (m is CurrentMomentState.OnBreak) m.nextPair else (m as CurrentMomentState.BeforeClasses).firstPair
                        val label = when {
                            m is CurrentMomentState.OnBreak && m.isWindow -> "ОКНО"
                            m is CurrentMomentState.OnBreak -> "ПЕРЕМЕНА"
                            else -> "ДО ПАР"
                        }
                        val remMin = if (m is CurrentMomentState.OnBreak) m.minutesUntilStart else (m as CurrentMomentState.BeforeClasses).minutesUntilStart
                        val remSec = if (m is CurrentMomentState.OnBreak) m.secondsUntilStart else (m as CurrentMomentState.BeforeClasses).secondsUntilStart

                        Column(modifier = GlanceModifier.fillMaxSize()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (m is CurrentMomentState.OnBreak) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_clock),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(palette.onSecondaryContainerMuted),
                                        modifier = GlanceModifier.size(11.dp)
                                    )
                                    Spacer(GlanceModifier.width(3.dp))
                                }
                                WidgetText(
                                    text = label,
                                    appFont = appFont,
                                    color = palette.onSecondaryContainerMuted,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = 58.dp,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                WidgetRoomPill(
                                    text = WidgetFormatters.formatRoomRow(nextPair),
                                    appFont = appFont,
                                    backgroundColor = palette.surfaceLowest,
                                    contentColor = palette.onSurface,
                                    compact = true,
                                    maxTextWidth = 48.dp
                                )
                            }
                            Spacer(GlanceModifier.defaultWeight())
                            WidgetText(
                                text = "Через",
                                appFont = appFont,
                                color = palette.onSecondaryContainerMuted,
                                fontSize = 9.5.sp,
                                maxWidth = leftInnerW
                            )
                            WidgetCountdown(
                                remainingSeconds = remSec,
                                remainingMinutes = remMin,
                                countdownFormat = snapshot.countdownFormat,
                                appFont = appFont,
                                color = palette.onSecondaryContainer,
                                shortFontSize = 19.sp,
                                longFontSize = 16.sp,
                                maxWidth = leftInnerW
                            )
                            Spacer(GlanceModifier.defaultWeight())
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.subtleDividerOnSecondary)
                            ) {}
                            Spacer(GlanceModifier.height(4.dp))
                            WidgetText(
                                text = "${nextPair.pairNumber} пара · ${WidgetFormatters.formatTime(nextPair.timeSlot.start)}",
                                appFont = appFont,
                                color = palette.onSecondaryContainerMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxWidth = leftInnerW,
                                tabularNums = true
                            )
                            WidgetText(
                                text = nextPair.shortTitle,
                                appFont = appFont,
                                color = palette.onSecondaryContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxWidth = leftInnerW,
                                maxLines = 2
                            )
                        }
                    }

                    is CurrentMomentState.ClassesFinished -> {
                        Column(modifier = GlanceModifier.fillMaxSize()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetText(
                                    text = "НА СЕГОДНЯ",
                                    appFont = appFont,
                                    color = palette.onSurfaceVariant,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = 72.dp,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Box(
                                    modifier = GlanceModifier
                                        .size(24.dp)
                                        .background(
                                            imageProvider = ImageProvider(R.drawable.bg_widget_badge_12),
                                            colorFilter = ColorFilter.tint(palette.primaryContainer)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_check),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                                        modifier = GlanceModifier.size(13.dp)
                                    )
                                }
                            }
                            Spacer(GlanceModifier.defaultWeight())
                            WidgetText(
                                text = "Пары закончились",
                                appFont = appFont,
                                color = palette.onSurface,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxWidth = leftInnerW,
                                maxLines = 2
                            )
                            m.lastFinishedPair?.let { last ->
                                Spacer(GlanceModifier.height(3.dp))
                                WidgetText(
                                    text = "${last.pairNumber} пара · до ${WidgetFormatters.formatTime(last.timeSlot.end)}",
                                    appFont = appFont,
                                    color = palette.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxWidth = leftInnerW,
                                    tabularNums = true
                                )
                            }
                        }
                    }

                    CurrentMomentState.DayOffNoClasses -> Unit
                }
            }

            Spacer(GlanceModifier.width(8.dp))

            // Right Compact Day Schedule
            Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                val countHint = if (snapshot.remainingCount > 0) "ещё ${snapshot.remainingCount}" else "всё"
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetText(
                        text = "СЕГОДНЯ · $countHint",
                        appFont = appFont,
                        color = palette.onSurfaceVariant,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxWidth = (rightColumnW - 30.dp).coerceAtLeast(60.dp),
                        tabularNums = true,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    WidgetRefreshButton(
                        backgroundColor = palette.surfaceHigh,
                        iconColor = palette.onSurfaceVariant,
                        sizeDp = 22.dp
                    )
                }
                Spacer(GlanceModifier.height(5.dp))

                val nowPairNum = (snapshot.moment as? CurrentMomentState.InClass)?.current?.pairNumber
                LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    itemsIndexed(snapshot.pairs, itemId = { _, it -> it.pairNumber.toLong() }) { idx, item ->
                        val isNow = nowPairNum == item.pairNumber
                        val isPast = !item.isEmptySlot && !item.isCancelled && !snapshot.nowTime.isBefore(item.timeSlot.end)
                        Column(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(bottom = if (idx < snapshot.pairs.lastIndex) 3.dp else 0.dp)
                        ) {
                            WidgetMiniPairRow4x2(
                                item = item,
                                index = idx,
                                totalCount = snapshot.pairs.size,
                                isNow = isNow,
                                isPast = isPast,
                                palette = palette,
                                appFont = appFont,
                                titleMaxWidth = rightRowTitleMaxW
                            )
                        }
                    }
                }
            }
        }
    }

    // --------------------------------------------------------- 4x3 Large Compact

    @Composable
    private fun Large4x3Content(
        snapshot: WidgetSnapshot,
        size: DpSize,
        palette: WidgetPalette
    ) {
        val innerW = (size.width - 22.dp).coerceAtLeast(180.dp)
        val heroTextW = (innerW - 24.dp).coerceAtLeast(140.dp)
        val rowTitleW = (innerW - 142.dp).coerceAtLeast(80.dp)
        val appFont = snapshot.appFont
        val bellShort = when (snapshot.bellSettings.mode) {
            DurationMode.MIN_90 -> "90м"
            DurationMode.MIN_60 -> "60м"
            DurationMode.CUSTOM -> "${snapshot.bellSettings.customDurationMinutes}м"
        }
        val countText = if (snapshot.remainingCount > 0) "ещё ${WidgetFormatters.pluralPairs(snapshot.remainingCount)}" else "на сегодня всё"

        Column(modifier = GlanceModifier.fillMaxSize().padding(11.dp)) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetText(
                    text = PolytechData.GROUP_NAME,
                    appFont = appFont,
                    color = palette.onSurface,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxWidth = 72.dp
                )
                Spacer(GlanceModifier.width(5.dp))
                WidgetRoomPill(
                    text = bellShort,
                    appFont = appFont,
                    backgroundColor = palette.surfaceHigh,
                    contentColor = palette.onSurfaceVariant,
                    compact = true,
                    maxTextWidth = 42.dp
                )
                if (snapshot.changesRecord != null && snapshot.changesRecord.overrides.isNotEmpty()) {
                    Spacer(GlanceModifier.width(4.dp))
                    WidgetRoomPill(
                        text = "ТГК",
                        appFont = appFont,
                        backgroundColor = palette.secondaryContainer,
                        contentColor = palette.onSecondaryContainer,
                        compact = true,
                        maxTextWidth = 40.dp
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                WidgetText(
                    text = countText,
                    appFont = appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxWidth = 96.dp,
                    textAlign = TextAlign.End,
                    tabularNums = true
                )
                Spacer(GlanceModifier.width(6.dp))
                WidgetRefreshButton(
                    backgroundColor = palette.surfaceHigh,
                    iconColor = palette.onSurfaceVariant,
                    sizeDp = 24.dp
                )
            }

            Spacer(GlanceModifier.height(7.dp))

            // Compact Hero
            val heroBg = when (snapshot.moment) {
                is CurrentMomentState.InClass -> palette.primaryContainer
                is CurrentMomentState.OnBreak,
                is CurrentMomentState.BeforeClasses -> palette.secondaryContainer
                else -> palette.surfaceHigh
            }
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_card_16),
                        colorFilter = ColorFilter.tint(heroBg)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                when (val m = snapshot.moment) {
                    is CurrentMomentState.InClass -> {
                        val p = m.current
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(7.dp)
                                        .background(
                                            imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                                            colorFilter = ColorFilter.tint(palette.primary)
                                        )
                                ) {}
                                Spacer(GlanceModifier.width(5.dp))
                                WidgetText(
                                    text = "СЕЙЧАС · ${p.pairNumber} ПАРА · ${WidgetFormatters.formatRange(p.timeSlot)}",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainer,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 68.dp).coerceAtLeast(80.dp),
                                    tabularNums = true,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                WidgetRoomPill(
                                    text = WidgetFormatters.formatRoomRow(p),
                                    appFont = appFont,
                                    backgroundColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                    compact = true,
                                    maxTextWidth = 64.dp
                                )
                            }
                            Spacer(GlanceModifier.height(5.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetText(
                                    text = p.shortTitle,
                                    appFont = appFont,
                                    color = palette.onPrimaryContainer,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 86.dp).coerceAtLeast(90.dp),
                                    maxLines = 1,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Spacer(GlanceModifier.width(8.dp))
                                WidgetCountdown(
                                    remainingSeconds = m.secondsRemaining,
                                    remainingMinutes = m.minutesRemaining,
                                    countdownFormat = snapshot.countdownFormat,
                                    appFont = appFont,
                                    color = palette.onPrimaryContainer,
                                    shortFontSize = 15.sp,
                                    longFontSize = 13.5.sp,
                                    maxWidth = 86.dp
                                )
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = GlanceModifier.defaultWeight()) {
                                    WidgetProgressBar(
                                        progressFraction = m.progressFraction,
                                        widthDp = (heroTextW - 36.dp).coerceAtLeast(90.dp),
                                        heightDp = 6.dp,
                                        trackColor = palette.track,
                                        fillColor = palette.primary,
                                        stopDotColor = palette.stopDot
                                    )
                                }
                                Spacer(GlanceModifier.width(8.dp))
                                WidgetText(
                                    text = "${(m.progressFraction * 100).roundToInt()}%",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainerMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = 30.dp,
                                    textAlign = TextAlign.End,
                                    tabularNums = true
                                )
                            }
                        }
                    }

                    is CurrentMomentState.OnBreak, is CurrentMomentState.BeforeClasses -> {
                        val nextPair = if (m is CurrentMomentState.OnBreak) m.nextPair else (m as CurrentMomentState.BeforeClasses).firstPair
                        val label = when {
                            m is CurrentMomentState.OnBreak && m.isWindow -> "ОКНО"
                            m is CurrentMomentState.OnBreak -> "ПЕРЕМЕНА"
                            else -> "ДО НАЧАЛА ПАР"
                        }
                        val remMin = if (m is CurrentMomentState.OnBreak) m.minutesUntilStart else (m as CurrentMomentState.BeforeClasses).minutesUntilStart
                        val remSec = if (m is CurrentMomentState.OnBreak) m.secondsUntilStart else (m as CurrentMomentState.BeforeClasses).secondsUntilStart

                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                WidgetText(
                                    text = "$label · ${nextPair.pairNumber} пара в ${WidgetFormatters.formatTime(nextPair.timeSlot.start)}",
                                    appFont = appFont,
                                    color = palette.onSecondaryContainerMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 86.dp).coerceAtLeast(80.dp),
                                    tabularNums = true
                                )
                                Spacer(GlanceModifier.height(3.dp))
                                WidgetText(
                                    text = nextPair.shortTitle,
                                    appFont = appFont,
                                    color = palette.onSecondaryContainer,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 86.dp).coerceAtLeast(80.dp),
                                    maxLines = 1
                                )
                            }
                            Spacer(GlanceModifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                WidgetCountdown(
                                    remainingSeconds = remSec,
                                    remainingMinutes = remMin,
                                    countdownFormat = snapshot.countdownFormat,
                                    appFont = appFont,
                                    color = palette.onSecondaryContainer,
                                    shortFontSize = 15.5.sp,
                                    longFontSize = 13.5.sp,
                                    maxWidth = 84.dp
                                )
                                Spacer(GlanceModifier.height(3.dp))
                                WidgetRoomPill(
                                    text = WidgetFormatters.formatRoomRow(nextPair),
                                    appFont = appFont,
                                    backgroundColor = palette.surfaceLowest,
                                    contentColor = palette.onSurface,
                                    compact = true,
                                    maxTextWidth = 72.dp
                                )
                            }
                        }
                    }

                    is CurrentMomentState.ClassesFinished -> {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                WidgetText(
                                    text = "Пары закончились",
                                    appFont = appFont,
                                    color = palette.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 40.dp).coerceAtLeast(90.dp)
                                )
                                m.lastFinishedPair?.let { last ->
                                    Spacer(GlanceModifier.height(2.dp))
                                    WidgetText(
                                        text = "Последняя: ${last.pairNumber} пара · до ${WidgetFormatters.formatTime(last.timeSlot.end)}",
                                        appFont = appFont,
                                        color = palette.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxWidth = (heroTextW - 40.dp).coerceAtLeast(90.dp),
                                        tabularNums = true
                                    )
                                }
                            }
                            Box(
                                modifier = GlanceModifier
                                    .size(30.dp)
                                    .background(
                                        imageProvider = ImageProvider(R.drawable.bg_widget_badge_12),
                                        colorFilter = ColorFilter.tint(palette.primaryContainer)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_check),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                                    modifier = GlanceModifier.size(15.dp)
                                )
                            }
                        }
                    }

                    CurrentMomentState.DayOffNoClasses -> Unit
                }
            }

            Spacer(GlanceModifier.height(7.dp))

            val nowPairNum = (snapshot.moment as? CurrentMomentState.InClass)?.current?.pairNumber
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                itemsIndexed(snapshot.pairs, itemId = { _, it -> it.pairNumber.toLong() }) { idx, item ->
                    val isNow = nowPairNum == item.pairNumber
                    val isPast = !item.isEmptySlot && !item.isCancelled && !snapshot.nowTime.isBefore(item.timeSlot.end)
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(bottom = if (idx < snapshot.pairs.lastIndex) 3.dp else 0.dp)
                    ) {
                        WidgetPairRow(
                            item = item,
                            index = idx,
                            totalCount = snapshot.pairs.size,
                            isNow = isNow,
                            isPast = isPast,
                            compact = true,
                            palette = palette,
                            appFont = appFont,
                            titleMaxWidth = rowTitleW
                        )
                    }
                }
            }
        }
    }

    // --------------------------------------------------------- 4x4 Full

    @Composable
    private fun Full4x4Content(
        snapshot: WidgetSnapshot,
        size: DpSize,
        palette: WidgetPalette
    ) {
        val innerW = (size.width - 24.dp).coerceAtLeast(200.dp)
        val heroTextW = (innerW - 26.dp).coerceAtLeast(160.dp)
        val rowTitleW = (innerW - 152.dp).coerceAtLeast(90.dp)
        val appFont = snapshot.appFont
        val bellLabel = when (snapshot.bellSettings.mode) {
            DurationMode.MIN_90 -> "90 мин"
            DurationMode.MIN_60 -> "60 мин"
            DurationMode.CUSTOM -> "${snapshot.bellSettings.customDurationMinutes} мин"
        }
        val countText = if (snapshot.remainingCount > 0) "ещё ${WidgetFormatters.pluralPairs(snapshot.remainingCount)}" else "пары закончились"

        Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WidgetText(
                            text = PolytechData.GROUP_NAME,
                            appFont = appFont,
                            color = palette.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxWidth = 76.dp
                        )
                        Spacer(GlanceModifier.width(5.dp))
                        WidgetRoomPill(
                            text = bellLabel,
                            appFont = appFont,
                            backgroundColor = palette.surfaceHigh,
                            contentColor = palette.onSurfaceVariant,
                            compact = true,
                            maxTextWidth = 54.dp
                        )
                        if (snapshot.changesRecord != null && snapshot.changesRecord.overrides.isNotEmpty()) {
                            Spacer(GlanceModifier.width(4.dp))
                            WidgetRoomPill(
                                text = "Замены ТГК",
                                appFont = appFont,
                                backgroundColor = palette.secondaryContainer,
                                contentColor = palette.onSecondaryContainer,
                                compact = true,
                                maxTextWidth = 84.dp
                            )
                        }
                    }
                    Spacer(GlanceModifier.height(2.dp))
                    WidgetText(
                        text = WidgetFormatters.formatDateLong(snapshot.todayDate),
                        appFont = appFont,
                        color = palette.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        maxWidth = (innerW - 36.dp).coerceAtLeast(120.dp)
                    )
                }
                WidgetRefreshButton(
                    backgroundColor = palette.surfaceHigh,
                    iconColor = palette.onSurface,
                    sizeDp = 28.dp
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            // Full Hero Card (NowCard style)
            val heroBg = when (snapshot.moment) {
                is CurrentMomentState.InClass -> palette.primaryContainer
                is CurrentMomentState.OnBreak,
                is CurrentMomentState.BeforeClasses -> palette.secondaryContainer
                else -> palette.surfaceHigh
            }
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_card_18),
                        colorFilter = ColorFilter.tint(heroBg)
                    )
                    .padding(horizontal = 13.dp, vertical = 12.dp)
            ) {
                when (val m = snapshot.moment) {
                    is CurrentMomentState.InClass -> {
                        val p = m.current
                        val nextHint = m.nextPair?.let {
                            "Дальше: ${it.pairNumber} пара · ${it.teacherSurname}, ${WidgetFormatters.formatRoomRow(it)}"
                        } ?: "Дальше: пары закончились"

                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(7.dp)
                                        .background(
                                            imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                                            colorFilter = ColorFilter.tint(palette.primary)
                                        )
                                ) {}
                                Spacer(GlanceModifier.width(5.dp))
                                WidgetText(
                                    text = "СЕЙЧАС · ${p.pairNumber} ПАРА",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainer,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 86.dp).coerceAtLeast(90.dp),
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                WidgetText(
                                    text = WidgetFormatters.formatRange(p.timeSlot),
                                    appFont = appFont,
                                    color = palette.onPrimaryContainerMuted,
                                    fontSize = 11.sp,
                                    maxWidth = 84.dp,
                                    textAlign = TextAlign.End,
                                    tabularNums = true
                                )
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                WidgetText(
                                    text = p.shortTitle,
                                    appFont = appFont,
                                    color = palette.onPrimaryContainer,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 102.dp).coerceAtLeast(100.dp),
                                    maxLines = 2,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Spacer(GlanceModifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    WidgetCountdown(
                                        remainingSeconds = m.secondsRemaining,
                                        remainingMinutes = m.minutesRemaining,
                                        countdownFormat = snapshot.countdownFormat,
                                        appFont = appFont,
                                        color = palette.onPrimaryContainer,
                                        shortFontSize = 20.sp,
                                        longFontSize = 17.sp,
                                        maxWidth = 98.dp
                                    )
                                    WidgetText(
                                        text = "до конца",
                                        appFont = appFont,
                                        color = palette.onPrimaryContainerMuted,
                                        fontSize = 10.sp,
                                        maxWidth = 60.dp,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                            Spacer(GlanceModifier.height(7.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetRoomPill(
                                    text = WidgetFormatters.formatRoomHero(p),
                                    appFont = appFont,
                                    backgroundColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                    showRoomIcon = !p.isOnline,
                                    compact = true,
                                    maxTextWidth = 84.dp
                                )
                                Spacer(GlanceModifier.width(6.dp))
                                Row(
                                    modifier = GlanceModifier
                                        .background(
                                            imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                                            colorFilter = ColorFilter.tint(palette.subtleChipOnPrimary)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_person),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                                        modifier = GlanceModifier.size(11.dp)
                                    )
                                    Spacer(GlanceModifier.width(4.dp))
                                    WidgetText(
                                        text = p.teacherFull.ifBlank { "—" },
                                        appFont = appFont,
                                        color = palette.onPrimaryContainer,
                                        fontSize = 10.5.sp,
                                        maxWidth = (heroTextW - 126.dp).coerceAtLeast(60.dp)
                                    )
                                }
                            }
                            Spacer(GlanceModifier.height(8.dp))
                            WidgetProgressBar(
                                progressFraction = m.progressFraction,
                                widthDp = heroTextW,
                                heightDp = 8.dp,
                                trackColor = palette.track,
                                fillColor = palette.primary,
                                stopDotColor = palette.stopDot
                            )
                            Spacer(GlanceModifier.height(5.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetText(
                                    text = nextHint,
                                    appFont = appFont,
                                    color = palette.onPrimaryContainerMuted,
                                    fontSize = 10.5.sp,
                                    maxWidth = (heroTextW - 38.dp).coerceAtLeast(100.dp),
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Spacer(GlanceModifier.width(6.dp))
                                WidgetText(
                                    text = "${(m.progressFraction * 100).roundToInt()}%",
                                    appFont = appFont,
                                    color = palette.onPrimaryContainerMuted,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = 32.dp,
                                    textAlign = TextAlign.End,
                                    tabularNums = true
                                )
                            }
                        }
                    }

                    is CurrentMomentState.OnBreak, is CurrentMomentState.BeforeClasses -> {
                        val nextPair = if (m is CurrentMomentState.OnBreak) m.nextPair else (m as CurrentMomentState.BeforeClasses).firstPair
                        val label = when {
                            m is CurrentMomentState.OnBreak && m.isWindow -> "ОКНО"
                            m is CurrentMomentState.OnBreak -> "ПЕРЕМЕНА"
                            else -> "ДО НАЧАЛА ПАР"
                        }
                        val remMin = if (m is CurrentMomentState.OnBreak) m.minutesUntilStart else (m as CurrentMomentState.BeforeClasses).minutesUntilStart
                        val remSec = if (m is CurrentMomentState.OnBreak) m.secondsUntilStart else (m as CurrentMomentState.BeforeClasses).secondsUntilStart

                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (m is CurrentMomentState.OnBreak) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_clock),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(palette.onSecondaryContainerMuted),
                                        modifier = GlanceModifier.size(12.dp)
                                    )
                                    Spacer(GlanceModifier.width(4.dp))
                                }
                                WidgetText(
                                    text = label,
                                    appFont = appFont,
                                    color = palette.onSecondaryContainerMuted,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 96.dp).coerceAtLeast(80.dp),
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                WidgetRoomPill(
                                    text = "${nextPair.pairNumber} пара · ${WidgetFormatters.formatTime(nextPair.timeSlot.start)}",
                                    appFont = appFont,
                                    backgroundColor = palette.surfaceLowest,
                                    contentColor = palette.onSurface,
                                    compact = true,
                                    maxTextWidth = 90.dp
                                )
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    WidgetText(
                                        text = "Начнётся через",
                                        appFont = appFont,
                                        color = palette.onSecondaryContainerMuted,
                                        fontSize = 10.5.sp,
                                        maxWidth = 110.dp
                                    )
                                    WidgetCountdown(
                                        remainingSeconds = remSec,
                                        remainingMinutes = remMin,
                                        countdownFormat = snapshot.countdownFormat,
                                        appFont = appFont,
                                        color = palette.onSecondaryContainer,
                                        shortFontSize = 23.sp,
                                        longFontSize = 19.sp,
                                        maxWidth = (heroTextW - 86.dp).coerceAtLeast(100.dp)
                                    )
                                }
                                WidgetRoomPill(
                                    text = WidgetFormatters.formatRoomHero(nextPair),
                                    appFont = appFont,
                                    backgroundColor = palette.surfaceLowest,
                                    contentColor = palette.onSurface,
                                    showRoomIcon = !nextPair.isOnline,
                                    compact = true,
                                    maxTextWidth = 84.dp
                                )
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetText(
                                    text = nextPair.shortTitle,
                                    appFont = appFont,
                                    color = palette.onSecondaryContainer,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxWidth = (heroTextW - 90.dp).coerceAtLeast(100.dp),
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Spacer(GlanceModifier.width(6.dp))
                                WidgetText(
                                    text = nextPair.teacherSurname,
                                    appFont = appFont,
                                    color = palette.onSecondaryContainerMuted,
                                    fontSize = 11.sp,
                                    maxWidth = 84.dp,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }

                    is CurrentMomentState.ClassesFinished -> {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                WidgetText(
                                    text = "НА СЕГОДНЯ ВСЁ",
                                    appFont = appFont,
                                    color = palette.onSurfaceVariant,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 46.dp).coerceAtLeast(100.dp)
                                )
                                Spacer(GlanceModifier.height(2.dp))
                                WidgetText(
                                    text = "Пары закончились",
                                    appFont = appFont,
                                    color = palette.onSurface,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxWidth = (heroTextW - 46.dp).coerceAtLeast(100.dp)
                                )
                                m.lastFinishedPair?.let { last ->
                                    Spacer(GlanceModifier.height(2.dp))
                                    WidgetText(
                                        text = "Последней была ${last.pairNumber} пара · до ${WidgetFormatters.formatTime(last.timeSlot.end)}",
                                        appFont = appFont,
                                        color = palette.onSurfaceVariant,
                                        fontSize = 11.5.sp,
                                        maxWidth = (heroTextW - 46.dp).coerceAtLeast(100.dp),
                                        tabularNums = true
                                    )
                                }
                            }
                            Box(
                                modifier = GlanceModifier
                                    .size(38.dp)
                                    .background(
                                        imageProvider = ImageProvider(R.drawable.bg_widget_badge_12),
                                        colorFilter = ColorFilter.tint(palette.primaryContainer)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_check),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                                    modifier = GlanceModifier.size(18.dp)
                                )
                            }
                        }
                    }

                    CurrentMomentState.DayOffNoClasses -> Unit
                }
            }

            Spacer(GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetText(
                    text = "РАСПИСАНИЕ ДНЯ",
                    appFont = appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxWidth = 130.dp,
                    modifier = GlanceModifier.defaultWeight()
                )
                WidgetText(
                    text = countText,
                    appFont = appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxWidth = 110.dp,
                    textAlign = TextAlign.End,
                    tabularNums = true
                )
            }

            Spacer(GlanceModifier.height(5.dp))

            val nowPairNum = (snapshot.moment as? CurrentMomentState.InClass)?.current?.pairNumber
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                itemsIndexed(snapshot.pairs, itemId = { _, it -> it.pairNumber.toLong() }) { idx, item ->
                    val isNow = nowPairNum == item.pairNumber
                    val isPast = !item.isEmptySlot && !item.isCancelled && !snapshot.nowTime.isBefore(item.timeSlot.end)
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(bottom = if (idx < snapshot.pairs.lastIndex) 3.dp else 0.dp)
                    ) {
                        WidgetPairRow(
                            item = item,
                            index = idx,
                            totalCount = snapshot.pairs.size,
                            isNow = isNow,
                            isPast = isPast,
                            compact = false,
                            palette = palette,
                            appFont = appFont,
                            titleMaxWidth = rowTitleW
                        )
                    }
                }
            }
        }
    }
}
