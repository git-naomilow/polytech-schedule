package kz.polytech.schedule.data

import android.content.Context
import android.graphics.BitmapFactory
import kz.polytech.schedule.model.DayChangesRecord
import kz.polytech.schedule.model.RawPairOverride
import kz.polytech.schedule.parser.AndroidTesseractOcrEngine
import kz.polytech.schedule.parser.GeminiVisionParser
import kz.polytech.schedule.parser.TableGridParser
import kz.polytech.schedule.parser.TelegramScraper
import java.time.LocalDate

object ScheduleSyncHelper {

    data class SyncOutcome(
        val message: String,
        val hasChanges: Boolean
    )

    fun syncFromTelegram(
        context: Context,
        storage: AppStorage,
        forceReparse: Boolean,
        sharedOcrEngine: (() -> AndroidTesseractOcrEngine)? = null
    ): SyncOutcome {
        var localEngine: AndroidTesseractOcrEngine? = null
        fun getEngine(): AndroidTesseractOcrEngine =
            sharedOcrEngine?.invoke()
                ?: localEngine
                ?: AndroidTesseractOcrEngine(context.applicationContext).also { localEngine = it }

        try {
            return runCatching {
                val posts = TelegramScraper.fetchSchedulePosts()
                if (posts.isEmpty()) {
                    return@runCatching SyncOutcome("В ТГК сейчас нет постов с расписанием", false)
                }

                var newlyParsedCount = 0
                val apiKey = storage.getGeminiApiKey()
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
                            parseBytesLocally(imgBytes, ::getEngine)
                        }
                    } else {
                        parseBytesLocally(imgBytes, ::getEngine)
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

                // Офлайн-перепарсинг кэша старой версии парсера (если пост уже удалили из ТГК, но jpg сохранён)
                val today = LocalDate.now()
                for (cached in storage.loadAllDayChanges()) {
                    if (cached.targetDate in parsedDates) continue
                    if (cached.parserVersion >= AppStorage.PARSER_VERSION) continue
                    if (cached.targetDate.isBefore(today.minusDays(7))) continue
                    val cachedFile = storage.getCachedSheetFile(cached.postId) ?: continue
                    runCatching {
                        val overrides = parseBytesLocally(cachedFile.readBytes(), ::getEngine)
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
                    SyncOutcome("Изменения из ТГК обновлены", true)
                } else {
                    SyncOutcome("Расписание актуально (ТГК проверен)", false)
                }
            }.getOrElse { err ->
                SyncOutcome("Не удалось обновить ТГК: ${err.localizedMessage ?: "ошибка сети"}", false)
            }
        } finally {
            localEngine?.close()
            localEngine = null
        }
    }

    private fun parseBytesLocally(
        imgBytes: ByteArray,
        engineProvider: () -> AndroidTesseractOcrEngine
    ): List<RawPairOverride> {
        val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
            ?: throw IllegalStateException("Не удалось декодировать изображение расписания")
        try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            return TableGridParser.extractGroupOverrides(pixels, w, h, engineProvider())
        } finally {
            bmp.recycle()
        }
    }
}
