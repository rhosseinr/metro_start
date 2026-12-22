package com.example.domain.engine

import androidx.compose.runtime.Immutable
import com.example.domain.model.AppEntry
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

@Immutable
data class AppSection(
    val header: String,
    val apps: List<AppEntry>
)

@Immutable
data class JumpListKey(
    val key: String,
    val hasApps: Boolean,
    val sectionIndex: Int
)

@Immutable
data class GroupedAppList(
    val sections: List<AppSection>,
    val jumpKeys: List<JumpListKey>
)

/**
 * Groups installed applications alphabetically using [Collator] with first-character bucketing
 * supporting Latin (A-Z), numbers/symbols ("#"), Persian/Arabic, and Cyrillic scripts.
 */
object AppListGroupingEngine {

    private val latinHeaders = listOf("#") + ('A'..'Z').map { it.toString() }

    /**
     * Groups [apps] into sorted [AppSection]s and computes the Windows 10 Mobile Jump List index.
     */
    fun groupApps(
        apps: List<AppEntry>,
        locale: Locale = Locale.getDefault()
    ): GroupedAppList {
        val collator = Collator.getInstance(locale).apply {
            strength = Collator.PRIMARY
        }

        val sortedApps = apps.sortedWith { a, b ->
            collator.compare(a.label, b.label)
        }

        val groupedMap = linkedMapOf<String, MutableList<AppEntry>>()
        for (app in sortedApps) {
            val key = bucketKeyFor(app.label, locale)
            groupedMap.getOrPut(key) { mutableListOf() }.add(app)
        }

        // Order sections: "#" first, then A..Z, then any non-Latin script headers collated cleanly
        val orderedHeaders = buildList {
            if (groupedMap.containsKey("#")) add("#")
            for (c in 'A'..'Z') {
                val k = c.toString()
                if (groupedMap.containsKey(k)) add(k)
            }
            val nonLatin = groupedMap.keys
                .filterNot { it == "#" || (it.length == 1 && it[0] in 'A'..'Z') }
                .sortedWith { a, b -> collator.compare(a, b) }
            addAll(nonLatin)
        }

        val sections = orderedHeaders.map { header ->
            AppSection(header = header, apps = groupedMap[header].orEmpty())
        }

        val headerToIndex = sections.withIndex().associate { (idx, sec) -> sec.header to idx }

        // Build Jump List keys: always include # + A..Z, plus any non-Latin headers actually present
        val nonLatinHeaders = orderedHeaders.filterNot { it in latinHeaders }
        val allJumpKeys = (latinHeaders + nonLatinHeaders).map { key ->
            val sectionIdx = headerToIndex[key] ?: -1
            JumpListKey(
                key = key,
                hasApps = sectionIdx >= 0,
                sectionIndex = sectionIdx
            )
        }

        return GroupedAppList(sections = sections, jumpKeys = allJumpKeys)
    }

    /**
     * Determines the sticky-header bucket key for [label].
     */
    fun bucketKeyFor(label: String, locale: Locale = Locale.getDefault()): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return "#"
        val firstChar = trimmed.first()

        // Normalize Persian/Arabic Alef variants and Yeh/Kaf
        return when {
            firstChar.isDigit() || !Character.isLetter(firstChar) -> "#"
            firstChar in 'a'..'z' || firstChar in 'A'..'Z' -> firstChar.uppercaseChar().toString()
            isLatinExtended(firstChar) -> {
                val base = Normalizer.normalize(firstChar.toString(), Normalizer.Form.NFD)
                    .firstOrNull { it in 'A'..'Z' || it in 'a'..'z' }
                base?.uppercaseChar()?.toString() ?: firstChar.uppercase(locale)
            }
            firstChar in setOf('آ', 'أ', 'إ', 'ٱ') -> "ا"
            firstChar == 'ي' -> "ی"
            firstChar == 'ك' -> "ک"
            else -> firstChar.uppercase(locale)
        }
    }

    private fun isLatinExtended(c: Char): Boolean {
        val block = Character.UnicodeBlock.of(c)
        return block == Character.UnicodeBlock.LATIN_1_SUPPLEMENT ||
            block == Character.UnicodeBlock.LATIN_EXTENDED_A ||
            block == Character.UnicodeBlock.LATIN_EXTENDED_B
    }
}
