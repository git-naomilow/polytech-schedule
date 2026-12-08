package kz.polytech.schedule.domain

import kz.polytech.schedule.model.DisciplineInfo
import kz.polytech.schedule.model.PolytechData

sealed class MatchedOverrideSubject {
    data object Cancelled : MatchedOverrideSubject()
    data class KnownDiscipline(val discipline: DisciplineInfo) : MatchedOverrideSubject()
    data class UnknownDiscipline(val cleanTitle: String) : MatchedOverrideSubject()
}

object SubjectMatcher {

    // Типичные искажения коротких слов отмены ("нет", "окно") на 600×800 таблицах в Tesseract 5
    private val CANCEL_TOKENS = setOf(
        "нет", "нег", "нст", "пет", "вет", "ист", "иет", "иег", "исг", "нгт", "нсг",
        "вст", "лст", "пст", "йст", "ест", "мет", "нэт", "не", "ис",
        "окно", "окио", "окн0", "оки0", "жоқ", "жок", "-"
    )

    fun matchSubject(rawSubject: String): MatchedOverrideSubject {
        val norm = normalize(rawSubject)
        if (norm.isBlank()) return MatchedOverrideSubject.UnknownDiscipline(rawSubject.trim())

        // Check cancellation words ("нет", "окно", "-") устойчиво к латинским двойникам (c/e/t/o/p) и разрывам пробелом ("и ст")
        val cyrNorm = foldLookalikesToCyrillic(norm)
        val cyrCompact = cyrNorm.replace(" ", "")
        if (cyrNorm in CANCEL_TOKENS || cyrCompact in CANCEL_TOKENS) {
            return MatchedOverrideSubject.Cancelled
        }
        // Short words like "нет" / "окно" with stray punctuation or 1 trailing noise char
        if (cyrCompact.length <= 4 && (
                cyrCompact.startsWith("нет") ||
                cyrCompact.startsWith("ист") ||
                cyrCompact.startsWith("нст") ||
                cyrCompact.startsWith("окн")
            )
        ) {
            return MatchedOverrideSubject.Cancelled
        }

        // 1. Direct substring match against curated keywords
        for (disc in PolytechData.disciplines) {
            for (kw in disc.keywords) {
                if (norm.contains(normalize(kw))) {
                    return MatchedOverrideSubject.KnownDiscipline(disc)
                }
            }
        }

        // 2. Character 3-gram Dice similarity against all keywords & titles (resilient to 1-3 OCR char errors)
        var bestDisc: DisciplineInfo? = null
        var bestScore = 0.0

        for (disc in PolytechData.disciplines) {
            val candidates = disc.keywords + listOf(disc.shortTitle, disc.fullTitle.take(28))
            for (cand in candidates) {
                val score = trigramSimilarity(norm, normalize(cand))
                if (score > bestScore) {
                    bestScore = score
                    bestDisc = disc
                }
            }
        }

        if (bestDisc != null && bestScore >= 0.34) {
            return MatchedOverrideSubject.KnownDiscipline(bestDisc)
        }

        return MatchedOverrideSubject.UnknownDiscipline(rawSubject.trim())
    }

    fun isOnlineRoom(rawRoom: String): Boolean {
        val norm = normalize(rawRoom)
        if (norm.contains("online") || norm.contains("дист")) return true
        val cyr = foldLookalikesToCyrillic(norm).replace(" ", "")
        return cyr.contains("онл") || cyr.contains("оил") || cyr.contains("онп") ||
            cyr.contains("оип") || cyr.contains("опл") || cyr.contains("0нл") ||
            cyr == "ол" || cyr == "он" || cyr == "ои"
    }

    private fun foldLookalikesToCyrillic(s: String): String =
        s.replace('a', 'а')
            .replace('c', 'с')
            .replace('e', 'е')
            .replace('h', 'н')
            .replace('i', 'и')
            .replace('k', 'к')
            .replace('m', 'м')
            .replace('o', 'о')
            .replace('p', 'р')
            .replace('t', 'т')
            .replace('x', 'х')
            .replace('y', 'у')

    fun formatRoom(rawRoom: String, fallbackRoom: String): String {
        val trimmed = rawRoom.trim()
        if (trimmed.isBlank()) return fallbackRoom
        if (isOnlineRoom(trimmed)) return "Онлайн"
        val lower = trimmed.lowercase()
        if (lower == "с/з" || lower == "сз" || lower.contains("спорт")) return "Спортзал"
        return trimmed
    }

    private fun normalize(s: String): String =
        s.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^а-яa-zәіңғүұқөһ0-9]+"), " ")
            .trim()

    private fun trigramSimilarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val ga = ngrams(a, 3)
        val gb = ngrams(b, 3)
        if (ga.isEmpty() || gb.isEmpty()) return 0.0
        val inter = ga.intersect(gb).size
        return (2.0 * inter) / (ga.size + gb.size)
    }

    private fun ngrams(s: String, n: Int): Set<String> {
        val padded = " $s "
        if (padded.length < n) return setOf(padded)
        val out = HashSet<String>()
        for (i in 0..padded.length - n) {
            out.add(padded.substring(i, i + n))
        }
        return out
    }
}
