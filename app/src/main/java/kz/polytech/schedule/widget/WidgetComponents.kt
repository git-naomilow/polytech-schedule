package kz.polytech.schedule.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import kz.polytech.schedule.MainActivity
import kz.polytech.schedule.R
import kz.polytech.schedule.model.ChangeType
import kz.polytech.schedule.model.CountdownFormat
import kz.polytech.schedule.model.ResolvedPairItem
import kz.polytech.schedule.ui.theme.AppFont
import kotlin.math.roundToInt

@Composable
fun WidgetChronometer(
    remainingSeconds: Long,
    fontSize: TextUnit,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier
) {
    val context = LocalContext.current
    val resolvedColor = WidgetColors.resolveColorInt(context, color)
    val baseTime = SystemClock.elapsedRealtime() + remainingSeconds.coerceAtLeast(1) * 1000L
    val remoteViews = RemoteViews(context.packageName, R.layout.widget_chronometer).apply {
        setChronometer(R.id.widget_chronometer, baseTime, null, true)
        setChronometerCountDown(R.id.widget_chronometer, true)
        setTextViewTextSize(R.id.widget_chronometer, TypedValue.COMPLEX_UNIT_SP, fontSize.value)
        setTextColor(R.id.widget_chronometer, resolvedColor)
    }
    AndroidRemoteViews(remoteViews = remoteViews, modifier = modifier)
}

@Composable
fun WidgetCountdown(
    remainingSeconds: Long,
    remainingMinutes: Long,
    countdownFormat: CountdownFormat,
    appFont: AppFont,
    color: ColorProvider,
    shortFontSize: TextUnit,
    longFontSize: TextUnit,
    maxWidth: Dp,
    modifier: GlanceModifier = GlanceModifier
) {
    if (countdownFormat == CountdownFormat.CHRONOMETER) {
        val textSample = WidgetFormatters.formatChronometer(remainingSeconds)
        val size = if (WidgetFormatters.isLongCountdown(textSample)) longFontSize else shortFontSize
        WidgetChronometer(
            remainingSeconds = remainingSeconds,
            fontSize = size,
            color = color,
            modifier = modifier
        )
    } else {
        val label = WidgetFormatters.formatMinutes(remainingMinutes)
        val size = if (WidgetFormatters.isLongCountdown(label)) longFontSize else shortFontSize
        WidgetText(
            text = label,
            appFont = appFont,
            color = color,
            fontSize = size,
            fontWeight = FontWeight.Bold,
            maxWidth = maxWidth,
            maxLines = 1,
            tabularNums = true,
            modifier = modifier
        )
    }
}

@Composable
fun WidgetProgressBar(
    progressFraction: Float,
    widthDp: Dp,
    heightDp: Dp,
    trackColor: ColorProvider,
    fillColor: ColorProvider,
    stopDotColor: ColorProvider,
    modifier: GlanceModifier = GlanceModifier
) {
    val context = LocalContext.current
    val scale = context.resources.displayMetrics.density.coerceIn(1.5f, 2.0f)
    val wPx = (widthDp.value * scale).roundToInt().coerceAtLeast(32)
    val hPx = (heightDp.value * scale).roundToInt().coerceAtLeast(8)

    val bitmap = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val radius = hPx / 2f

    // Track
    paint.color = WidgetColors.resolveColorInt(context, trackColor)
    canvas.drawRoundRect(RectF(0f, 0f, wPx.toFloat(), hPx.toFloat()), radius, radius, paint)

    // Active Fill
    val clamped = progressFraction.coerceIn(0.04f, 1f)
    val fillW = (wPx * clamped).coerceAtLeast(hPx.toFloat())
    paint.color = WidgetColors.resolveColorInt(context, fillColor)
    canvas.drawRoundRect(RectF(0f, 0f, fillW, hPx.toFloat()), radius, radius, paint)

    // Expressive stop-dot
    val dotRadius = (hPx * 0.21f).coerceAtLeast(2f)
    val dotMargin = (3f * scale)
    val dotCx = wPx - dotMargin - dotRadius
    if (dotCx - dotRadius > fillW) {
        paint.color = WidgetColors.resolveColorInt(context, stopDotColor)
        canvas.drawCircle(dotCx, hPx / 2f, dotRadius, paint)
    }

    Image(
        provider = ImageProvider(bitmap),
        contentDescription = "${(progressFraction * 100).roundToInt()}%",
        contentScale = ContentScale.FillBounds,
        modifier = modifier.fillMaxWidth().height(heightDp)
    )
}

