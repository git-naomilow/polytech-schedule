package kz.polytech.schedule.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kz.polytech.schedule.data.AppStorage
import kz.polytech.schedule.domain.ScheduleResolver
import kz.polytech.schedule.model.*
import kz.polytech.schedule.parser.AndroidTesseractOcrEngine
import kz.polytech.schedule.parser.GeminiVisionParser
import kz.polytech.schedule.parser.TableGridParser
import kz.polytech.schedule.parser.TelegramScraper
import kz.polytech.schedule.ui.theme.AccentTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

data class UiState(
    val todayDate: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val nowTime: LocalTime = LocalTime.now(),
    val bellSettings: BellSettings = BellSettings(),
    val pairsForSelectedDate: List<ResolvedPairItem> = emptyList(),
    val todayMoment: CurrentMomentState = CurrentMomentState.DayOffNoClasses,
    val changesRecordForSelectedDate: DayChangesRecord? = null,
    val teacherSummaryForSelectedDate: List<String> = emptyList(),
    val datesWithChanges: Set<LocalDate> = emptySet(),
    val cachedSheetFile: File? = null,
    val showTeacherSummaryDialog: Boolean = false,
    val summaryDialogDate: LocalDate = LocalDate.now(),
    val summaryDialogLines: List<String> = emptyList(),
    val summaryDialogLineup: List<String> = emptyList(),
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val geminiApiKey: String = "",
    val accentTheme: AccentTheme = AccentTheme.DYNAMIC
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = AppStorage(application)
    private var ocrEngine: AndroidTesseractOcrEngine? = null

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        val initialBell = storage.loadBellSettings()
        val apiKey = storage.getGeminiApiKey()
        val initialAccent = runCatching {
            AccentTheme.valueOf(storage.getAccentThemeName())
        }.getOrDefault(AccentTheme.DYNAMIC)
        val today = LocalDate.now()
        _uiState.update {
            it.copy(
                todayDate = today,
                selectedDate = today,
                nowTime = LocalTime.now(),
                bellSettings = initialBell,
                geminiApiKey = apiKey,
                accentTheme = initialAccent
            )
        }
        recomputeSchedule(checkMorningPopup = true)
        startClockTicker()
        syncFromTelegram(forceReparse = false)
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val newToday = LocalDate.now()
                val prevToday = _uiState.value.todayDate
                _uiState.update {
                    it.copy(
                        todayDate = newToday,
                        selectedDate = if (it.selectedDate == prevToday) newToday else it.selectedDate,
                        nowTime = LocalTime.now()
                    )
                }
                recomputeSchedule(checkMorningPopup = false)
            }
        }
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
        recomputeSchedule(checkMorningPopup = false)
    }

    fun updateBellSettings(newSettings: BellSettings) {
        storage.saveBellSettings(newSettings)
        _uiState.update { it.copy(bellSettings = newSettings) }
        recomputeSchedule(checkMorningPopup = false)
    }

    fun updateGeminiApiKey(key: String) {
        storage.setGeminiApiKey(key)
        _uiState.update { it.copy(geminiApiKey = key.trim()) }
    }

    fun updateAccentTheme(theme: AccentTheme) {
        storage.setAccentThemeName(theme.name)
        _uiState.update { it.copy(accentTheme = theme) }
    }

    fun openTeacherSummaryForSelectedDate() {
        val st = _uiState.value
        _uiState.update {
            it.copy(
                showTeacherSummaryDialog = true,
                summaryDialogDate = st.selectedDate,
                summaryDialogLines = st.teacherSummaryForSelectedDate,
                summaryDialogLineup = buildLineup(st.pairsForSelectedDate)
            )
        }
    }

    private var lastResumeSyncMs = 0L

    fun onAppResumed() {
        recomputeSchedule(checkMorningPopup = true)
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastResumeSyncMs > 10 * 60_000L) {
            lastResumeSyncMs = nowMs
            syncFromTelegram(forceReparse = false)
        }
    }

    /** "1 — Попов (онлайн)", "2 — Стасишина отменена" и т.д. — краткая раскладка дня по фамилиям */
    private fun buildLineup(pairs: List<ResolvedPairItem>): List<String> =
        pairs.filter { !it.isEmptySlot }.map { p ->
            when {
                p.isCancelled -> "${p.pairNumber} — нет пары (${p.teacherSurname})"
                p.isOnline -> "${p.pairNumber} — ${p.teacherSurname}, онлайн"
                else -> "${p.pairNumber} — ${p.teacherSurname}, ${p.room}"
            }
        }

    fun dismissTeacherSummaryDialog() {
        _uiState.update { it.copy(showTeacherSummaryDialog = false) }
    }

    fun clearSyncMessage() {
        _uiState.update { it.copy(syncStatusMessage = null) }
    }

    fun syncFromTelegram(forceReparse: Boolean = false) {
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true, syncStatusMessage = null) }

        viewModelScope.launch {
            val resultMsg = withContext(Dispatchers.IO) {
                runCatching {
                    val posts = TelegramScraper.fetchSchedulePosts()
                    if (posts.isEmpty()) {
                        return@runCatching "В ТГК сейчас нет постов с расписанием"
                    }

                    var newlyParsedCount = 0
                    val apiKey = storage.getGeminiApiKey()

                    // Check up to 3 most recent schedule posts (e.g. today & tomorrow)
                    val parsedDates = mutableSetOf<LocalDate>()
                    for (post in posts.take(3)) {
                        val existing = storage.loadDayChanges(post.targetDate)
                        val sheetExists = storage.getCachedSheetFile(post.postId) != null
                        val isParserCurrent = (existing?.parserVersion ?: 0) >= AppStorage.PARSER_VERSION
                        if (!forceReparse && existing != null && existing.postId == post.postId && sheetExists && isParserCurrent) {
                            continue
                        }

                        val imgBytes = TelegramScraper.downloadBytes(post.imageUrl)
                        val overrides = if (apiKey.isNotBlank()) {
                            runCatching {
                                GeminiVisionParser.parseWithGemini(imgBytes, apiKey)
                            }.getOrElse {
                                parseBytesLocally(imgBytes)
                            }
                        } else {
                            parseBytesLocally(imgBytes)
                        }

                        val record = DayChangesRecord(
                            targetDate = post.targetDate,
                            postId = post.postId,
                            imageUrl = post.imageUrl,
                            caption = post.caption,
                            overrides = overrides,
                            parserVersion = AppStorage.PARSER_VERSION
                        )
                        storage.saveDayChanges(record, imgBytes)
                        parsedDates.add(post.targetDate)
                        newlyParsedCount++
                    }

                    // Если после обновления APK в кэше остались записи от старой версии парсера
                    // (напр. пост уже удалили из ТГК, но jpg лежит локально) — перераспознаём их офлайн.
                    val today = LocalDate.now()
                    for (cached in storage.loadAllDayChanges()) {
                        if (cached.targetDate in parsedDates) continue
                        if (cached.parserVersion >= AppStorage.PARSER_VERSION) continue
                        if (cached.targetDate.isBefore(today.minusDays(7))) continue
                        val cachedFile = storage.getCachedSheetFile(cached.postId) ?: continue
                        runCatching {
                            val overrides = parseBytesLocally(cachedFile.readBytes())
                            storage.saveDayChanges(
                                cached.copy(
                                    overrides = overrides,
                                    parsedAtEpochMs = System.currentTimeMillis(),
                                    parserVersion = AppStorage.PARSER_VERSION
                                )
                            )
                            newlyParsedCount++
                        }
                    }

                    if (newlyParsedCount > 0) {
                        "Изменения из ТГК обновлены"
                    } else {
                        "Расписание актуально (ТГК проверен)"
                    }
                }.fold(
                    onSuccess = { it },
                    onFailure = { err -> "Не удалось обновить ТГК: ${err.localizedMessage ?: "ошибка сети"}" }
                )
            }

            _uiState.update { it.copy(isSyncing = false, syncStatusMessage = resultMsg) }
            recomputeSchedule(checkMorningPopup = true)
        }
    }

    private fun parseBytesLocally(imgBytes: ByteArray): List<RawPairOverride> {
        val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
            ?: throw IllegalStateException("Не удалось декодировать изображение расписания")
        try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)

            val engine = ocrEngine ?: AndroidTesseractOcrEngine(getApplication()).also {
                ocrEngine = it
            }
            return TableGridParser.extractGroupOverrides(pixels, w, h, engine)
        } finally {
            bmp.recycle()
        }
    }

    private fun recomputeSchedule(checkMorningPopup: Boolean) {
        val st = _uiState.value
        val today = LocalDate.now()
        val now = LocalTime.now()

        val todayRecord = storage.loadDayChanges(today)
        val todayPairs = ScheduleResolver.resolveDaySchedule(today, st.bellSettings, todayRecord)
        val todayMoment = ScheduleResolver.evaluateCurrentMoment(todayPairs, now)
        val todaySummary = ScheduleResolver.buildTeacherChangesSummary(today, todayPairs)

        val selDate = st.selectedDate
        val selRecord = if (selDate == today) todayRecord else storage.loadDayChanges(selDate)
        val selPairs = if (selDate == today) {
            todayPairs
        } else {
            ScheduleResolver.resolveDaySchedule(selDate, st.bellSettings, selRecord)
        }
        val selSummary = if (selDate == today) {
            todaySummary
        } else {
            ScheduleResolver.buildTeacherChangesSummary(selDate, selPairs)
        }
        val sheetFile = selRecord?.let { storage.getCachedSheetFile(it.postId) }
        val changedDates = storage.loadAllDayChanges()
            .filter { it.overrides.isNotEmpty() }
            .map { it.targetDate }
            .toSet()

        var triggerMorningDialog = st.showTeacherSummaryDialog
        var dialogDate = st.summaryDialogDate
        var dialogLines = st.summaryDialogLines
        var dialogLineup = st.summaryDialogLineup

        // Первое открытие за день (после того, как пост с изменениями на сегодня уже скачан)
        if (checkMorningPopup && todayRecord != null && todayPairs.any { !it.isEmptySlot }) {
            if (!storage.hasShownMorningSummary(today, todayRecord.postId)) {
                storage.markShownMorningSummary(today, todayRecord.postId)
                triggerMorningDialog = true
                dialogDate = today
                dialogLines = todaySummary
                dialogLineup = buildLineup(todayPairs)
            }
        }

        _uiState.update {
            it.copy(
                todayDate = today,
                nowTime = now,
                pairsForSelectedDate = selPairs,
                todayMoment = todayMoment,
                changesRecordForSelectedDate = selRecord,
                teacherSummaryForSelectedDate = selSummary,
                datesWithChanges = changedDates,
                cachedSheetFile = sheetFile,
                showTeacherSummaryDialog = triggerMorningDialog,
                summaryDialogDate = dialogDate,
                summaryDialogLines = dialogLines,
                summaryDialogLineup = dialogLineup
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        ocrEngine?.close()
        ocrEngine = null
    }
}
