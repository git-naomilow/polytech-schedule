package kz.polytech.schedule.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class DurationMode {
    MIN_90,
    MIN_60,
    CUSTOM
}

enum class CountdownFormat(val label: String, val example: String) {
    MINUTES("Минуты", "38 мин"),
    CHRONOMETER("Таймер", "37:42")
}

data class PairTimeSlot(
    val pairNumber: Int,
    val start: LocalTime,
    val end: LocalTime
) {
    fun formatRange(): String =
        "%02d:%02d – %02d:%02d".format(start.hour, start.minute, end.hour, end.minute)
}

data class DisciplineInfo(
    val id: String,
    val fullTitle: String,
    val shortTitle: String,
    val teacherFull: String,
    val teacherSurname: String,
    val teacherAccusative: String, // кого? (отменили Стасишину, заменили Абдрахманову на Муратова)
    val teacherGenitive: String,   // у кого? (у Муратова кабинет 1304)
    val defaultRoom: String,
    val keywords: List<String>
)

enum class ChangeType {
    NONE,           // Без изменений (по основному расписанию)
    CANCELLED,      // Отменена ("нет" / "окно")
    ONLINE,         // Переведена в онлайн ("онл")
    REPLACED,       // Заменена на другой предмет / другого преподавателя
    ADDED,          // Добавлена новая пара (в основном расписании не было)
    ROOM_CHANGED    // Тот же предмет, но изменился/уточнился кабинет
}

data class RawPairOverride(
    val pairNumber: Int,
    val rawSubject: String,
    val rawRoom: String,
    val subgroup: String = ""
)

data class DayChangesRecord(
    val targetDate: LocalDate,
    val postId: Int,
    val imageUrl: String,
    val caption: String,
    val overrides: List<RawPairOverride>,
    val parsedAtEpochMs: Long = System.currentTimeMillis(),
    val parserVersion: Int = 1
)

data class ResolvedPairItem(
    val pairNumber: Int,
    val timeSlot: PairTimeSlot,
    val isCancelled: Boolean,
    val isEmptySlot: Boolean, // вообще нет пары и не было (пустая ячейка)
    val isOnline: Boolean,
    val subjectTitle: String,
    val shortTitle: String,
    val teacherFull: String,
    val teacherSurname: String,
    val room: String,
    val changeType: ChangeType,
    val changeBadgeText: String?,      // Напр.: "Замена • была Абдраимова Г.Ф." или "Онлайн" или "Отменена"
    val previousTeacherFull: String? = null,
    val previousSubjectTitle: String? = null,
    val previousRoom: String? = null
)

sealed class CurrentMomentState {
    data class InClass(
        val current: ResolvedPairItem,
        val minutesRemaining: Long,
        val progressFraction: Float,
        val nextPair: ResolvedPairItem?,
        val secondsRemaining: Long = minutesRemaining * 60
    ) : CurrentMomentState()

    data class OnBreak(
        val nextPair: ResolvedPairItem,
        val minutesUntilStart: Long,
        val isWindow: Boolean, // true если между парами окно (отменили пару или пустой слот)
        val secondsUntilStart: Long = minutesUntilStart * 60
    ) : CurrentMomentState()

    data class BeforeClasses(
        val firstPair: ResolvedPairItem,
        val minutesUntilStart: Long,
        val secondsUntilStart: Long = minutesUntilStart * 60
    ) : CurrentMomentState()

    data class ClassesFinished(
        val lastFinishedPair: ResolvedPairItem?
    ) : CurrentMomentState()

    data object DayOffNoClasses : CurrentMomentState()
}

data class BellSettings(
    val mode: DurationMode = DurationMode.MIN_90,
    val customDurationMinutes: Int = 75,
    val customFirstStartHour: Int = 8,
    val customFirstStartMinute: Int = 30,
    val customSlotsOverride: Map<Int, PairTimeSlot> = emptyMap()
)

data class BasePairEntry(
    val dayOfWeek: DayOfWeek,
    val pairNumber: Int,
    val disciplineId: String,
    val roomOverride: String? = null
)
