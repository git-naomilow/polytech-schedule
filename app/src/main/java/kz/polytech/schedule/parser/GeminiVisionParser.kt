package kz.polytech.schedule.parser

import kz.polytech.schedule.model.PolytechData
import kz.polytech.schedule.model.RawPairOverride
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * Опциональный AI-парсер через Gemini Interactions API (gemini-4-hydrogen),
 * если пользователь укажет ключ в настройках на случай кривых фото со стенда без таблицы.
 */
object GeminiVisionParser {

    fun parseWithGemini(
        imageBytes: ByteArray,
        apiKey: String,
        targetGroup: String = PolytechData.GROUP_NAME
    ): List<RawPairOverride> {
        val b64 = Base64.getEncoder().encodeToString(imageBytes)
        val prompt = """
            На изображении лист изменений в расписании колледжа.
            Найди блок строк ТОЛЬКО для группы "$targetGroup" (учитывай, что название группы пишется в первой строке её блока, а в следующих строках этой же группы ячейка "Топ/группа" пустая вплоть до следующей группы).
            Если строка содержит несколько пар через запятую (например "2,3"), создай отдельный элемент для каждой пары.
            Верни ТОЛЬКО чистый JSON-массив без markdown-обёрток в формате:
            [{"pair": 1, "subject": "Исп.станд.усл", "room": "онл"}]
            Если группы "$targetGroup" на листе нет, верни [].
        """.trimIndent()

        val payload = JSONObject().apply {
            put("model", "gemini-4-hydrogen")
            put("store", false)
            put("input", JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", prompt))
                put(
                    JSONObject()
                        .put("type", "image")
                        .put("data", b64)
                        .put("mime_type", "image/jpeg")
                )
            })
        }

        val conn = (URL("https://generativelanguage.googleapis.com/v1beta/interactions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 35_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey.trim())
            setRequestProperty("Api-Revision", "2026-05-20")
        }

        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { s ->
                val out = ByteArrayOutputStream()
                s.copyTo(out)
                out.toString("UTF-8")
            }.orEmpty()

            if (status !in 200..299) {
                throw IllegalStateException("Gemini API ошибка HTTP $status: ${body.take(200)}")
            }

            val root = JSONObject(body)
            val outputText = extractOutputText(root)
            val cleanedJson = outputText
                .replace("```json", "")
                .replace("```", "")
                .trim()

            val arrStart = cleanedJson.indexOf('[')
            val arrEnd = cleanedJson.lastIndexOf(']')
            if (arrStart == -1 || arrEnd <= arrStart) return emptyList()

            val arr = JSONArray(cleanedJson.substring(arrStart, arrEnd + 1))
            val result = mutableListOf<RawPairOverride>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val p = obj.optInt("pair", -1)
                if (p in 1..6) {
                    result.add(
                        RawPairOverride(
                            pairNumber = p,
                            rawSubject = obj.optString("subject", ""),
                            rawRoom = obj.optString("room", "")
                        )
                    )
                }
            }
            return result
        } finally {
            conn.disconnect()
        }
    }

    private fun extractOutputText(root: JSONObject): String {
        if (root.has("output_text") && !root.isNull("output_text")) {
            return root.getString("output_text")
        }
        val steps = root.optJSONArray("steps") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until steps.length()) {
            val step = steps.getJSONObject(i)
            if (step.optString("type") == "model_output") {
                val content = step.optJSONArray("content") ?: continue
                for (j in 0 until content.length()) {
                    val part = content.getJSONObject(j)
                    if (part.optString("type") == "text") {
                        sb.append(part.optString("text", ""))
                    }
                }
            }
        }
        return sb.toString()
    }
}
