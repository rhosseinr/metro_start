package com.example.domain.model

import androidx.compose.runtime.Immutable
import java.util.Locale

/**
 * Semantic color families used to organize and filter the Windows 10 Mobile accent palette.
 */
enum class AccentColorGroup(val displayName: String) {
    WARM("Warm"),
    RED_MAGENTA("Reds"),
    PURPLE_INDIGO("Purples"),
    BLUE_TEAL("Blues"),
    GREEN("Greens"),
    NEUTRAL("Neutrals")
}

/**
 * Immutable representation of an official Windows 10 Mobile (Creators Update, build 15254)
 * system accent color swatch.
 *
 * @property id Stable snake_case identifier used for test tags and persistence lookups.
 * @property name Official Windows 10 color name shown in Personalization -> Colors.
 * @property argbHex Full 32-bit ARGB hex value (e.g., `0xFF0078D7L`).
 * @property group Visual color family for optional palette filtering.
 */
@Immutable
data class WindowsAccentColor(
    val id: String,
    val name: String,
    val argbHex: Long,
    val group: AccentColorGroup
) {
    /** Formatted `#RRGGBB` string (e.g., `#0078D7`). */
    val hexString: String
        get() = String.format(Locale.US, "#%06X", argbHex and 0x00FFFFFFL)

    /**
     * Returns true when dark foreground icons/checkmarks yield stronger legibility
     * over this swatch (e.g., Yellow Gold `#FFB900`).
     */
    val prefersDarkContent: Boolean
        get() {
            val r = ((argbHex shr 16) and 0xFF).toInt()
            val g = ((argbHex shr 8) and 0xFF).toInt()
            val b = (argbHex and 0xFF).toInt()
            val luminance = 0.299 * r + 0.587 * g + 0.114 * b
            return luminance > 170.0
        }
}

/**
 * Complete official 48-color Windows 10 Mobile Creators Update accent color palette
 * ordered in Microsoft's canonical 8×6 swatch progression.
 */
object WindowsAccentPalette {

    const val DEFAULT_ACCENT_HEX: Long = 0xFF0078D7L

