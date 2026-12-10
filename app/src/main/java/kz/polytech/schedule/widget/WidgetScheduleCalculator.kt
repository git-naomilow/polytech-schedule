package kz.polytech.schedule.widget

import kz.polytech.schedule.domain.ScheduleResolver
import kz.polytech.schedule.model.CountdownFormat
import kz.polytech.schedule.model.CurrentMomentState
import kz.polytech.schedule.model.ResolvedPairItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object WidgetScheduleCalculator {

    fun computeNextUpdateTime(
        date: LocalDate,
        now: LocalTime,
        pairs: List<ResolvedPairItem>,
        countdownFormat: CountdownFormat
    ): LocalDateTime {
        val moment = ScheduleResolver.evaluateCurrentMoment(pairs, now)
        val nowDt = LocalDateTime.of(date, now)
        val nextMidnight = LocalDateTime.of(date.plusDays(1), LocalTime.of(0, 1))

        return when (moment) {
            is CurrentMomentState.InClass -> {
                val boundaryDt = LocalDateTime.of(date, moment.current.timeSlot.end).plusSeconds(1)
                val stepMinutes = if (countdownFormat == CountdownFormat.CHRONOMETER) 5L else 1L
                val tickDt = nextAlignedTick(nowDt, stepMinutes)
                minOf(boundaryDt, tickDt, nextMidnight)
            }
            is CurrentMomentState.OnBreak -> {
                val boundaryDt = LocalDateTime.of(date, moment.nextPair.timeSlot.start).plusSeconds(1)
                if (countdownFormat == CountdownFormat.CHRONOMETER) {
                    minOf(boundaryDt, nextMidnight)
                } else {
                    val tickDt = nextAlignedTick(nowDt, 1L)
                    minOf(boundaryDt, tickDt, nextMidnight)
                }
            }
            is CurrentMomentState.BeforeClasses -> {
                val startDt = LocalDateTime.of(date, moment.firstPair.timeSlot.start)
                val boundaryDt = startDt.plusSeconds(1)
                if (countdownFormat == CountdownFormat.CHRONOMETER) {
                    val twoHoursBefore = startDt.minusHours(2)
                    if (nowDt.isBefore(twoHoursBefore)) {
                        minOf(twoHoursBefore, nextMidnight)
                    } else {
                        minOf(boundaryDt, nextMidnight)
                    }
                } else {
                    val twoHoursBefore = startDt.minusHours(2)
                    if (nowDt.isBefore(twoHoursBefore)) {
                        minOf(twoHoursBefore, nextMidnight)
                    } else {
                        val tickDt = nextAlignedTick(nowDt, 1L)
                        minOf(boundaryDt, tickDt, nextMidnight)
                    }
                }
            }
            is CurrentMomentState.ClassesFinished,
            CurrentMomentState.DayOffNoClasses -> nextMidnight
        }
    }

    private fun nextAlignedTick(now: LocalDateTime, intervalMinutes: Long): LocalDateTime {
        val cleanHour = now.withMinute(0).withSecond(0).withNano(0)
        val nextSlotMinute = ((now.minute / intervalMinutes) + 1L) * intervalMinutes
        return cleanHour.plusMinutes(nextSlotMinute).plusSeconds(1)
    }
}
