package kz.polytech.schedule.widget

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kz.polytech.schedule.data.AppStorage
import kz.polytech.schedule.data.ScheduleSyncHelper

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val outcome = withContext(Dispatchers.IO) {
            val storage = AppStorage(context.applicationContext)
            ScheduleSyncHelper.syncFromTelegram(
                context = context.applicationContext,
                storage = storage,
                forceReparse = false
            )
        }
        ScheduleWidgetUpdater.refreshAll(context.applicationContext)
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context.applicationContext, outcome.message, Toast.LENGTH_SHORT).show()
        }
    }
}
