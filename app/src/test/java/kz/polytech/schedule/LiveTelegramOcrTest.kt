package kz.polytech.schedule

import com.sun.jna.Pointer
import kz.polytech.schedule.domain.MatchedOverrideSubject
import kz.polytech.schedule.domain.ScheduleResolver
import kz.polytech.schedule.domain.SubjectMatcher
import kz.polytech.schedule.model.BellSettings
import kz.polytech.schedule.model.ChangeType
import kz.polytech.schedule.model.DayChangesRecord
import kz.polytech.schedule.model.RawPairOverride
import kz.polytech.schedule.parser.CellOcrEngine
import kz.polytech.schedule.parser.TableGridParser
import kz.polytech.schedule.parser.TelegramScraper
import net.sourceforge.tess4j.ITessAPI
import net.sourceforge.tess4j.TessAPI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.time.LocalDate

class LiveTelegramOcrTest {

    private class RawTessEngine(tessDataDir: File) : CellOcrEngine, AutoCloseable {
        private val api = TessAPI.INSTANCE
        private val handle: ITessAPI.TessBaseAPI = api.TessBaseAPICreate()

        init {
            val rc = api.TessBaseAPIInit3(handle, tessDataDir.absolutePath, "rus")
            require(rc == 0) { "TessBaseAPIInit3 failed with code $rc" }
            api.TessBaseAPISetPageSegMode(handle, ITessAPI.TessPageSegMode.PSM_SINGLE_LINE)
        }

        var dumpDir: File? = null
        private var dumpIdx = 0

        override fun recognizeLine(argbPixels: IntArray, width: Int, height: Int, digitsOnly: Boolean): String {
            api.TessBaseAPISetPageSegMode(handle, ITessAPI.TessPageSegMode.PSM_SINGLE_LINE)
            val result = recognizeInternal(argbPixels, width, height, if (digitsOnly) "0123456789,." else "")
            dumpDir?.let { dir ->
                dir.mkdirs()
                val safe = result.replace(Regex("[^\\p{L}\\p{N}]+"), "_").take(20)
                savePng(argbPixels, width, height, File(dir, "%03d_%s_%s.png".format(dumpIdx++, if (digitsOnly) "D" else "T", safe)))
            }
            return result
        }

        override fun recognizeWord(argbPixels: IntArray, width: Int, height: Int): String {
            api.TessBaseAPISetPageSegMode(handle, ITessAPI.TessPageSegMode.PSM_SINGLE_WORD)
            val result = recognizeInternal(argbPixels, width, height, "")
            api.TessBaseAPISetPageSegMode(handle, ITessAPI.TessPageSegMode.PSM_SINGLE_LINE)
            dumpDir?.let { dir ->
                dir.mkdirs()
                val safe = result.replace(Regex("[^\\p{L}\\p{N}]+"), "_").take(20)
                savePng(argbPixels, width, height, File(dir, "%03d_W_%s.png".format(dumpIdx++, safe)))
            }
            return result
        }

        override fun recognizeSingleDigit(argbPixels: IntArray, width: Int, height: Int): String {
            api.TessBaseAPISetPageSegMode(handle, ITessAPI.TessPageSegMode.PSM_SINGLE_CHAR)
            val result = recognizeInternal(argbPixels, width, height, "123456")
            api.TessBaseAPISetPageSegMode(handle, ITessAPI.TessPageSegMode.PSM_SINGLE_LINE)
            dumpDir?.let { dir ->
                dir.mkdirs()
                val safe = result.replace(Regex("[^\\p{L}\\p{N}]+"), "_").take(20)
                savePng(argbPixels, width, height, File(dir, "%03d_C_%s.png".format(dumpIdx++, safe)))
            }
            return result
        }

        private fun recognizeInternal(argbPixels: IntArray, width: Int, height: Int, whitelist: String): String {
            api.TessBaseAPISetVariable(handle, "tessedit_char_whitelist", whitelist)

            val rgbBytes = ByteBuffer.allocateDirect(width * height * 3)
            for (px in argbPixels) {
                rgbBytes.put(((px shr 16) and 0xFF).toByte())
                rgbBytes.put(((px shr 8) and 0xFF).toByte())
                rgbBytes.put((px and 0xFF).toByte())
            }
            rgbBytes.rewind()

            val ptr: Pointer? = api.TessBaseAPIRect(handle, rgbBytes, 3, width * 3, 0, 0, width, height)
            if (ptr == null) return ""
            val text = ptr.getString(0, "UTF-8").trim()
            api.TessDeleteText(ptr)
            return text
        }

