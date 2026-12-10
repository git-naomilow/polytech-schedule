package kz.polytech.schedule.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import kz.polytech.schedule.R
import kz.polytech.schedule.ui.theme.AccentTheme
import kz.polytech.schedule.ui.theme.darkColorSchemeFor
import kz.polytech.schedule.ui.theme.lightColorSchemeFor

data class WidgetPalette(
    val primary: GlanceColorProvider,
    val onPrimary: GlanceColorProvider,
    val primaryContainer: GlanceColorProvider,
    val onPrimaryContainer: GlanceColorProvider,
    val onPrimaryContainerMuted: GlanceColorProvider,
    val secondaryContainer: GlanceColorProvider,
    val onSecondaryContainer: GlanceColorProvider,
    val onSecondaryContainerMuted: GlanceColorProvider,
    val errorContainer: GlanceColorProvider,
    val onErrorContainer: GlanceColorProvider,
    val surfaceLowest: GlanceColorProvider,
    val surfaceLow: GlanceColorProvider,
    val surfaceContainer: GlanceColorProvider,
    val surfaceHigh: GlanceColorProvider,
    val surfaceHighest: GlanceColorProvider,
    val onSurface: GlanceColorProvider,
    val onSurfaceVariant: GlanceColorProvider,
    val track: GlanceColorProvider,
    val stopDot: GlanceColorProvider,
    val subtleChipOnPrimary: GlanceColorProvider,
    val subtleDividerOnSecondary: GlanceColorProvider
)

object WidgetColors {

    fun resolvePalette(accentTheme: AccentTheme): WidgetPalette {
        if (accentTheme == AccentTheme.DYNAMIC) {
            return dynamicPalette()
        }
        val light = lightColorSchemeFor(accentTheme)
        val dark = darkColorSchemeFor(accentTheme)

        return WidgetPalette(
            primary = ColorProvider(light.primary, dark.primary),
            onPrimary = ColorProvider(light.onPrimary, dark.onPrimary),
            primaryContainer = ColorProvider(light.primaryContainer, dark.primaryContainer),
            onPrimaryContainer = ColorProvider(light.onPrimaryContainer, dark.onPrimaryContainer),
            onPrimaryContainerMuted = ColorProvider(
                light.onPrimaryContainer.copy(alpha = 0.80f),
                dark.onPrimaryContainer.copy(alpha = 0.80f)
            ),
            secondaryContainer = ColorProvider(light.secondaryContainer, dark.secondaryContainer),
            onSecondaryContainer = ColorProvider(light.onSecondaryContainer, dark.onSecondaryContainer),
            onSecondaryContainerMuted = ColorProvider(
                light.onSecondaryContainer.copy(alpha = 0.80f),
                dark.onSecondaryContainer.copy(alpha = 0.80f)
            ),
            errorContainer = ColorProvider(light.errorContainer, dark.errorContainer),
            onErrorContainer = ColorProvider(light.onErrorContainer, dark.onErrorContainer),
            surfaceLowest = ColorProvider(light.surfaceContainerLowest, dark.surfaceContainerLowest),
            surfaceLow = ColorProvider(light.surfaceContainerLow, dark.surfaceContainerLow),
            surfaceContainer = ColorProvider(light.surfaceContainer, dark.surfaceContainer),
            surfaceHigh = ColorProvider(light.surfaceContainerHigh, dark.surfaceContainerHigh),
            surfaceHighest = ColorProvider(light.surfaceContainerHighest, dark.surfaceContainerHighest),
            onSurface = ColorProvider(light.onSurface, dark.onSurface),
            onSurfaceVariant = ColorProvider(light.onSurfaceVariant, dark.onSurfaceVariant),
            track = ColorProvider(
                light.onPrimaryContainer.copy(alpha = 0.14f),
                dark.onPrimaryContainer.copy(alpha = 0.16f)
            ),
            stopDot = ColorProvider(
                light.primary.copy(alpha = 0.72f),
                dark.primary.copy(alpha = 0.72f)
            ),
            subtleChipOnPrimary = ColorProvider(
                light.onPrimaryContainer.copy(alpha = 0.10f),
                dark.onPrimaryContainer.copy(alpha = 0.14f)
            ),
            subtleDividerOnSecondary = ColorProvider(
                light.onSecondaryContainer.copy(alpha = 0.14f),
                dark.onSecondaryContainer.copy(alpha = 0.18f)
            )
        )
    }

    private fun dynamicPalette(): WidgetPalette = WidgetPalette(
        primary = GlanceColorProvider(R.color.widget_dyn_primary),
        onPrimary = GlanceColorProvider(R.color.widget_dyn_on_primary),
        primaryContainer = GlanceColorProvider(R.color.widget_dyn_primary_container),
        onPrimaryContainer = GlanceColorProvider(R.color.widget_dyn_on_primary_container),
        onPrimaryContainerMuted = GlanceColorProvider(R.color.widget_dyn_on_primary_muted),
        secondaryContainer = GlanceColorProvider(R.color.widget_dyn_secondary_container),
        onSecondaryContainer = GlanceColorProvider(R.color.widget_dyn_on_secondary_container),
        onSecondaryContainerMuted = GlanceColorProvider(R.color.widget_dyn_on_secondary_muted),
        errorContainer = GlanceColorProvider(R.color.widget_dyn_error_container),
        onErrorContainer = GlanceColorProvider(R.color.widget_dyn_on_error_container),
        surfaceLowest = GlanceColorProvider(R.color.widget_dyn_surface_lowest),
        surfaceLow = GlanceColorProvider(R.color.widget_dyn_surface_low),
        surfaceContainer = GlanceColorProvider(R.color.widget_dyn_surface),
        surfaceHigh = GlanceColorProvider(R.color.widget_dyn_surface_high),
        surfaceHighest = GlanceColorProvider(R.color.widget_dyn_surface_highest),
        onSurface = GlanceColorProvider(R.color.widget_dyn_on_surface),
        onSurfaceVariant = GlanceColorProvider(R.color.widget_dyn_on_surface_variant),
        track = GlanceColorProvider(R.color.widget_dyn_track),
        stopDot = GlanceColorProvider(R.color.widget_dyn_stop_dot),
        subtleChipOnPrimary = ColorProvider(
            day = Color(0x1A001A43),
            night = Color(0x24D8E2FF)
        ),
        subtleDividerOnSecondary = ColorProvider(
            day = Color(0x24131B2C),
            night = Color(0x2EDBE2F9)
        )
    )

    fun resolveColorInt(context: Context, provider: GlanceColorProvider): Int =
        provider.getColor(context).toArgb()
}
