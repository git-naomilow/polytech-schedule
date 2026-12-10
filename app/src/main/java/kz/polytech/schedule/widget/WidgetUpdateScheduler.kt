package kz.polytech.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import kz.polytech.schedule.data.AppStorage
import kz.polytech.schedule.domain.ScheduleResolver
import kz.polytech.schedule.model.CountdownFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object WidgetUpdateScheduler {

    const val ACTION_WIDGET_TICK = "kz.polytech.schedule.action.WIDGET_TICK"
    private const val REQUEST_CODE_TICK = 4102

    fun hasAnyActiveWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        val nowIds = manager.getAppWidgetIds(ComponentName(context, PolyScheduleNowWidgetReceiver::class.java))
        val dayIds = manager.getAppWidgetIds(ComponentName(context, PolyScheduleDayWidgetReceiver::class.java))
        return nowIds.isNotEmpty() || dayIds.isNotEmpty()
    }

    fun scheduleNext(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val pending = buildTickPendingIntent(appContext)

        if (!hasAnyActiveWidgets(appContext)) {
            alarmManager.cancel(pending)
            return
        }

        val storage = AppStorage(appContext)
        val today = LocalDate.now()
        val now = LocalTime.now()
        val bell = storage.loadBellSettings()
        val changes = storage.loadDayChanges(today)
        val pairs = ScheduleResolver.resolveDaySchedule(today, bell, changes)
        val countdownFormat = runCatching {
            CountdownFormat.valueOf(storage.getCountdownFormatName())
        }.getOrDefault(CountdownFormat.MINUTES)

        val nextDt = WidgetScheduleCalculator.computeNextUpdateTime(
            date = today,
            now = now,
            pairs = pairs,
            countdownFormat = countdownFormat
        )
        val triggerMillis = nextDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            .coerceAtLeast(System.currentTimeMillis() + 5_000L)

        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerMillis, pending)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildTickPendingIntent(appContext))
    }

    private fun buildTickPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetBoundaryReceiver::class.java).apply {
            action = ACTION_WIDGET_TICK
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TICK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