@Composable
fun WidgetRoomPill(
    text: String,
    appFont: AppFont,
    backgroundColor: ColorProvider,
    contentColor: ColorProvider,
    showRoomIcon: Boolean = false,
    compact: Boolean = true,
    maxTextWidth: Dp = 84.dp
) {
    val hPad = if (compact) 7.dp else 10.dp
    val vPad = if (compact) 2.dp else 4.dp
    val fontSp = if (compact) 10.sp else 11.sp
    Row(
        modifier = GlanceModifier
            .background(
                imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                colorFilter = ColorFilter.tint(backgroundColor)
            )
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showRoomIcon) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_room),
                contentDescription = null,
                colorFilter = ColorFilter.tint(contentColor),
                modifier = GlanceModifier.size(11.dp)
            )
            Spacer(GlanceModifier.width(4.dp))
        }
        WidgetText(
            text = text,
            appFont = appFont,
            color = contentColor,
            fontSize = fontSp,
            fontWeight = FontWeight.Medium,
            maxWidth = maxTextWidth,
            maxLines = 1,
            tabularNums = true
        )
    }
}

@Composable
fun WidgetRefreshButton(
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    sizeDp: Dp = 26.dp
) {
    val iconSize = if (sizeDp <= 22.dp) 13.dp else 15.dp
    Box(
        modifier = GlanceModifier
            .size(sizeDp)
            .background(
                imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                colorFilter = ColorFilter.tint(backgroundColor)
            )
            .clickable(actionRunCallback<RefreshWidgetAction>()),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_refresh),
            contentDescription = "Обновить расписание",
            colorFilter = ColorFilter.tint(iconColor),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

@DrawableRes
fun groupedShapeDrawable(index: Int, totalCount: Int, mini: Boolean): Int = when {
    totalCount <= 1 -> if (mini) R.drawable.bg_widget_card_16 else R.drawable.bg_widget_card_16
    index == 0 -> if (mini) R.drawable.bg_widget_mini_top else R.drawable.bg_widget_group_top
    index == totalCount - 1 -> if (mini) R.drawable.bg_widget_mini_bottom else R.drawable.bg_widget_group_bottom
    else -> if (mini) R.drawable.bg_widget_mini_mid else R.drawable.bg_widget_group_mid
}

@Composable
fun WidgetMiniPairRow4x2(
    item: ResolvedPairItem,
    index: Int,
    totalCount: Int,
    isNow: Boolean,
    isPast: Boolean,
    palette: WidgetPalette,
    appFont: AppFont,
    titleMaxWidth: Dp
) {
    val shapeRes = groupedShapeDrawable(index, totalCount, mini = true)

    if (item.isEmptySlot) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(
                    imageProvider = ImageProvider(shapeRes),
                    colorFilter = ColorFilter.tint(palette.surfaceLowest)
                )
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 7.dp, vertical = 4.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(18.dp)
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                        colorFilter = ColorFilter.tint(palette.surfaceHigh)
                    ),
                contentAlignment = Alignment.Center
            ) {
                WidgetText(
                    text = item.pairNumber.toString(),
                    appFont = appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxWidth = 14.dp
                )
            }
            Spacer(GlanceModifier.width(6.dp))
            WidgetText(
                text = "Окно",
                appFont = appFont,
                color = palette.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxWidth = titleMaxWidth,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(GlanceModifier.width(4.dp))
            WidgetText(
                text = WidgetFormatters.formatTime(item.timeSlot.start),
                appFont = appFont,
                color = palette.onSurfaceVariant,
                fontSize = 10.sp,
                maxWidth = 36.dp,
                tabularNums = true
            )
        }
        return
    }

    val cardBg = when {
        isNow -> palette.primaryContainer
        item.isCancelled || isPast -> palette.surfaceLowest
        else -> palette.surfaceLow
    }
    val titleColor = when {
        isNow -> palette.onPrimaryContainer
        item.isCancelled || isPast -> palette.onSurfaceVariant
        else -> palette.onSurface
    }
    val circleBg = when {
        isNow -> palette.primary
        isPast || item.isCancelled -> palette.surfaceHigh
        else -> palette.surfaceHighest
    }
    val circleFg = when {
        isNow -> palette.onPrimary
        isPast || item.isCancelled -> palette.onSurfaceVariant
        else -> palette.onSurface
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(
                imageProvider = ImageProvider(shapeRes),
                colorFilter = ColorFilter.tint(cardBg)
            )
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 7.dp, vertical = 4.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(18.dp)
                .background(
                    imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                    colorFilter = ColorFilter.tint(circleBg)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isPast) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = "Завершена",
                    colorFilter = ColorFilter.tint(circleFg),
                    modifier = GlanceModifier.size(11.dp)
                )
            } else {
                WidgetText(
                    text = item.pairNumber.toString(),
                    appFont = appFont,
                    color = circleFg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxWidth = 14.dp
                )
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        WidgetText(
            text = item.shortTitle,
            appFont = appFont,
            color = titleColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxWidth = titleMaxWidth,
            maxLines = 1,
            strikethrough = item.isCancelled,
            modifier = GlanceModifier.defaultWeight()
        )
        if (item.changeType == ChangeType.REPLACED) {
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(5.dp)
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                        colorFilter = ColorFilter.tint(palette.primary)
                    )
            ) {}
        }
        Spacer(GlanceModifier.width(5.dp))
        if (item.isCancelled) {
            WidgetRoomPill(
                text = "отм.",
                appFont = appFont,
                backgroundColor = palette.errorContainer,
                contentColor = palette.onErrorContainer,
                compact = true,
                maxTextWidth = 40.dp
            )
        } else {
            WidgetRoomPill(
                text = WidgetFormatters.formatRoomRow(item),
                appFont = appFont,
                backgroundColor = if (isNow) palette.primary else palette.surfaceHigh,
                contentColor = if (isNow) palette.onPrimary else if (isPast) palette.onSurfaceVariant else palette.onSurface,
                compact = true,
                maxTextWidth = 64.dp
            )
        }
    }
}

