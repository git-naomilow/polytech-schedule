package kz.polytech.schedule

import kz.polytech.schedule.domain.ScheduleResolver
import kz.polytech.schedule.model.BellSettings
import kz.polytech.schedule.model.CountdownFormat
import kz.polytech.schedule.model.CurrentMomentState
import kz.polytech.schedule.model.DayChangesRecord
import kz.polytech.schedule.model.RawPairOverride
import kz.polytech.schedule.widget.WidgetFormatters
import kz.polytech.schedule.widget.WidgetScheduleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class WidgetLogicTest {

    @Test
    fun testEvaluateCurrentMomentExactSecondsAndWindow() {
        val monday = LocalDate.of(2026, 12, 7) // Base schedule pairs 1..4
        val pairs = ScheduleResolver.resolveDaySchedule(monday, BellSettings(), null)

        val before = ScheduleResolver.evaluateCurrentMoment(pairs, LocalTime.of(8, 5, 15))
        assertTrue(before is CurrentMomentState.BeforeClasses)
        before as CurrentMomentState.BeforeClasses
        assertEquals(24L, before.minutesUntilStart)
        assertEquals(24L * 60 + 45L, before.secondsUntilStart)

        val inClass = ScheduleResolver.evaluateCurrentMoment(pairs, LocalTime.of(9, 15, 30))
        assertTrue(inClass is CurrentMomentState.InClass)
        inClass as CurrentMomentState.InClass
        assertEquals(1, inClass.current.pairNumber)
        assertEquals(45L, inClass.minutesRemaining)
        assertEquals(44L * 60 + 30L, inClass.secondsRemaining)

        val onBreak = ScheduleResolver.evaluateCurrentMoment(pairs, LocalTime.of(10, 5, 0))
        assertTrue(onBreak is CurrentMomentState.OnBreak)
        onBreak as CurrentMomentState.OnBreak
        assertFalse(onBreak.isWindow)
        assertEquals(2, onBreak.nextPair.pairNumber)
        assertEquals(5L, onBreak.minutesUntilStart)
        assertEquals(300L, onBreak.secondsUntilStart)

        // Cancel pair 2 on Monday -> break between pair 1 and 3 becomes a window
        val withWindow = ScheduleResolver.resolveDaySchedule(
            monday,
            BellSettings(),
            DayChangesRecord(monday, 999, "", "", listOf(RawPairOverride(2, "нет", "")))
        )
        val windowState = ScheduleResolver.evaluateCurrentMoment(withWindow, LocalTime.of(11, 0, 10))
        assertTrue(windowState is CurrentMomentState.OnBreak)
        windowState as CurrentMomentState.OnBreak
        assertTrue(windowState.isWindow)
        assertEquals(3, windowState.nextPair.pairNumber)
        assertEquals(69L * 60 + 50L, windowState.secondsUntilStart)

        val finished = ScheduleResolver.evaluateCurrentMoment(pairs, LocalTime.of(19, 0, 0))
        assertTrue(finished is CurrentMomentState.ClassesFinished)
        assertEquals(4, (finished as CurrentMomentState.ClassesFinished).lastFinishedPair?.pairNumber)

        val sunday = LocalDate.of(2026, 12, 6)
        val sundayPairs = ScheduleResolver.resolveDaySchedule(sunday, BellSettings(), null)
        assertEquals(CurrentMomentState.DayOffNoClasses, ScheduleResolver.evaluateCurrentMoment(sundayPairs, LocalTime.of(12, 0)))
    }

    @Test
    fun testWidgetScheduleCalculatorBatteryOptimization() {
        val monday = LocalDate.of(2026, 12, 7)
        val pairs = ScheduleResolver.resolveDaySchedule(monday, BellSettings(), null)

        // CHRONOMETER during class schedules 5-min progress ticks, capped by bell end +1s
        assertEquals(
            LocalDateTime.of(monday, LocalTime.of(10, 15, 1)),
            WidgetScheduleCalculator.computeNextUpdateTime(
                monday, LocalTime.of(10, 12, 0), pairs, CountdownFormat.CHRONOMETER
            )
        )
        assertEquals(
            LocalDateTime.of(monday, LocalTime.of(11, 40, 1)),
            WidgetScheduleCalculator.computeNextUpdateTime(
                monday, LocalTime.of(11, 37, 0), pairs, CountdownFormat.CHRONOMETER
            )
        )

        // MINUTES mode updates every aligned minute +1s
        assertEquals(
            LocalDateTime.of(monday, LocalTime.of(10, 13, 1)),
            WidgetScheduleCalculator.computeNextUpdateTime(
                monday, LocalTime.of(10, 12, 30), pairs, CountdownFormat.MINUTES
            )
        )

        // CHRONOMETER during break sleeps cleanly until next pair start +1s (0 wakeups during break)
        assertEquals(
            LocalDateTime.of(monday, LocalTime.of(10, 10, 1)),
            WidgetScheduleCalculator.computeNextUpdateTime(
                monday, LocalTime.of(10, 2, 15), pairs, CountdownFormat.CHRONOMETER
            )
        )

        // After classes or on weekend -> single wakeup at 00:01 next day
        assertEquals(
            LocalDateTime.of(monday.plusDays(1), LocalTime.of(0, 1, 0)),
            WidgetScheduleCalculator.computeNextUpdateTime(
                monday, LocalTime.of(19, 0, 0), pairs, CountdownFormat.CHRONOMETER
            )
        )
        val sunday = LocalDate.of(2026, 12, 6)
        val sundayPairs = ScheduleResolver.resolveDaySchedule(sunday, BellSettings(), null)
        assertEquals(
            LocalDateTime.of(monday, LocalTime.of(0, 1, 0)),
            WidgetScheduleCalculator.computeNextUpdateTime(
                sunday, LocalTime.of(11, 0, 0), sundayPairs, CountdownFormat.MINUTES
            )
        )
    }

    @Test
    fun testWidgetFormatters() {
        assertEquals("1 ч 27 мин", WidgetFormatters.formatMinutes(87))
        assertEquals("1 ч", WidgetFormatters.formatMinutes(60))
        assertEquals("38 мин", WidgetFormatters.formatMinutes(38))

        assertEquals("37:42", WidgetFormatters.formatChronometer(37 * 60 + 42L))
        assertEquals("1:27:14", WidgetFormatters.formatChronometer(3600 + 27 * 60 + 14L))

        assertTrue(WidgetFormatters.isLongCountdown("1 ч 27 мин"))
        assertTrue(WidgetFormatters.isLongCountdown("1:27:14"))
        assertFalse(WidgetFormatters.isLongCountdown("38 мин"))
        assertFalse(WidgetFormatters.isLongCountdown("37:42"))
    }
}
