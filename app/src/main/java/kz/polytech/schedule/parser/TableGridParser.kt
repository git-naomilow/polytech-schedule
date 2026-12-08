package kz.polytech.schedule.parser

import kz.polytech.schedule.domain.MatchedOverrideSubject
import kz.polytech.schedule.domain.SubjectMatcher
import kz.polytech.schedule.model.PolytechData
import kz.polytech.schedule.model.RawPairOverride
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

interface CellOcrEngine {
    fun recognizeLine(argbPixels: IntArray, width: Int, height: Int, digitsOnly: Boolean = false): String

    /** Распознать одно короткое слово (PSM_SINGLE_WORD — устойчивее на "нет", "онл", "окно", "с/з"). */
    fun recognizeWord(argbPixels: IntArray, width: Int, height: Int): String =
        recognizeLine(argbPixels, width, height, digitsOnly = false)

    /** Распознать ОДИН символ — цифру номера пары (1..6). */
    fun recognizeSingleDigit(argbPixels: IntArray, width: Int, height: Int): String =
        recognizeLine(argbPixels, width, height, digitsOnly = true)
}

data class GridHalf(
    val colBounds: IntArray // length 6: [groupStart, pairStart, subStart, subjStart, roomStart, roomEnd]
)

object TableGridParser {

    fun extractGroupOverrides(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        ocr: CellOcrEngine,
        targetGroup: String = PolytechData.GROUP_NAME
    ): List<RawPairOverride> {
        val hLines = detectHorizontalLines(argbPixels, width, height)
        if (hLines.size < 4) return emptyList()

        val topY = hLines.first()
        val botY = hLines.last()
        val vLines = detectVerticalLines(argbPixels, width, height, topY, botY)

        val halves = buildTableHalves(vLines)
        if (halves.isEmpty()) return emptyList()

        for (half in halves) {
            val cols = half.colBounds
            var matchedStartRow = -1

            // Row 0 is header ("Топ/группа | сабақ/пара ..."), start scanning from row 1
            for (r in 1 until hLines.size - 1) {
                val y1 = hLines[r]
                val y2 = hLines[r + 1]
                if (y2 - y1 < 6) continue

                val groupCell = prepareCellImage(argbPixels, width, height, cols[0], y1, cols[1], y2)
                    ?: continue // Blank cell -> skip without running OCR!

                val rawGroupText = ocr.recognizeLine(groupCell.pixels, groupCell.w, groupCell.h, digitsOnly = false)
                if (isMatchingTargetGroup(rawGroupText, targetGroup)) {
                    matchedStartRow = r
                    break
                }
            }

            if (matchedStartRow != -1) {
                val overrides = mutableListOf<RawPairOverride>()
                for (r in matchedStartRow until hLines.size - 1) {
                    val y1 = hLines[r]
                    val y2 = hLines[r + 1]
                    if (y2 - y1 < 6) continue

                    if (r > matchedStartRow) {
                        val nextGroupCell = prepareCellImage(argbPixels, width, height, cols[0], y1, cols[1], y2)
                        if (nextGroupCell != null) {
                            val nextGroupText = ocr.recognizeLine(nextGroupCell.pixels, nextGroupCell.w, nextGroupCell.h)
                            if (nextGroupText.any { it.isLetterOrDigit() }) {
                                // Reached next group's block (e.g. П-24-68б)
                                break
                            }
                        }
                    }

                    val pairImg = prepareCellImage(argbPixels, width, height, cols[1], y1, cols[2], y2)
                    val subImg = prepareCellImage(argbPixels, width, height, cols[2], y1, cols[3], y2)
                    val subjImg = prepareCellImage(argbPixels, width, height, cols[3], y1, cols[4], y2)
                    val roomImg = prepareCellImage(argbPixels, width, height, cols[4], y1, cols[5], y2)

                    if (pairImg == null && subjImg == null) {
                        // Empty spacer row after the group's block
                        if (r > matchedStartRow) continue
                    }

                    val rawPair = if (pairImg != null) {
                        recognizePairCell(argbPixels, width, height, cols[1], y1, cols[2], y2, ocr)
                    } else ""

                    val rawSub = subImg?.let {
                        ocr.recognizeLine(it.pixels, it.w, it.h, digitsOnly = true)
                    }?.trim().orEmpty()

                    val subjColWidth = (cols[4] - cols[3]).coerceAtLeast(1)
                    val isNarrowSubject = subjImg != null && subjImg.origInkWidth <= (subjColWidth * 0.36f)

                    val rawSubj = subjImg?.let {
                        val lineClean = cleanOcrText(ocr.recognizeLine(it.pixels, it.w, it.h, digitsOnly = false))
                        if (isNarrowSubject && (lineClean.isBlank() || lineClean.length <= 4)) {
                            val wordClean = cleanOcrText(ocr.recognizeWord(it.pixels, it.w, it.h))
                            chooseShortSubjectOcr(lineClean, wordClean)
                        } else {
                            lineClean
                        }
                    }.orEmpty()

                    val rawRoom = roomImg?.let {
                        val lineClean = cleanRoomText(ocr.recognizeLine(it.pixels, it.w, it.h, digitsOnly = false))
                        if (isConfidentRoom(lineClean)) {
                            lineClean
                        } else {
                            val wordClean = cleanRoomText(ocr.recognizeWord(it.pixels, it.w, it.h))
                            if (isConfidentRoom(wordClean)) wordClean else lineClean.ifBlank { wordClean }
                        }
                    }.orEmpty()

                    // В листах замен Политеха для П-24-67б: если в ячейке предмета короткое слово (<=36% ширины колонки,
                    // как "нет"/"окно" = ~14-22px из ~108px), аудитория пуста и текст не совпал ни с одной известной дисциплиной,
                    // значит это точно отмена ("нет") — независимо от того, как Tesseract исказил мелкий шрифт ("ист", "пет.", "вет.", "|", "").
                    val matchedShort = if (rawSubj.isNotBlank()) SubjectMatcher.matchSubject(rawSubj) else null
                    val finalSubj = when {
                        matchedShort is MatchedOverrideSubject.Cancelled -> "нет"
                        isNarrowSubject && roomImg == null && rawRoom.isBlank() &&
                            matchedShort !is MatchedOverrideSubject.KnownDiscipline -> "нет"
                        else -> rawSubj
                    }

                    val pairs = parsePairNumbers(rawPair)
                    if (pairs.isNotEmpty() && (finalSubj.isNotBlank() || rawRoom.isNotBlank())) {
                        for (p in pairs) {
                            overrides.add(
                                RawPairOverride(
                                    pairNumber = p,
                                    rawSubject = finalSubj,
                                    rawRoom = rawRoom,
                                    subgroup = rawSub
                                )
                            )
                        }
                    }
                }
                return overrides
            }
        }

        return emptyList()
    }

