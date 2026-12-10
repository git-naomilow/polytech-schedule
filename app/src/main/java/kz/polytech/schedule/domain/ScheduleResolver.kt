package kz.polytech.schedule.domain

import kz.polytech.schedule.model.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

object ScheduleResolver {

    fun resolveDaySchedule(
        date: LocalDate,
        bellSettings: BellSettings,
        changesRecord: DayChangesRecord?
    ): List<ResolvedPairItem> {
        val slots = PolytechData.buildTimeSlots(bellSettings).associateBy { it.pairNumber }
        val baseForDay = PolytechData.baseSchedule
            .filter { it.dayOfWeek == date.dayOfWeek }
            .associateBy { it.pairNumber }
        val overridesByPair = changesRecord
            ?.takeIf { it.targetDate == date }
            ?.overrides
            ?.associateBy { it.pairNumber }
            .orEmpty()

        val items = mutableListOf<ResolvedPairItem>()
        for (pairNum in 1..6) {
            val slot = slots[pairNum] ?: PairTimeSlot(pairNum, LocalTime.of(8, 30), LocalTime.of(10, 0))
            val baseEntry = baseForDay[pairNum]
            val baseDisc = baseEntry?.let { PolytechData.disciplineById[it.disciplineId] }
            val baseRoom = baseEntry?.roomOverride ?: baseDisc?.defaultRoom.orEmpty()
            val override = overridesByPair[pairNum]

            if (override == null) {
                if (baseDisc == null) {
                    items.add(
                        ResolvedPairItem(
                            pairNumber = pairNum,
                            timeSlot = slot,
                            isCancelled = false,
                            isEmptySlot = true,
                            isOnline = false,
                            subjectTitle = "",
                            shortTitle = "",
                            teacherFull = "",
                            teacherSurname = "",
                            room = "",
                            changeType = ChangeType.NONE,
                            changeBadgeText = null
                        )
                    )
                } else {
                    items.add(
                        ResolvedPairItem(
                            pairNumber = pairNum,
                            timeSlot = slot,
                            isCancelled = false,
                            isEmptySlot = false,
                            isOnline = false,
                            subjectTitle = baseDisc.fullTitle,
                            shortTitle = baseDisc.shortTitle,
                            teacherFull = baseDisc.teacherFull,
                            teacherSurname = baseDisc.teacherSurname,
                            room = baseRoom,
                            changeType = ChangeType.NONE,
                            changeBadgeText = null
                        )
                    )
                }
            } else {
                when (val matched = SubjectMatcher.matchSubject(override.rawSubject)) {
                    is MatchedOverrideSubject.Cancelled -> {
                        if (baseDisc != null) {
                            items.add(
                                ResolvedPairItem(
                                    pairNumber = pairNum,
                                    timeSlot = slot,
                                    isCancelled = true,
                                    isEmptySlot = false,
                                    isOnline = false,
                                    subjectTitle = baseDisc.fullTitle,
                                    shortTitle = baseDisc.shortTitle,
                                    teacherFull = baseDisc.teacherFull,
                                    teacherSurname = baseDisc.teacherSurname,
                                    room = "Нет пары",
                                    changeType = ChangeType.CANCELLED,
                                    changeBadgeText = "Отменена (${baseDisc.teacherFull})",
                                    previousTeacherFull = baseDisc.teacherFull,
                                    previousSubjectTitle = baseDisc.fullTitle,
                                    previousRoom = baseRoom
                                )
                            )
                        } else {
                            // Wasn't in base schedule anyway, and marked "нет"
                            items.add(
                                ResolvedPairItem(
                                    pairNumber = pairNum,
                                    timeSlot = slot,
                                    isCancelled = false,
                                    isEmptySlot = true,
                                    isOnline = false,
                                    subjectTitle = "",
                                    shortTitle = "",
                                    teacherFull = "",
                                    teacherSurname = "",
                                    room = "",
                                    changeType = ChangeType.NONE,
                                    changeBadgeText = null
                                )
                            )
                        }
                    }

                    is MatchedOverrideSubject.KnownDiscipline -> {
                        val newDisc = matched.discipline
                        val online = SubjectMatcher.isOnlineRoom(override.rawRoom)
                        val resolvedRoom = SubjectMatcher.formatRoom(override.rawRoom, newDisc.defaultRoom)

                        val changeType: ChangeType
                        val badge: String

                        when {
                            baseDisc == null -> {
                                changeType = ChangeType.ADDED
                                badge = if (online) "Добавлена • Онлайн" else "Добавлена пара"
                            }
                            baseDisc.id == newDisc.id && online -> {
                                changeType = ChangeType.ONLINE
                                badge = "Переведена в онлайн (был каб. $baseRoom)"
                            }
                            baseDisc.id == newDisc.id -> {
                                changeType = ChangeType.ROOM_CHANGED
                                badge = if (baseRoom == "уточняется в ТГК" || baseRoom.isBlank()) {
                                    "Назначен каб. $resolvedRoom"
                                } else {
                                    "Смена кабинета (был $baseRoom)"
                                }
                            }
                            else -> {
                                changeType = ChangeType.REPLACED
                                badge = buildString {
                                    append("Замена • вместо ${baseDisc.teacherGenitive}")
                                    if (online) append(" • Онлайн")
                                }
                            }
                        }

                        items.add(
                            ResolvedPairItem(
                                pairNumber = pairNum,
                                timeSlot = slot,
                                isCancelled = false,
                                isEmptySlot = false,
                                isOnline = online,
                                subjectTitle = newDisc.fullTitle,
                                shortTitle = newDisc.shortTitle,
                                teacherFull = newDisc.teacherFull,
                                teacherSurname = newDisc.teacherSurname,
                                room = resolvedRoom,
                                changeType = changeType,
                                changeBadgeText = badge,
                                previousTeacherFull = baseDisc?.teacherFull,
                                previousSubjectTitle = baseDisc?.fullTitle,
                                previousRoom = baseRoom.takeIf { it.isNotBlank() }
                            )
                        )
                    }

                    is MatchedOverrideSubject.UnknownDiscipline -> {
                        val cleanTitle = matched.cleanTitle.trim()
                        val compactLen = cleanTitle.count { it.isLetterOrDigit() }
                        val online = SubjectMatcher.isOnlineRoom(override.rawRoom)
                        val hasRoom = override.rawRoom.isNotBlank()

                        when {
                            // Пустой/короткий (<=4 букв) неопознанный OCR-текст без кабинета -> отмена ("нет"/"окно"), а не битая замена
                            !hasRoom && compactLen <= 4 -> {
                                if (baseDisc != null) {
                                    items.add(
                                        ResolvedPairItem(
                                            pairNumber = pairNum,
                                            timeSlot = slot,
                                            isCancelled = true,
                                            isEmptySlot = false,
                                            isOnline = false,
                                            subjectTitle = baseDisc.fullTitle,
                                            shortTitle = baseDisc.shortTitle,
                                            teacherFull = baseDisc.teacherFull,
                                            teacherSurname = baseDisc.teacherSurname,
                                            room = "Нет пары",
                                            changeType = ChangeType.CANCELLED,
                                            changeBadgeText = "Отменена (${baseDisc.teacherFull})",
                                            previousTeacherFull = baseDisc.teacherFull,
                                            previousSubjectTitle = baseDisc.fullTitle,
                                            previousRoom = baseRoom
                                        )
                                    )
                                } else {
                                    items.add(
                                        ResolvedPairItem(
                                            pairNumber = pairNum,
                                            timeSlot = slot,
                                            isCancelled = false,
                                            isEmptySlot = true,
                                            isOnline = false,
                                            subjectTitle = "",
                                            shortTitle = "",
                                            teacherFull = "",
                                            teacherSurname = "",
                                            room = "",
                                            changeType = ChangeType.NONE,
                                            changeBadgeText = null
                                        )
                                    )
                                }
                            }
                            // Пустой предмет, но есть кабинет/онлайн и есть базовая пара -> считаем переносом кабинета/онлайн
                            cleanTitle.isBlank() && baseDisc != null -> {
                                val resolvedRoom = SubjectMatcher.formatRoom(override.rawRoom, baseRoom)
                                val changeType = if (online) ChangeType.ONLINE else ChangeType.ROOM_CHANGED
                                val badge = if (online) {
                                    "Переведена в онлайн (был каб. $baseRoom)"
                                } else {
                                    "Смена кабинета (был $baseRoom)"
                                }
                                items.add(
                                    ResolvedPairItem(
                                        pairNumber = pairNum,
                                        timeSlot = slot,
                                        isCancelled = false,
                                        isEmptySlot = false,
                                        isOnline = online,
                                        subjectTitle = baseDisc.fullTitle,
                                        shortTitle = baseDisc.shortTitle,
                                        teacherFull = baseDisc.teacherFull,
                                        teacherSurname = baseDisc.teacherSurname,
                                        room = resolvedRoom,
                                        changeType = changeType,
                                        changeBadgeText = badge,
                                        previousTeacherFull = baseDisc.teacherFull,
                                        previousSubjectTitle = baseDisc.fullTitle,
                                        previousRoom = baseRoom.takeIf { it.isNotBlank() }
                                    )
                                )
                            }
                            else -> {
                                val displayTitle = cleanTitle.ifBlank { "Замена (см. фото из ТГК)" }
                                val resolvedRoom = SubjectMatcher.formatRoom(override.rawRoom, "Уточнить")
                                val changeType = if (baseDisc == null) ChangeType.ADDED else ChangeType.REPLACED
                                val badge = if (baseDisc == null) {
                                    if (online) "Добавлена • Онлайн" else "Добавлена пара"
                                } else {
                                    buildString {
                                        append("Замена • вместо ${baseDisc.teacherGenitive}")
                                        if (online) append(" • Онлайн")
                                    }
                                }

                                items.add(
                                    ResolvedPairItem(
                                        pairNumber = pairNum,
                                        timeSlot = slot,
                                        isCancelled = false,
                                        isEmptySlot = false,
                                        isOnline = online,
                                        subjectTitle = displayTitle,
                                        shortTitle = displayTitle,
                                        teacherFull = "По замене",
                                        teacherSurname = displayTitle,
                                        room = resolvedRoom,
                                        changeType = changeType,
                                        changeBadgeText = badge,
                                        previousTeacherFull = baseDisc?.teacherFull,
                                        previousSubjectTitle = baseDisc?.fullTitle,
                                        previousRoom = baseRoom.takeIf { it.isNotBlank() }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Trim trailing empty slots after last active/cancelled pair, but keep internal gaps ("окна")
        val lastRelevantIndex = items.indexOfLast { !it.isEmptySlot }
        return if (lastRelevantIndex == -1) emptyList() else items.subList(0, lastRelevantIndex + 1)
    }

    fun evaluateCurrentMoment(
        pairs: List<ResolvedPairItem>,
        now: LocalTime
    ): CurrentMomentState {
        val activePairs = pairs.filter { !it.isEmptySlot && !it.isCancelled }
        if (activePairs.isEmpty()) {
            return CurrentMomentState.DayOffNoClasses
        }

        val firstActive = activePairs.first()
        if (now.isBefore(firstActive.timeSlot.start)) {
            val secs = Duration.between(now, firstActive.timeSlot.start).seconds.coerceAtLeast(1)
            val mins = Duration.between(now, firstActive.timeSlot.start).toMinutes().coerceAtLeast(1)
            return CurrentMomentState.BeforeClasses(firstActive, mins, secs)
        }

        for ((idx, item) in activePairs.withIndex()) {
            val start = item.timeSlot.start
            val end = item.timeSlot.end
            if (!now.isBefore(start) && now.isBefore(end)) {
                val totalSec = Duration.between(start, end).seconds.coerceAtLeast(1)
                val elapsedSec = Duration.between(start, now).seconds.coerceAtLeast(0)
                val remSec = (totalSec - elapsedSec).coerceAtLeast(1)
                val remMin = ((remSec + 59) / 60).coerceAtLeast(1)
                val progress = (elapsedSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
                val nextActive = activePairs.getOrNull(idx + 1)
                return CurrentMomentState.InClass(
                    current = item,
                    minutesRemaining = remMin,
                    progressFraction = progress,
                    nextPair = nextActive,
                    secondsRemaining = remSec
                )
            }
            if (now.isBefore(start)) {
                val secs = Duration.between(now, start).seconds.coerceAtLeast(1)
                val mins = Duration.between(now, start).toMinutes().coerceAtLeast(1)
                val prevActive = activePairs.getOrNull(idx - 1)
                val isWindow = prevActive != null && (item.pairNumber - prevActive.pairNumber > 1)
                return CurrentMomentState.OnBreak(
                    nextPair = item,
                    minutesUntilStart = mins,
                    isWindow = isWindow,
                    secondsUntilStart = secs
                )
            }
        }

        return CurrentMomentState.ClassesFinished(activePairs.lastOrNull())
    }

    /**
     * Формирует разговорную утреннюю сводку по фамилиям преподавателей:
     * напр. "2 пара: отменили Стасишину", "4 пара: Абдраимову заменили на Муратова (каб. 1304)"
     */
    fun buildTeacherChangesSummary(
        date: LocalDate,
        resolvedPairs: List<ResolvedPairItem>
    ): List<String> {
        val baseForDay = PolytechData.baseSchedule
            .filter { it.dayOfWeek == date.dayOfWeek }
            .associateBy { it.pairNumber }

        val lines = mutableListOf<String>()

        for (item in resolvedPairs) {
            if (item.changeType == ChangeType.NONE) continue

            val baseDisc = baseForDay[item.pairNumber]?.let { PolytechData.disciplineById[it.disciplineId] }
            val newDisc = PolytechData.disciplines.firstOrNull {
                it.fullTitle == item.subjectTitle && it.teacherFull == item.teacherFull
            }

            val roomHint = when {
                item.isOnline -> " (онлайн)"
                item.room.isNotBlank() && item.room != "Нет пары" -> " (каб. ${item.room})"
                else -> ""
            }

            val line = when (item.changeType) {
                ChangeType.CANCELLED -> {
                    val who = baseDisc?.teacherAccusative ?: item.teacherSurname
                    "${item.pairNumber} пара: отменили $who"
                }
                ChangeType.ONLINE -> {
                    val who = newDisc?.teacherAccusative ?: baseDisc?.teacherAccusative ?: item.teacherSurname
                    "${item.pairNumber} пара: $who перевели на онлайн"
                }
                ChangeType.REPLACED -> {
                    val oldWho = baseDisc?.teacherAccusative ?: (item.previousTeacherFull ?: "пару")
                    val newWho = newDisc?.teacherAccusative ?: item.subjectTitle
                    if (baseDisc != null && newDisc != null && baseDisc.teacherSurname == newDisc.teacherSurname) {
                        "${item.pairNumber} пара: у ${newDisc.teacherGenitive} другой модуль$roomHint"
                    } else {
                        "${item.pairNumber} пара: $oldWho заменили на $newWho$roomHint"
                    }
                }
                ChangeType.ADDED -> {
                    val newWho = newDisc?.teacherAccusative ?: item.subjectTitle
                    "${item.pairNumber} пара: поставили $newWho$roomHint"
                }
                ChangeType.ROOM_CHANGED -> {
                    val whoGen = newDisc?.teacherGenitive ?: item.teacherSurname
                    "${item.pairNumber} пара: у $whoGen теперь каб. ${item.room}"
                }
                ChangeType.NONE -> ""
            }

            if (line.isNotBlank()) {
                lines.add(line)
            }
        }
        return lines
    }
}