@Composable
fun WidgetPairRow(
    item: ResolvedPairItem,
    index: Int,
    totalCount: Int,
    isNow: Boolean,
    isPast: Boolean,
    compact: Boolean,
    palette: WidgetPalette,
    appFont: AppFont,
    titleMaxWidth: Dp
) {
    val shapeRes = groupedShapeDrawable(index, totalCount, mini = false)
    val vPad = if (compact) 6.dp else 7.5.dp
    val hPad = if (compact) 10.dp else 11.dp
    val circleSize = if (compact) 25.dp else 28.dp

    if (item.isEmptySlot) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(
                    imageProvider = ImageProvider(shapeRes),
                    colorFilter = ColorFilter.tint(palette.surfaceLowest)
                )
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = hPad, vertical = vPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(circleSize)
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                        colorFilter = ColorFilter.tint(palette.surfaceHigh)
                    ),
                contentAlignment = Alignment.Center
            ) {
                WidgetText(
                    text = item.pairNumber.toString(),
                    appFont = appFont,
                    color = palette.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxWidth = 20.dp
                )
            }
            Spacer(GlanceModifier.width(7.dp))
            WidgetText(
                text = WidgetFormatters.formatTime(item.timeSlot.start),
                appFont = appFont,
                color = palette.onSurfaceVariant,
                fontSize = 11.sp,
                maxWidth = 38.dp,
                tabularNums = true
            )
            Spacer(GlanceModifier.width(8.dp))
            WidgetText(
                text = "Окно",
                appFont = appFont,
                color = palette.onSurfaceVariant,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxWidth = titleMaxWidth,
                modifier = GlanceModifier.defaultWeight()
            )
        }
        return
    }

    val cardBg = when {
        isNow -> palette.primaryContainer
        item.isCancelled || isPast -> palette.surfaceLowest
        else -> palette.surfaceLow
    }
    val titleColor = when {
        isNow -> palette.onPrimaryContainer
        item.isCancelled || isPast -> palette.onSurfaceVariant
        else -> palette.onSurface
    }
    val metaColor = when {
        isNow -> palette.onPrimaryContainerMuted
        else -> palette.onSurfaceVariant
    }
    val circleBg = when {
        isNow -> palette.primary
        isPast || item.isCancelled -> palette.surfaceHigh
        else -> palette.surfaceHighest
    }
    val circleFg = when {
        isNow -> palette.onPrimary
        isPast || item.isCancelled -> palette.onSurfaceVariant
        else -> palette.onSurface
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(
                imageProvider = ImageProvider(shapeRes),
                colorFilter = ColorFilter.tint(cardBg)
            )
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(circleSize)
                .background(
                    imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                    colorFilter = ColorFilter.tint(circleBg)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isPast) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = "Завершена",
                    colorFilter = ColorFilter.tint(circleFg),
                    modifier = GlanceModifier.size(13.dp)
                )
            } else {
                WidgetText(
                    text = item.pairNumber.toString(),
                    appFont = appFont,
                    color = circleFg,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxWidth = 20.dp
                )
            }
        }
        Spacer(GlanceModifier.width(7.dp))
        WidgetText(
            text = WidgetFormatters.formatTime(item.timeSlot.start),
            appFont = appFont,
            color = metaColor,
            fontSize = 11.sp,
            maxWidth = 38.dp,
            tabularNums = true
        )
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            WidgetText(
                text = item.shortTitle,
                appFont = appFont,
                color = titleColor,
                fontSize = if (compact) 12.sp else 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxWidth = titleMaxWidth,
                maxLines = 1,
                strikethrough = item.isCancelled
            )
            if (!compact) {
                val teacherSub = if (item.changeType == ChangeType.REPLACED) {
                    "${item.teacherFull} · замена"
                } else {
                    item.teacherFull.ifBlank { "—" }
                }
                WidgetText(
                    text = teacherSub,
                    appFont = appFont,
                    color = metaColor,
                    fontSize = 10.5.sp,
                    maxWidth = titleMaxWidth,
                    maxLines = 1,
                    strikethrough = item.isCancelled
                )
            }
        }
        if (compact && item.changeType == ChangeType.REPLACED) {
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(5.dp)
                    .background(
                        imageProvider = ImageProvider(R.drawable.bg_widget_pill),
                        colorFilter = ColorFilter.tint(palette.primary)
                    )
            ) {}
        }
        Spacer(GlanceModifier.width(6.dp))
        if (item.isCancelled) {
            WidgetRoomPill(
                text = "отм.",
                appFont = appFont,
                backgroundColor = palette.errorContainer,
                contentColor = palette.onErrorContainer,
                compact = true,
                maxTextWidth = 44.dp
            )
        } else {
            WidgetRoomPill(
                text = WidgetFormatters.formatRoomRow(item),
                appFont = appFont,
                backgroundColor = if (isNow) palette.primary else palette.surfaceHigh,
                contentColor = if (isNow) palette.onPrimary else if (isPast) palette.onSurfaceVariant else palette.onSurface,
                compact = true,
                maxTextWidth = 72.dp
            )
        }
    }
}