    internal fun detectHorizontalLines(pixels: IntArray, w: Int, h: Int): List<Int> {
        val xStart = min(15, w / 10)
        val xEnd = max(xStart + 1, w - xStart)
        val span = (xEnd - xStart).toDouble()
        val rowScore = DoubleArray(h)

        for (y in 0 until h) {
            var dark = 0
            val rowOffset = y * w
            for (x in xStart until xEnd) {
                if (luminance(pixels[rowOffset + x]) < 215) dark++
            }
            rowScore[y] = dark / span
        }

        val lines = mutableListOf<Int>()
        var y = 20
        while (y < h - 4) {
            if (rowScore[y] > 0.65) {
                if (lines.isEmpty() || (y - lines.last()) > 5) {
                    var bestY = y
                    for (dy in 1..3) {
                        if (y + dy < h && rowScore[y + dy] > rowScore[bestY]) {
                            bestY = y + dy
                        }
                    }
                    lines.add(bestY)
                    y = bestY + 4
                    continue
                }
            }
            y++
        }
        return lines
    }

    internal fun detectVerticalLines(pixels: IntArray, w: Int, h: Int, topY: Int, botY: Int): List<Int> {
        val span = (botY - topY + 1).toDouble()
        val colScore = DoubleArray(w)

        for (x in 0 until w) {
            var dark = 0
            for (y in topY..botY) {
                if (luminance(pixels[y * w + x]) < 222) dark++
            }
            colScore[x] = dark / span
        }

        val lines = mutableListOf<Int>()
        var x = 2
        while (x < w - 2) {
            if (colScore[x] > 0.68) {
                if (lines.isEmpty() || (x - lines.last()) > 6) {
                    var bestX = x
                    for (dx in 1..4) {
                        if (x + dx < w && colScore[x + dx] > colScore[bestX]) {
                            bestX = x + dx
                        }
                    }
                    lines.add(bestX)
                    x = bestX + 5
                    continue
                }
            }
            x++
        }
        return lines
    }