        override fun close() {
            api.TessBaseAPIEnd(handle)
            api.TessBaseAPIDelete(handle)
        }
    }

    companion object {
        fun savePng(pixels: IntArray, w: Int, h: Int, file: File) {
            val cl = ClassLoader.getSystemClassLoader()
            val biClass = Class.forName("java.awt.image.BufferedImage", true, cl)
            val img = biClass.getConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .newInstance(w, h, 1 /* TYPE_INT_RGB */)
            biClass.getMethod(
                "setRGB",
                Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType, IntArray::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
            ).invoke(img, 0, 0, w, h, pixels, 0, w)
            val renderedImage = Class.forName("java.awt.image.RenderedImage", true, cl)
            Class.forName("javax.imageio.ImageIO", true, cl)
                .getMethod("write", renderedImage, String::class.java, File::class.java)
                .invoke(null, img, "png", file)
        }
    }

    private fun decodeJpegViaPlatformJdk(bytes: ByteArray): Triple<IntArray, Int, Int> {
        val platformCl = ClassLoader.getSystemClassLoader()
        val imageIoClass = Class.forName("javax.imageio.ImageIO", true, platformCl)
        val readMethod = imageIoClass.getMethod("read", InputStream::class.java)
        val bufferedImg = readMethod.invoke(null, ByteArrayInputStream(bytes))
            ?: error("ImageIO.read returned null")
        val bufClass = bufferedImg.javaClass
        val w = bufClass.getMethod("getWidth").invoke(bufferedImg) as Int
        val h = bufClass.getMethod("getHeight").invoke(bufferedImg) as Int
        val pixels = IntArray(w * h)
        val getRgb = bufClass.getMethod(
            "getRGB",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            IntArray::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )
        getRgb.invoke(bufferedImg, 0, 0, w, h, pixels, 0, w)
        return Triple(pixels, w, h)
    }

