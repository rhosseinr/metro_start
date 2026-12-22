package com.example.domain.engine

import com.example.domain.model.AppEntry
import java.text.Normalizer
import java.util.Locale

/**
 * Fast, ranked fuzzy & prefix application search engine supporting English and Persian/Arabic labels.
 */
object FuzzyAppSearchEngine {

    /**
     * Filters and ranks [apps] matching [query].
     * Ranking order:
     * 1. Exact start-of-label prefix match
     * 2. Word-boundary prefix match (e.g. "store" matches "Play Store")
     * 3. Contiguous substring match
     * 4. In-order fuzzy subsequence match (e.g. "wapp" matches "WhatsApp")
     */
    fun search(apps: List<AppEntry>, query: String): List<AppEntry> {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isEmpty()) return apps

        return apps.mapNotNull { app ->
            val score = matchScore(normalize(app.label), normalizedQuery)
            if (score > 0) app to score else null
        }
            .sortedWith(compareByDescending<Pair<AppEntry, Int>> { it.second }.thenBy { it.first.label.lowercase(Locale.ROOT) })
            .map { it.first }
    }

    /**
     * Computes a relevance score (> 0 if matching, 0 if non-matching).
     */
    fun matchScore(normalizedLabel: String, normalizedQuery: String): Int {
        if (normalizedQuery.isEmpty()) return 1
        if (normalizedLabel == normalizedQuery) return 1000
        if (normalizedLabel.startsWith(normalizedQuery)) return 800 - (normalizedLabel.length - normalizedQuery.length).coerceAtMost(200)

        // Word boundary prefix
        val words = normalizedLabel.split(' ', '-', '_', '.')
        if (words.any { it.startsWith(normalizedQuery) }) {
            return 600
        }

        // Substring
        val subIdx = normalizedLabel.indexOf(normalizedQuery)
        if (subIdx >= 0) {
            return 450 - subIdx.coerceAtMost(150)
        }

        // Fuzzy subsequence (all query chars appear in order)
        var qIdx = 0
        var consecutive = 0
        var bestConsecutive = 0
        for (ch in normalizedLabel) {
            if (qIdx < normalizedQuery.length && ch == normalizedQuery[qIdx]) {
                qIdx++
                consecutive++
                if (consecutive > bestConsecutive) bestConsecutive = consecutive
            } else {
                consecutive = 0
            }
        }
        return if (qIdx == normalizedQuery.length) {
            200 + bestConsecutive * 20 - (normalizedLabel.length - normalizedQuery.length).coerceAtMost(100)
        } else {
            0
        }
    }

    /**
     * Normalizes Latin diacritics, case, and Persian/Arabic character variants (ي/ی, ك/ک, آ/ا, ZWNJ).
     */
    fun normalize(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt()) continue
            val mapped = when (ch) {
                'ي', 'ى' -> 'ی'
                'ك' -> 'ک'
                'آ', 'أ', 'إ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                '\u200C' -> ' ' // ZWNJ to space for easy Persian searching
                else -> ch.lowercaseChar()
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}
