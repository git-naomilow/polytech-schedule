package kz.polytech.schedule.parser

import kz.polytech.schedule.model.PolytechData
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.regex.Pattern

data class TelegramSchedulePost(
    val postId: Int,
    val targetDate: LocalDate,
    val imageUrl: String,
    val caption: String,
    val publishedDate: LocalDate?
)

object TelegramScraper {

    private val postSplitRegex = Regex("""(?=<div class="tgme_widget_message_wrap)""")
    private val postIdPattern = Pattern.compile("""data-post="${PolytechData.TELEGRAM_CHANNEL}/(\d+)"""")
    private val photoBgPattern = Pattern.compile("""tgme_widget_message_photo_wrap[^>]*background-image:url\('(https://cdn[^']+)'\)""")
    private val anyCdnPattern = Pattern.compile("""background-image:url\('(https://cdn[^']+)'\)""")
    private val textPattern = Pattern.compile("""<div class="tgme_widget_message_text[^"]*"[^>]*>([\s\S]*?)</div>""")
    private val dateTimePattern = Pattern.compile("""datetime="([^"]+)"""")
    private val explicitDatePattern = Pattern.compile("""(\d{1,2})\.(\d{1,2})\.(\d{4})""")

    fun fetchSchedulePosts(channel: String = PolytechData.TELEGRAM_CHANNEL): List<TelegramSchedulePost> {
        val html = downloadString("https://t.me/s/$channel")
        return parseChannelHtml(html, channel)
    }

    fun parseChannelHtml(
        html: String,
        channel: String = PolytechData.TELEGRAM_CHANNEL
    ): List<TelegramSchedulePost> {
        val idPat = Pattern.compile("""data-post="$channel/(\d+)"""")
        val blocks = html.split(postSplitRegex)
        val found = mutableListOf<TelegramSchedulePost>()

        for (block in blocks) {
            val idMatcher = idPat.matcher(block)
            if (!idMatcher.find()) continue
            val postId = idMatcher.group(1)?.toIntOrNull() ?: continue

            // Find photo wrap URL (excludes user avatar <img> and emoji sprites)
            var imageUrl: String? = null
            val photoMatcher = photoBgPattern.matcher(block)
            if (photoMatcher.find()) {
                imageUrl = photoMatcher.group(1)
            } else {
                val cdnMatcher = anyCdnPattern.matcher(block)
                if (cdnMatcher.find()) {
                    imageUrl = cdnMatcher.group(1)
                }
            }
            if (imageUrl == null) continue

            val rawText = textPattern.matcher(block).let {
                if (it.find()) it.group(1) ?: "" else ""
            }
            val cleanCaption = rawText
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&quot;", "\"")
                .replace("&#33;", "!")
                .replace("&amp;", "&")
                .replace(Regex("[ \\t]+"), " ")
                .trim()

            val publishedDate = dateTimePattern.matcher(block).let {
                if (it.find()) {
                    runCatching {
                        OffsetDateTime.parse(it.group(1))
                            .atZoneSameInstant(ZoneId.of("Asia/Almaty"))
                            .toLocalDate()
                    }.getOrNull()
                } else null
            }

            // Extract target date from caption like "27.11.2026ж. Сабақ кестесі Расписание на 27.11.2026г"
            val dateMatcher = explicitDatePattern.matcher(cleanCaption)
            val explicitDate = if (dateMatcher.find()) {
                val d = dateMatcher.group(1)!!.toInt()
                val m = dateMatcher.group(2)!!.toInt()
                val y = dateMatcher.group(3)!!.toInt()
                runCatching { LocalDate.of(y, m, d) }.getOrNull()
            } else null

            val lowerCaption = cleanCaption.lowercase()
            val looksLikeSchedule = explicitDate != null ||
                lowerCaption.contains("расписан") ||
                lowerCaption.contains("кесте") ||
                lowerCaption.contains("изменен") ||
                lowerCaption.contains("өзгеріс")

            if (!looksLikeSchedule) continue

            val targetDate = explicitDate ?: publishedDate ?: continue
            found.add(
                TelegramSchedulePost(
                    postId = postId,
                    targetDate = targetDate,
                    imageUrl = imageUrl,
                    caption = cleanCaption,
                    publishedDate = publishedDate
                )
            )
        }
        return found.sortedByDescending { it.postId }
    }

    fun downloadBytes(urlString: String): ByteArray {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
            )
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code при загрузке $urlString")
            }
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var n: Int
                while (input.read(buf).also { n = it } != -1) {
                    out.write(buf, 0, n)
                }
                return out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    fun downloadString(urlString: String): String =
        downloadBytes(urlString).toString(Charsets.UTF_8)
}