    @Test
    fun testLiveTelegramChannelAndOcrParsing() {
        val tessDir = File("src/main/assets/tessdata").takeIf { it.exists() }
            ?: File("app/src/main/assets/tessdata")
        assertTrue("rus.traineddata must exist at ${tessDir.absolutePath}", File(tessDir, "rus.traineddata").exists())

        val report = StringBuilder()
        fun log(s: String) { println(s); report.appendLine(s) }
        val failures = mutableListOf<String>()
        RawTessEngine(tessDir).use { ocr ->
            val posts = TelegramScraper.fetchSchedulePosts()
            log("Fetched ${posts.size} schedule posts from t.me/s/polytech_astana:")
            for (p in posts) {
                log(" - Post #${p.postId} | date=${p.targetDate} | caption='${p.caption.replace("\n", " / ")}'")
            }
            assertTrue("Expected at least 1 schedule post on t.me/s/polytech_astana", posts.isNotEmpty())

            for (post in posts.take(2)) {
                val bytes = TelegramScraper.downloadBytes(post.imageUrl)
                val (pixels, w, h) = decodeJpegViaPlatformJdk(bytes)

                ocr.dumpDir = File("build/ocr_cells/${post.postId}").also { it.deleteRecursively() }
                val t0 = System.currentTimeMillis()
                val overrides = TableGridParser.extractGroupOverrides(pixels, w, h, ocr)
                val dt = System.currentTimeMillis() - t0

                log("\n=== Parsed Post #${post.postId} (${post.targetDate}) in ${dt}ms ===")
                overrides.forEach { ov ->
                    log("  Pair ${ov.pairNumber}: rawSubject='${ov.rawSubject}', rawRoom='${ov.rawRoom}'")
                }

                val record = DayChangesRecord(
                    targetDate = post.targetDate,
                    postId = post.postId,
                    imageUrl = post.imageUrl,
                    caption = post.caption,
                    overrides = overrides
                )
                val resolved = ScheduleResolver.resolveDaySchedule(post.targetDate, BellSettings(), record)
                log("Resolved schedule for ${post.targetDate}:")
                resolved.forEach { r ->
                    log("  [${r.pairNumber}] ${r.timeSlot.formatRange()} | ${if (r.isEmptySlot) "---" else "${r.shortTitle} | ${r.teacherFull} | ${r.room} | badge=${r.changeBadgeText}"}")
                }
                val summary = ScheduleResolver.buildTeacherChangesSummary(post.targetDate, resolved)
                log("Morning teacher summary:")
                summary.forEach { log("  * $it") }

                if (post.targetDate == LocalDate.of(2026, 11, 27)) {
                    if (overrides.map { it.pairNumber } != listOf(1, 2, 4, 5)) failures += "27.11: got ${overrides.map { it.pairNumber }}"
                }
                if (post.targetDate == LocalDate.of(2026, 11, 26)) {
                    if (overrides.map { it.pairNumber } != listOf(2, 3, 5)) failures += "26.11: got ${overrides.map { it.pairNumber }}"
                }
            }

            // Дополнительно проверим сохранённый скрин за 26.11 (пост 4217, который ТГК уже удалил утром 27.11)
            val saved4217 = File("C:/Users/darin/.gemini/antigravity/brain/f2b532bb-2cf8-4a30-be6c-a3ec34790370/scratch/post_4217.jpg")
            if (saved4217.exists() && posts.none { it.postId == 4217 }) {
                val (pixels, w, h) = decodeJpegViaPlatformJdk(saved4217.readBytes())
                ocr.dumpDir = null
                val ov4217 = TableGridParser.extractGroupOverrides(pixels, w, h, ocr)
                log("\n=== Parsed Saved Post #4217 (2026-11-26) ===")
                ov4217.forEach { log("  Pair ${it.pairNumber}: rawSubject='${it.rawSubject}', rawRoom='${it.rawRoom}'") }
                val rec4217 = DayChangesRecord(LocalDate.of(2026, 11, 26), 4217, "", "26.11", ov4217)
                val res4217 = ScheduleResolver.resolveDaySchedule(LocalDate.of(2026, 11, 26), BellSettings(), rec4217)
                val sum4217 = ScheduleResolver.buildTeacherChangesSummary(LocalDate.of(2026, 11, 26), res4217)
                log("Morning teacher summary (26.11):")
                sum4217.forEach { log("  * $it") }
                if (ov4217.map { it.pairNumber } != listOf(2, 3, 5)) {
                    failures += "saved 26.11: got ${ov4217.map { it.pairNumber }}"
                }
            }
        }
        File("build/ocr_report.txt").writeText(report.toString(), Charsets.UTF_8)
        assertTrue("OCR mismatches: $failures", failures.isEmpty())
    }

