package kz.polytech.schedule.data

import android.content.Context
import kz.polytech.schedule.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class AppStorage(private val context: Context) {

    companion object {
        /** Увеличивать при любых улучшениях OCR/парсера, чтобы старый кэш перераспознавался сам после обновления APK. */
        const val PARSER_VERSION = 3
    }

    private val prefs = context.getSharedPreferences("poly_schedule_prefs", Context.MODE_PRIVATE)
    private val sheetsDir = File(context.filesDir, "tg_sheets").apply { mkdirs() }

    fun loadBellSettings(): BellSettings {
        val modeStr = prefs.getString("bell_mode", DurationMode.MIN_90.name) ?: DurationMode.MIN_90.name
        val mode = runCatching { DurationMode.valueOf(modeStr) }.getOrDefault(DurationMode.MIN_90)
        val customDur = prefs.getInt("custom_duration_min", 75)
        val startH = prefs.getInt("custom_start_h", 8)
        val startM = prefs.getInt("custom_start_m", 30)
        val overridesJson = prefs.getString("custom_slots_json", null)
        val map = mutableMapOf<Int, PairTimeSlot>()
        if (!overridesJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(overridesJson)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val p = o.getInt("pair")
                    val sh = o.getInt("sh")
                    val sm = o.getInt("sm")
                    val eh = o.getInt("eh")
                    val em = o.getInt("em")
                    map[p] = PairTimeSlot(p, LocalTime.of(sh, sm), LocalTime.of(eh, em))
                }
            }
        }
        return BellSettings(
            mode = mode,
            customDurationMinutes = customDur,
            customFirstStartHour = startH,
            customFirstStartMinute = startM,
            customSlotsOverride = map
        )
    }

    fun saveBellSettings(settings: BellSettings) {
        val arr = JSONArray()
        for ((_, slot) in settings.customSlotsOverride) {
            arr.put(
                JSONObject()
                    .put("pair", slot.pairNumber)
                    .put("sh", slot.start.hour)
                    .put("sm", slot.start.minute)
                    .put("eh", slot.end.hour)
                    .put("em", slot.end.minute)
            )
        }
        prefs.edit()
            .putString("bell_mode", settings.mode.name)
            .putInt("custom_duration_min", settings.customDurationMinutes)
            .putInt("custom_start_h", settings.customFirstStartHour)
            .putInt("custom_start_m", settings.customFirstStartMinute)
            .putString("custom_slots_json", arr.toString())
            .apply()
    }

    fun saveDayChanges(record: DayChangesRecord, imageBytes: ByteArray? = null) {
        val obj = JSONObject().apply {
            put("date", record.targetDate.toString())
            put("postId", record.postId)
            put("imageUrl", record.imageUrl)
            put("caption", record.caption)
            put("parsedAt", record.parsedAtEpochMs)
            put("parserVersion", record.parserVersion)
            val arr = JSONArray()
            for (ov in record.overrides) {
                arr.put(
                    JSONObject()
                        .put("pair", ov.pairNumber)
                        .put("subject", ov.rawSubject)
                        .put("room", ov.rawRoom)
                        .put("subgroup", ov.subgroup)
                )
            }
            put("overrides", arr)
        }
        prefs.edit()
            .putString("changes_${record.targetDate}", obj.toString())
            .putInt("parsed_post_${record.targetDate}", record.postId)
            .apply()

        if (imageBytes != null) {
            runCatching {
                File(sheetsDir, "post_${record.postId}.jpg").writeBytes(imageBytes)
            }
        }
    }

    fun loadDayChanges(date: LocalDate): DayChangesRecord? {
        val raw = prefs.getString("changes_$date", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.getJSONArray("overrides")
            val list = mutableListOf<RawPairOverride>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    RawPairOverride(
                        pairNumber = o.getInt("pair"),
                        rawSubject = o.optString("subject", ""),
                        rawRoom = o.optString("room", ""),
                        subgroup = o.optString("subgroup", "")
                    )
                )
            }
            DayChangesRecord(
                targetDate = LocalDate.parse(obj.getString("date")),
                postId = obj.getInt("postId"),
                imageUrl = obj.optString("imageUrl", ""),
                caption = obj.optString("caption", ""),
                overrides = list,
                parsedAtEpochMs = obj.optLong("parsedAt", 0L),
                parserVersion = obj.optInt("parserVersion", 1)
            )
        }.getOrNull()
    }

    fun loadAllDayChanges(): List<DayChangesRecord> {
        val result = mutableListOf<DayChangesRecord>()
        for (key in prefs.all.keys) {
            if (!key.startsWith("changes_")) continue
            val dateStr = key.removePrefix("changes_")
            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
            loadDayChanges(date)?.let(result::add)
        }
        return result
    }

    fun getCachedSheetFile(postId: Int): File? {
        val f = File(sheetsDir, "post_$postId.jpg")
        return if (f.exists() && f.length() > 0) f else null
    }

    fun hasShownMorningSummary(date: LocalDate, postId: Int): Boolean {
        val key = "${date}_$postId"
        return prefs.getString("shown_morning_summary", null) == key
    }

    fun markShownMorningSummary(date: LocalDate, postId: Int) {
        prefs.edit().putString("shown_morning_summary", "${date}_$postId").apply()
    }

    fun getGeminiApiKey(): String = prefs.getString("gemini_api_key", "") ?: ""

    fun setGeminiApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
    }

    fun getAccentThemeName(): String = prefs.getString("accent_theme", "DYNAMIC") ?: "DYNAMIC"

    fun setAccentThemeName(name: String) {
        prefs.edit().putString("accent_theme", name).apply()
    }

    fun getCountdownFormatName(): String =
        prefs.getString("countdown_format", CountdownFormat.MINUTES.name) ?: CountdownFormat.MINUTES.name

    fun setCountdownFormatName(name: String) {
        prefs.edit().putString("countdown_format", name).apply()
    }

    fun getAppFontName(): String = prefs.getString("app_font", "SYSTEM") ?: "SYSTEM"

    fun setAppFontName(name: String) {
        prefs.edit().putString("app_font", name).apply()
    }
}