    private fun buildTableHalves(vLines: List<Int>): List<GridHalf> {
        return when {
            vLines.size >= 12 -> {
                // Standard Polytech two-half sheet with narrow middle separator column:
                // v[0..5] = left 5 cols, v[5..6] = gap, v[6..11] = right 5 cols
                listOf(
                    GridHalf(intArrayOf(vLines[0], vLines[1], vLines[2], vLines[3], vLines[4], vLines[5])),
                    GridHalf(intArrayOf(vLines[6], vLines[7], vLines[8], vLines[9], vLines[10], vLines[11]))
                )
            }
            vLines.size == 11 -> {
                listOf(
                    GridHalf(intArrayOf(vLines[0], vLines[1], vLines[2], vLines[3], vLines[4], vLines[5])),
                    GridHalf(intArrayOf(vLines[5], vLines[6], vLines[7], vLines[8], vLines[9], vLines[10]))
                )
            }
            vLines.size >= 6 -> {
                listOf(
                    GridHalf(intArrayOf(vLines[0], vLines[1], vLines[2], vLines[3], vLines[4], vLines[5]))
                )
            }
            else -> emptyList()
        }
    }

    internal class CellBitmap(val pixels: IntArray, val w: Int, val h: Int, val origInkWidth: Int)

    private fun prepareCellImage(
        src: IntArray,
        srcW: Int,
        srcH: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int
    ): CellBitmap? {
        // Inset by 2px so grid lines are completely excluded
        val ix1 = (x1 + 2).coerceIn(0, srcW - 1)
        val ix2 = (x2 - 2).coerceIn(0, srcW - 1)
        val iy1 = (y1 + 2).coerceIn(0, srcH - 1)
        val iy2 = (y2 - 2).coerceIn(0, srcH - 1)

        val cw = ix2 - ix1
        val ch = iy2 - iy1
        if (cw < 4 || ch < 4) return null

        // Check ink presence, darkest pixel, and tight ink bounding box so short words
        // ("нет", "онл") don't drown in 80% empty trailing whitespace during LSTM OCR.
        var inkCount = 0
        var minLum = 255
        var bx0 = Int.MAX_VALUE
        var bx1 = -1
        var by0 = Int.MAX_VALUE
        var by1 = -1
        for (y in iy1 until iy2) {
            val rowOff = y * srcW
            for (x in ix1 until ix2) {
                val lum = luminance(src[rowOff + x])
                if (lum < minLum) minLum = lum
                if (lum < 185) inkCount++
                if (lum < 210) {
                    if (x < bx0) bx0 = x
                    if (x > bx1) bx1 = x
                    if (y < by0) by0 = y
                    if (y > by1) by1 = y
                }
            }
        }
        if (inkCount < 4 || minLum > 175 || bx1 < bx0 || by1 < by0) return null

        val origInkW = bx1 - bx0 + 1
        val cx1 = (bx0 - 2).coerceIn(ix1, ix2 - 1)
        val cx2 = (bx1 + 3).coerceIn(cx1 + 1, ix2)
        val cy1 = (by0 - 2).coerceIn(iy1, iy2 - 1)
        val cy2 = (by1 + 3).coerceIn(cy1 + 1, iy2)

        return upscaleRegion(src, srcW, cx1, cy1, cx2, cy2, scale = 4, pad = 24, minLum = minLum, origInkWidth = origInkW)
    }