    val colors: List<WindowsAccentColor> = listOf(
        // Row 1 — Yellows & Oranges
        WindowsAccentColor("yellow_gold", "Yellow Gold", 0xFFFFB900L, AccentColorGroup.WARM),
        WindowsAccentColor("gold", "Gold", 0xFFFF8C00L, AccentColorGroup.WARM),
        WindowsAccentColor("orange_bright", "Orange Bright", 0xFFF7630CL, AccentColorGroup.WARM),
        WindowsAccentColor("orange_dark", "Orange Dark", 0xFFCA5010L, AccentColorGroup.WARM),
        WindowsAccentColor("rust", "Rust", 0xFFDA3B01L, AccentColorGroup.WARM),
        WindowsAccentColor("pale_rust", "Pale Rust", 0xFFEF6950L, AccentColorGroup.WARM),

        // Row 2 — Reds & Roses
        WindowsAccentColor("brick_red", "Brick Red", 0xFFD13438L, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("mod_red", "Mod Red", 0xFFFF4343L, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("pale_red", "Pale Red", 0xFFE74856L, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("red", "Red", 0xFFE81123L, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("rose_bright", "Rose Bright", 0xFFEA005EL, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("rose", "Rose", 0xFFC30052L, AccentColorGroup.RED_MAGENTA),

        // Row 3 — Plums, Orchids & Signature Windows Blues
        WindowsAccentColor("plum_light", "Plum Light", 0xFFE3008CL, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("plum", "Plum", 0xFFBF0077L, AccentColorGroup.RED_MAGENTA),
        WindowsAccentColor("orchid_light", "Orchid Light", 0xFFC239B3L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("orchid", "Orchid", 0xFF9A0089L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("default_blue", "Default Blue", 0xFF0078D7L, AccentColorGroup.BLUE_TEAL),
        WindowsAccentColor("navy_blue", "Navy Blue", 0xFF0063B1L, AccentColorGroup.BLUE_TEAL),

        // Row 4 — Purples, Irises & Violets
        WindowsAccentColor("purple_shadow", "Purple Shadow", 0xFF8E8CD8L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("purple_shadow_dark", "Purple Shadow Dark", 0xFF6B69D6L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("iris_pastel", "Iris Pastel", 0xFF8764B8L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("iris_spring", "Iris Spring", 0xFF744DA9L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("violet_red_light", "Violet Red Light", 0xFFB146C2L, AccentColorGroup.PURPLE_INDIGO),
        WindowsAccentColor("violet_red", "Violet Red", 0xFF881798L, AccentColorGroup.PURPLE_INDIGO),

        // Row 5 — Cool Blues, Seafoams & Mints
        WindowsAccentColor("cool_blue_bright", "Cool Blue Bright", 0xFF0099BCL, AccentColorGroup.BLUE_TEAL),
        WindowsAccentColor("cool_blue", "Cool Blue", 0xFF2D7D9AL, AccentColorGroup.BLUE_TEAL),
        WindowsAccentColor("seafoam", "Seafoam", 0xFF00B7C3L, AccentColorGroup.BLUE_TEAL),
        WindowsAccentColor("seafoam_team", "Seafoam Team", 0xFF038387L, AccentColorGroup.BLUE_TEAL),
        WindowsAccentColor("mint_light", "Mint Light", 0xFF00B294L, AccentColorGroup.BLUE_TEAL),
        WindowsAccentColor("mint_dark", "Mint Dark", 0xFF018574L, AccentColorGroup.BLUE_TEAL),

        // Row 6 — Bright Greens & Cool Neutrals
        WindowsAccentColor("turf_green", "Turf Green", 0xFF00CC6AL, AccentColorGroup.GREEN),
        WindowsAccentColor("sport_green", "Sport Green", 0xFF10893EL, AccentColorGroup.GREEN),
        WindowsAccentColor("gray", "Gray", 0xFF7A7574L, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("gray_brown", "Gray Brown", 0xFF5D5A58L, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("steel_blue", "Steel Blue", 0xFF68768AL, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("metal_blue", "Metal Blue", 0xFF515C6BL, AccentColorGroup.NEUTRAL),

        // Row 7 — Moss, Meadow & Storm Grays
        WindowsAccentColor("pale_moss", "Pale Moss", 0xFF567C73L, AccentColorGroup.GREEN),
        WindowsAccentColor("moss", "Moss", 0xFF486860L, AccentColorGroup.GREEN),
        WindowsAccentColor("meadow_green", "Meadow Green", 0xFF498205L, AccentColorGroup.GREEN),
        WindowsAccentColor("green", "Green", 0xFF107C10L, AccentColorGroup.GREEN),
        WindowsAccentColor("overcast", "Overcast", 0xFF767676L, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("storm", "Storm", 0xFF4C4A48L, AccentColorGroup.NEUTRAL),

        // Row 8 — Slates, Sages & Camouflage Earth Tones
        WindowsAccentColor("blue_gray", "Blue Gray", 0xFF69797EL, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("gray_dark", "Gray Dark", 0xFF4A5459L, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("liddy_green", "Liddy Green", 0xFF647C64L, AccentColorGroup.GREEN),
        WindowsAccentColor("sage", "Sage", 0xFF525E54L, AccentColorGroup.GREEN),
        WindowsAccentColor("camouflage_desert", "Camouflage Desert", 0xFF847545L, AccentColorGroup.NEUTRAL),
        WindowsAccentColor("camouflage", "Camouflage", 0xFF7E735FL, AccentColorGroup.NEUTRAL)
    )

    private val byHexMap: Map<Long, WindowsAccentColor> = colors.associateBy { it.argbHex }
    private val byIdMap: Map<String, WindowsAccentColor> = colors.associateBy { it.id }

    /** Canonical Windows 10 Mobile default accent color (Default Blue `#0078D7`). */
    val defaultColor: WindowsAccentColor
        get() = byHexMap.getValue(DEFAULT_ACCENT_HEX)

    /** Looks up a palette swatch by exact 32-bit ARGB hex value, or null if custom/unknown. */
    fun findByHex(argbHex: Long): WindowsAccentColor? = byHexMap[argbHex]

    /** Looks up a palette swatch by its stable snake_case [WindowsAccentColor.id]. */
    fun findById(id: String): WindowsAccentColor? = byIdMap[id]

    /** Returns all swatches belonging to [group], or all 48 official colors when [group] is null. */
    fun byGroup(group: AccentColorGroup?): List<WindowsAccentColor> =
        if (group == null) colors else colors.filter { it.group == group }
}
