package kz.polytech.schedule.widget

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import kz.polytech.schedule.R
import kz.polytech.schedule.ui.theme.AppFont
import java.util.concurrent.ConcurrentHashMap

object WidgetTypefaces {

    private val cache = ConcurrentHashMap<Int, Typeface>()

    fun getBaseTypeface(context: Context, appFont: AppFont, weight: Int): Typeface? {
        val resId = when (appFont) {
            AppFont.SYSTEM -> return null
            AppFont.GOOGLE_SANS -> when {
                weight >= 700 -> R.font.wf_google_sans_bold
                weight >= 600 -> R.font.wf_google_sans_semibold
                else -> R.font.wf_google_sans_regular
            }
            AppFont.ONEST -> when {
                weight >= 700 -> R.font.wf_onest_bold
                weight >= 600 -> R.font.wf_onest_semibold
                else -> R.font.wf_onest_regular
            }
            AppFont.NUNITO -> when {
                weight >= 700 -> R.font.wf_nunito_bold
                weight >= 600 -> R.font.wf_nunito_semibold
                else -> R.font.wf_nunito_regular
            }
            AppFont.OPENDYSLEXIC -> {
                if (weight >= 600) R.font.opendyslexic_bold else R.font.opendyslexic_regular
            }
        }
        return cache[resId] ?: runCatching {
            ResourcesCompat.getFont(context.applicationContext, resId)
        }.getOrNull()?.also { loaded ->
            cache[resId] = loaded
        }
    }

    fun variationSettingsFor(appFont: AppFont, weight: Int): String? = when (appFont) {
        AppFont.GOOGLE_SANS, AppFont.ONEST, AppFont.NUNITO -> "'wght' ${weight.coerceIn(400, 700)}"
        AppFont.SYSTEM, AppFont.OPENDYSLEXIC -> null
    }
}