    /** Билинейный апскейл области + растяжка контраста; на выходе белый фон с полями. */
    private fun upscaleRegion(
        src: IntArray, srcW: Int,
        ix1: Int, iy1: Int, ix2: Int, iy2: Int,
        scale: Int, pad: Int, minLum: Int, origInkWidth: Int
    ): CellBitmap {
        val cw = ix2 - ix1
        val ch = iy2 - iy1
        val upW = cw * scale
        val upH = ch * scale
        val outW = upW + pad * 2
        val outH = upH + pad * 2
        val out = IntArray(outW * outH) { 0xFFFFFFFF.toInt() }

        val low = min(minLum, 90)
        val high = 232
        val range = max(1, high - low).toFloat()

        for (oy in 0 until upH) {
            val fy = iy1 + (oy + 0.5f) / scale - 0.5f
            val sy0 = fy.toInt().coerceIn(iy1, iy2 - 1)
            val sy1 = (sy0 + 1).coerceIn(iy1, iy2 - 1)
            val wy = (fy - sy0).coerceIn(0f, 1f)
            for (ox in 0 until upW) {
                val fx = ix1 + (ox + 0.5f) / scale - 0.5f
                val sx0 = fx.toInt().coerceIn(ix1, ix2 - 1)
                val sx1 = (sx0 + 1).coerceIn(ix1, ix2 - 1)
                val wx = (fx - sx0).coerceIn(0f, 1f)
                val l00 = luminance(src[sy0 * srcW + sx0])
                val l10 = luminance(src[sy0 * srcW + sx1])
                val l01 = luminance(src[sy1 * srcW + sx0])
                val l11 = luminance(src[sy1 * srcW + sx1])
                val top = l00 * (1f - wx) + l10 * wx
                val bot = l01 * (1f - wx) + l11 * wx
                val interp = top * (1f - wy) + bot * wy
                val stretched = (((interp - low) / range) * 255f).roundToInt().coerceIn(0, 255)
                out[(oy + pad) * outW + (ox + pad)] = (0xFF shl 24) or (stretched shl 16) or (stretched shl 8) or stretched
            }
        }
        return CellBitmap(out, outW, outH, origInkWidth)
    }

    /**
     * Колонка «сабақ/пара»: цифры там крошечные (~6 px), поэтому режем ячейку на отдельные
     * символы по вертикальной проекции, запятые/точки отбрасываем по высоте, а каждую цифру
     * распознаём в режиме «один символ из 1..6». Возвращает строку вида "2,3".
     */
    internal fun recognizePairCell(
        src: IntArray, srcW: Int, srcH: Int,
        x1: Int, y1: Int, x2: Int, y2: Int,
        ocr: CellOcrEngine
    ): String {
        val cellImg = prepareCellImage(src, srcW, srcH, x1, y1, x2, y2) ?: return ""
        val lineOcr = ocr.recognizeLine(cellImg.pixels, cellImg.w, cellImg.h, digitsOnly = true).trim()
        val parsed = parsePairNumbers(lineOcr)

        // Если в ячейке одиночная цифра и OCR прочитал 3 или 4 (на мелком 600x800 закрытая '4' похожа на '3'),
        // проверяем геометрию глифа в центральной зоне ячейки (вдали от вертикальных линий сетки).
        if (parsed.size == 1 && (parsed[0] == 3 || parsed[0] == 4)) {
            val marginX = min(6, (x2 - x1) / 4)
            val ix1 = (x1 + marginX).coerceIn(0, srcW - 1)
            val ix2 = (x2 - marginX).coerceIn(0, srcW - 1)
            val iy1 = (y1 + 2).coerceIn(0, srcH - 1)
            val iy2 = (y2 - 2).coerceIn(0, srcH - 1)

            var gx0 = Int.MAX_VALUE
            var gx1 = -1
            var gy0 = Int.MAX_VALUE
            var gy1 = -1
            for (y in iy1 until iy2) {
                for (x in ix1 until ix2) {
                    if (luminance(src[y * srcW + x]) < 190) {
                        if (x < gx0) gx0 = x
                        if (x > gx1) gx1 = x
                        if (y < gy0) gy0 = y
                        if (y > gy1) gy1 = y
                    }
                }
            }
            if (gx1 >= gx0 && gy1 >= gy0) {
                val fixed = disambiguateThreeVsFour(src, srcW, gx0, gy0, gx1, gy1)
                if (fixed != null) return fixed.toString()
            }
        }

        return lineOcr
    }

    private fun disambiguateThreeVsFour(
        src: IntArray,
        srcW: Int,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int
    ): Int? {
        val gw = x1 - x0 + 1
        val gh = y1 - y0 + 1
        if (gw < 3 || gh < 5) return null

        val midX = x0 + gw * 0.52f
        var topBotLeftInk = 0.0
        var crossbarLeftInk = 0.0

        for (y in y0..y1) {
            val ry = (y - y0 + 0.5f) / gh
            for (x in x0..x1) {
                if (x + 0.5f > midX) continue
                val ink = (255 - luminance(src[y * srcW + x])).coerceAtLeast(0).toDouble()
                if (ry <= 0.25f || ry >= 0.83f) {
                    topBotLeftInk += ink
                } else if (ry in 0.52f..0.78f) {
                    crossbarLeftInk += ink
                }
            }
        }

        return when {
            crossbarLeftInk > topBotLeftInk * 1.15 -> 4
            topBotLeftInk > crossbarLeftInk * 1.35 -> 3
            else -> null
        }
    }

