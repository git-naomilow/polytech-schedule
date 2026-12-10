package kz.polytech.schedule.widget

import kz.polytech.schedule.model.CountdownFormat
import kz.polytech.schedule.model.PairTimeSlot
import kz.polytech.schedule.model.ResolvedPairItem
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

object WidgetFormatters {

    private val RU = Locale("ru")

    fun formatCountdown(
        seconds: Long,
        minutes: Long,
        format: CountdownFormat
    ): String = when (format) {
        CountdownFormat.MINUTES -> formatMinutes(minutes)
        CountdownFormat.CHRONOMETER -> formatChronometer(seconds)
    }

    fun formatMinutes(total: Long): String {
        val mTotal = total.coerceAtLeast(1)
        val h = mTotal / 60
        val m = mTotal % 60
        return when {
            h > 0 && m > 0 -> "$h ч $m мин"
            h > 0 -> "$h ч"
            else -> "$m мин"
        }
    }

    fun formatChronometer(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(1)
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) {
            "%d:%02d:%02d".format(h, m, s)
        } else {
            "%02d:%02d".format(m, s)
        }
    }

    fun isLongCountdown(text: String): Boolean =
        text.contains('ч') || text.length >= 7

    fun formatRoomHero(item: ResolvedPairItem): String =
        if (item.isOnline) "онлайн" else formatRoomBadgeText(item.room)

    fun formatRoomRow(item: ResolvedPairItem): String =
        if (item.isOnline) "онлайн" else item.room.ifBlank { "—" }

    fun formatRoomBadgeText(room: String): String {
        val trimmed = room.trim()
        return when {
            trimmed.isEmpty() -> "—"
            trimmed.first().isDigit() -> "Каб. $trimmed"
            else -> trimmed
        }
    }

    fun formatTime(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

    fun formatRange(slot: PairTimeSlot): String =
        "${formatTime(slot.start)}–${formatTime(slot.end)}"

    fun formatDateLong(d: LocalDate): String {
        val dow = d.dayOfWeek.getDisplayName(TextStyle.FULL, RU).replaceFirstChar { it.uppercase() }
        val month = d.month.getDisplayName(TextStyle.FULL, RU)
        return "$dow, ${d.dayOfMonth} $month"
    }

    fun pluralPairs(n: Int): String {
        val mod10 = n % 10
        val mod100 = n % 100
        return when {
            mod10 == 1 && mod100 != 11 -> "$n пара"
            mod10 in 2..4 && mod100 !in 12..14 -> "$n пары"
            else -> "$n пар"
        }
    }
}
