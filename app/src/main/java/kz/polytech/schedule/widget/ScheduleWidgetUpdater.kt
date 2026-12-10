package kz.polytech.schedule.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object ScheduleWidgetUpdater {

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            PolyScheduleWidget().updateAll(appContext)
        }
        WidgetUpdateScheduler.scheduleNext(appContext)
    }
}