    internal fun isMatchingTargetGroup(rawOcr: String, targetGroup: String = PolytechData.GROUP_NAME): Boolean {
        if (rawOcr.isBlank()) return false
        val cleaned = rawOcr.uppercase()
            .replace(" ", "")
            .replace(".", "")
            .replace("—", "-")
            .replace("–", "-")
            .replace("_", "-")

        // For П-24-67б: OCR may read 'П' as 'П', 'II', '11', 'H', 'Н', 'P', and 'б' as 'Б' or '6'
        if (targetGroup.equals("П-24-67б", ignoreCase = true)) {
            // Reject other prefixes like Т-26-67б, С-..., Г-..., М-..., Э-..., РЭТ-...
            val badPrefix = cleaned.startsWith("Т-") || cleaned.startsWith("T-") ||
                cleaned.startsWith("С-") || cleaned.startsWith("C-") ||
                cleaned.startsWith("Г-") || cleaned.startsWith("М-") ||
                cleaned.startsWith("Э-") || cleaned.startsWith("Р") ||
                cleaned.startsWith("И") || cleaned.startsWith("Д") ||
                cleaned.startsWith("О")
            if (badPrefix) return false

            val has24 = cleaned.contains("24")
            // Must clearly have 67 (not 66, 68, 69, 64, 65)
            val after24 = cleaned.substringAfter("24", "")
            val has67 = after24.contains("67") || (!has24 && cleaned.contains("-67"))
            return has24 && has67
        }

        val normTarget = targetGroup.uppercase().replace(" ", "")
        return cleaned.contains(normTarget)
    }

    internal fun parsePairNumbers(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        val normalized = raw
            .replace('З', '3').replace('з', '3')
            .replace('Ч', '4').replace('ч', '4')
            .replace('б', '6').replace('Б', '6')
            .replace('I', '1').replace('l', '1').replace('|', '1')

        // Extract every valid pair digit 1..6 in order (handles "2,3", "2.3", "23", "1,2,3")
        val digits = normalized.filter { it in '1'..'6' }.map { it.digitToInt() }.distinct()
        return digits
    }

    private fun chooseShortSubjectOcr(lineClean: String, wordClean: String): String {
        val cancelWords = setOf("нет", "окно", "жоқ", "жок")
        if (lineClean.lowercase() in cancelWords) return lineClean
        if (wordClean.lowercase() in cancelWords) return wordClean
        if (lineClean.isBlank()) return wordClean
        if (wordClean.isBlank()) return lineClean
        val lineLetters = lineClean.count { it.isLetter() }
        val wordLetters = wordClean.count { it.isLetter() }
        return if (wordLetters > lineLetters) wordClean else lineClean
    }

    private fun isConfidentRoom(cleaned: String): Boolean =
        cleaned == "онл" || cleaned == "с/з" || cleaned == "Акт. зал" || cleaned.any { it.isDigit() }

    private fun cleanOcrText(raw: String): String =
        raw.replace('\n', ' ')
            .replace(Regex("[|\\[\\]{}~`]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun cleanRoomText(raw: String): String {
        val t = cleanOcrText(raw)
        if (t.isBlank()) return ""
        val lower = t.lowercase().trimEnd('.', ',', ';', ':')
        if (lower.contains("онл") || lower.contains("ohl") || lower.contains("онп") ||
            lower.contains("оил") || lower.contains("оип") || lower.contains("опл") ||
            lower.contains("0нл") || lower == "ол" || lower == "он" || lower == "ои"
        ) {
            return "онл"
        }
        if (lower.contains("с/з") || lower.contains("с/3") || lower.contains("спорт") || lower == "сз") {
            return "с/з"
        }
        if (lower.contains("акт")) {
            return "Акт. зал"
        }
        // Fix common OCR lookalikes in 4-digit room numbers (e.g. O->0, З->3, l/I->1)
        if (t.any { it.isDigit() }) {
            val fixedDigits = t
                .replace('О', '0').replace('о', '0').replace('O', '0').replace('o', '0')
                .replace('З', '3').replace('з', '3')
                .replace('I', '1').replace('l', '1')
            val m = Regex("\\d{3,4}[а-яА-Яa-zA-Z]?").find(fixedDigits)
            if (m != null) return m.value
        }
        return t
    }

    private fun luminance(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 77 + g * 150 + b * 29) shr 8
    }
}