    @Test
    fun testFixtureSheets4227And4228() {
        val tessDir = File("src/main/assets/tessdata").takeIf { it.exists() }
            ?: File("app/src/main/assets/tessdata")
        assertTrue("rus.traineddata must exist", File(tessDir, "rus.traineddata").exists())

        val bytes4227 = requireNotNull(javaClass.classLoader?.getResourceAsStream("sheets/post_4227.jpg")) {
            "Missing test fixture sheets/post_4227.jpg"
        }.use { it.readBytes() }
        val bytes4228 = requireNotNull(javaClass.classLoader?.getResourceAsStream("sheets/post_4228.jpg")) {
            "Missing test fixture sheets/post_4228.jpg"
        }.use { it.readBytes() }

        RawTessEngine(tessDir).use { ocr ->
            // --- Пост 4227 (Пн, 07.12.2026): 2=Дүйсен 3219, 3=Абдрахманова Онлайн, 4=Отменена ---
            val (px27, w27, h27) = decodeJpegViaPlatformJdk(bytes4227)
            val ov27 = TableGridParser.extractGroupOverrides(px27, w27, h27, ocr)
            assertEquals("4227 pair numbers", listOf(2, 3, 4), ov27.map { it.pairNumber })

            val date27 = LocalDate.of(2026, 12, 7)
            val res27 = ScheduleResolver.resolveDaySchedule(
                date27,
                BellSettings(),
                DayChangesRecord(date27, 4227, "", "07.12", ov27)
            ).associateBy { it.pairNumber }

            assertEquals(ChangeType.NONE, res27[1]!!.changeType)
            assertEquals("Дүйсен", res27[2]!!.teacherSurname)
            assertEquals("3219", res27[2]!!.room)
            assertEquals(ChangeType.REPLACED, res27[2]!!.changeType)

            assertEquals("Абдрахманова", res27[3]!!.teacherSurname)
            assertTrue("Pair 3 must be online, got room=${res27[3]!!.room}", res27[3]!!.isOnline)
            assertEquals("Онлайн", res27[3]!!.room)
            assertEquals(ChangeType.ONLINE, res27[3]!!.changeType)

            assertTrue("Pair 4 must be cancelled", res27[4]!!.isCancelled)
            assertEquals(ChangeType.CANCELLED, res27[4]!!.changeType)
            assertEquals("Абдрахманова", res27[4]!!.teacherSurname)

            // --- Пост 4228 (Вт, 08.12.2026): 2=Отменена, 3=Отменена, 4=Стасишина 1406, 5=Отменена ---
            val (px28, w28, h28) = decodeJpegViaPlatformJdk(bytes4228)
            val ov28 = TableGridParser.extractGroupOverrides(px28, w28, h28, ocr)
            assertEquals("4228 pair numbers", listOf(2, 3, 5), ov28.map { it.pairNumber })
            assertTrue("4228 rawSubject should already normalize to 'нет', got $ov28", ov28.all { it.rawSubject == "нет" })

            val date28 = LocalDate.of(2026, 12, 8)
            val res28 = ScheduleResolver.resolveDaySchedule(
                date28,
                BellSettings(),
                DayChangesRecord(date28, 4228, "", "08.12", ov28)
            ).associateBy { it.pairNumber }

            assertTrue(res28[1]!!.isEmptySlot)
            assertTrue("Pair 2 must be cancelled, got ${res28[2]}", res28[2]!!.isCancelled)
            assertEquals(ChangeType.CANCELLED, res28[2]!!.changeType)
            assertTrue("Pair 3 must be cancelled, got ${res28[3]}", res28[3]!!.isCancelled)
            assertEquals(ChangeType.CANCELLED, res28[3]!!.changeType)
            assertEquals("Стасишина", res28[4]!!.teacherSurname)
            assertEquals("1406", res28[4]!!.room)
            assertEquals(ChangeType.NONE, res28[4]!!.changeType)
            assertTrue("Pair 5 must be cancelled, got ${res28[5]}", res28[5]!!.isCancelled)
            assertEquals(ChangeType.CANCELLED, res28[5]!!.changeType)
        }
    }

    @Test
    fun testOcrEdgeCasesMatchingAndResolution() {
        // Частые искажения "нет" и "онл" (включая латинские двойники c/o/t и разрывы пробелом)
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("ист"))
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("иcт")) // Latin c
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("и ст"))
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("и.ст"))
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("вет."))
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("нст"))
        assertEquals(MatchedOverrideSubject.Cancelled, SubjectMatcher.matchSubject("нег"))
        assertTrue(SubjectMatcher.isOnlineRoom("ол"))
        assertTrue(SubjectMatcher.isOnlineRoom("oл")) // Latin o
        assertTrue(SubjectMatcher.isOnlineRoom("оил"))
        assertTrue(SubjectMatcher.isOnlineRoom("онп"))
        assertEquals("Онлайн", SubjectMatcher.formatRoom("ол", "1415"))

        // Защита от пустых строк из старого кэша (как было на 4 паре 07.12)
        val monday = LocalDate.of(2026, 12, 7)
        val staleRecord = DayChangesRecord(
            targetDate = monday,
            postId = 4227,
            imageUrl = "",
            caption = "",
            overrides = listOf(
                RawPairOverride(3, "", "ол"),
                RawPairOverride(4, "", "")
            )
        )
        val resolved = ScheduleResolver.resolveDaySchedule(monday, BellSettings(), staleRecord).associateBy { it.pairNumber }
        assertTrue(resolved[3]!!.isOnline)
        assertEquals("Онлайн", resolved[3]!!.room)
        assertEquals("Абдрахманова", resolved[3]!!.teacherSurname)
        assertTrue(resolved[4]!!.isCancelled)
        assertEquals(ChangeType.CANCELLED, resolved[4]!!.changeType)
    }
}
