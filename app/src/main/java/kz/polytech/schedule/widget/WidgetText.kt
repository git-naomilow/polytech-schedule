package kz.polytech.schedule.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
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
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kz.polytech.schedule.ui.theme.AppFont
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun WidgetText(
    text: String,
    appFont: AppFont,
    color: ColorProvider,
    fontSize: TextUnit,
    maxWidth: Dp,
    modifier: GlanceModifier = GlanceModifier,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Start,
    strikethrough: Boolean = false,
    tabularNums: Boolean = false,
    letterSpacingEm: Float = 0f
) {
    if (appFont == AppFont.SYSTEM) {
        Text(
            text = text,
            modifier = modifier,
            maxLines = maxLines,
            style = TextStyle(
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                textAlign = textAlign,
                textDecoration = if (strikethrough) TextDecoration.LineThrough else null
            )
        )
        return
    }

    val context = LocalContext.current
    val weightInt = when (fontWeight) {
        FontWeight.Bold -> 700
        FontWeight.Medium -> 600
        else -> 400
    }
    val scale = context.resources.displayMetrics.density.coerceIn(1.5f, 2.0f)
    val bmp = renderTextBitmap(
        context = context,
        text = text.ifEmpty { " " },
        appFont = appFont,
        weight = weightInt,
        fontSizeSp = fontSize.value,
        maxWidthDp = maxWidth.value,
        maxLines = maxLines,
        textAlign = textAlign,
        strikethrough = strikethrough,
        tabularNums = tabularNums,
        letterSpacingEm = letterSpacingEm,
        scale = scale
    )
    val boxAlign = when (textAlign) {
        TextAlign.Center -> Alignment.Center
        TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val wDp = (bmp.width / scale).dp
    val hDp = (bmp.height / scale).dp

    Box(modifier = modifier, contentAlignment = boxAlign) {
        Image(
            provider = ImageProvider(bmp),
            contentDescription = text,
            colorFilter = ColorFilter.tint(color),
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.width(wDp).height(hDp)
        )
    }
}

private fun renderTextBitmap(
    context: Context,
    text: String,
    appFont: AppFont,
    weight: Int,
    fontSizeSp: Float,
    maxWidthDp: Float,
    maxLines: Int,
    textAlign: TextAlign,
    strikethrough: Boolean,
    tabularNums: Boolean,
    letterSpacingEm: Float,
    scale: Float
): Bitmap {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = fontSizeSp * scale
        typeface = WidgetTypefaces.getBaseTypeface(context, appFont, weight)
        isStrikeThruText = strikethrough
        if (letterSpacingEm != 0f) {
            letterSpacing = letterSpacingEm
        }
        val features = buildList {
            if (tabularNums) add("tnum")
        }.joinToString(", ")
        if (features.isNotEmpty()) {
            fontFeatureSettings = features
        }
        WidgetTypefaces.variationSettingsFor(appFont, weight)?.let {
            fontVariationSettings = it
        }
    }

    val maxAvailPx = (maxWidthDp * scale).roundToInt().coerceIn(8, 1200)
    val layoutAlign = when (textAlign) {
        TextAlign.Center -> Layout.Alignment.ALIGN_CENTER
        TextAlign.End, TextAlign.Right -> Layout.Alignment.ALIGN_OPPOSITE
        else -> Layout.Alignment.ALIGN_NORMAL
    }

    val measured = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, maxAvailPx)
        .setAlignment(layoutAlign)
        .setMaxLines(maxLines.coerceAtLeast(1))
        .setEllipsize(TextUtils.TruncateAt.END)
        .setIncludePad(false)
        .build()

    var maxLineW = 1
    for (i in 0 until measured.lineCount) {
        maxLineW = maxOf(maxLineW, ceil(measured.getLineWidth(i)).toInt())
    }
    val finalWidth = maxLineW.coerceIn(1, maxAvailPx)
    val finalLayout = if (finalWidth < maxAvailPx) {
        StaticLayout.Builder
            .obtain(text, 0, text.length, paint, finalWidth)
            .setAlignment(layoutAlign)
            .setMaxLines(maxLines.coerceAtLeast(1))
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
    } else {
        measured
    }

    val bmpWidth = (finalWidth + 2).coerceAtLeast(2)
    val bmpHeight = (finalLayout.height + 2).coerceAtLeast(2)
    val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.translate(1f, 1f)
    finalLayout.draw(canvas)
    return bitmap
}
