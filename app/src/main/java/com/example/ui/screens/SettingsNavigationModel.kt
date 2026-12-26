package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Top-level section headers organizing the Settings home hub.
 */
enum class SettingsSectionGroup(val title: String) {
    LOOK_AND_FEEL("Look & live tiles"),
    EXPERIENCE("Apps & controls"),
    SYSTEM_PRIVACY("Permissions, system & data")
}

/**
 * Logical grouping headers inside the Personalization category screen.
 */
enum class PersonalizationGroup(val title: String) {
    APPEARANCE("Appearance & background"),
    GRID("Start grid & tiles"),
    ICONS("Icons & sizing")
}

/**
 * Top-level Windows 10 Mobile (Creators Update) Settings categories,
 * reorganized into three logical groups with most-used launcher controls first.
 */
enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val sectionGroup: SettingsSectionGroup
) {
    PERSONALIZATION(
        title = "Personalization",
        subtitle = "Theme, wallpaper, blur, grid, icon packs",
        icon = Icons.Outlined.Palette,
        sectionGroup = SettingsSectionGroup.LOOK_AND_FEEL
    ),
    LIVE_TILES(
        title = "Live Tiles",
        subtitle = "Clock, weather, photos, people, speed",
        icon = Icons.Outlined.Dashboard,
        sectionGroup = SettingsSectionGroup.LOOK_AND_FEEL
    ),
    APPS(
        title = "Apps & shortcuts",
        subtitle = "Recently added, hidden apps, widgets & links",
        icon = Icons.Outlined.Apps,
        sectionGroup = SettingsSectionGroup.EXPERIENCE
    ),
    GESTURES(
        title = "Gestures & home",
        subtitle = "Swipe down, double-tap lock, default launcher",
        icon = Icons.Outlined.TouchApp,
        sectionGroup = SettingsSectionGroup.EXPERIENCE
    ),
    PRIVACY(
        title = "Permissions & privacy",
        subtitle = "Granted status for runtime & system access",
        icon = Icons.Outlined.Security,
        sectionGroup = SettingsSectionGroup.SYSTEM_PRIVACY
    ),
    SYSTEM(
        title = "System",
        subtitle = "Display bars, notifications, battery, about",
        icon = Icons.Outlined.Smartphone,
        sectionGroup = SettingsSectionGroup.SYSTEM_PRIVACY
    ),
    BACKUP(
        title = "Backup & reset",
        subtitle = "Export JSON, restore layout, reset defaults",
        icon = Icons.Outlined.Backup,
        sectionGroup = SettingsSectionGroup.SYSTEM_PRIVACY
    );

    fun subcategories(): List<SettingsSubcategory> =
        SettingsSubcategory.entries.filter { it.category == this }

    companion object {
        fun bySection(group: SettingsSectionGroup): List<SettingsCategory> =
            entries.filter { it.sectionGroup == group }
    }
}

/**
 * Drill-down subcategory pages inside each Windows 10 Mobile Settings category.
 */
enum class SettingsSubcategory(
    val category: SettingsCategory,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val searchKeywords: List<String>,
    val personalizationGroup: PersonalizationGroup? = null,
    val subcategoryGroupTitle: String? = null
) {
    // Personalization — Appearance & background
    COLORS_THEME(
        category = SettingsCategory.PERSONALIZATION,
        title = "Colors & theme",
        description = "Windows 10 / 11 style, Dark or Light mode, accents, and tile colors",
        icon = Icons.Outlined.ColorLens,
        searchKeywords = listOf("accent", "color", "dynamic", "material you", "monet", "wallpaper color", "داینامیک", "palette", "swatch", "theme", "dark", "light", "auto", "blue", "red", "green", "gold", "purple", "رنگ", "تم", "شخصی سازی", "windows 11", "win11", "win 11", "fluent", "mica", "rounded", "ویندوز 11", "ویندوز ۱۱", "گرد"),
        personalizationGroup = PersonalizationGroup.APPEARANCE
    ),
    BACKGROUND_GLASS(
        category = SettingsCategory.PERSONALIZATION,
        title = "Background & blur",
        description = "Wallpaper source, display mode, blur intensity, and parallax",
        icon = Icons.Outlined.Wallpaper,
        searchKeywords = listOf("wallpaper", "background", "photo", "blur", "background blur", "بلر", "تار", "تاری", "glass", "android", "tiles only", "full screen", "parallax", "پس زمینه", "والپیپر"),
        personalizationGroup = PersonalizationGroup.APPEARANCE
    ),

    // Personalization — Start grid & tiles
    START_LAYOUT(
        category = SettingsCategory.PERSONALIZATION,
        title = "Grid & tiles",
        description = "Column density, tile transparency, and small tile labels",
        icon = Icons.Outlined.GridView,
        searchKeywords = listOf("columns", "more tiles", "grid", "transparent", "opacity", "labels", "small tile", "layout", "تایل", "شفافیت", "ستون", "چیدمان"),
        personalizationGroup = PersonalizationGroup.GRID
    ),

    // Personalization — Icons & sizing
    ICON_PACKS(
        category = SettingsCategory.PERSONALIZATION,
        title = "Icons & icon packs",
        description = "Installed icon packs and monochrome glyph styles",
        icon = Icons.Outlined.AutoAwesomeMosaic,
        searchKeywords = listOf("icon", "icons", "icon pack", "pack", "nova", "adw", "apex", "whicons", "monochrome", "glyph", "outline", "shaded", "duotone", "contrast", "white", "silhouette", "پک", "آیکون", "ایکون", "تک رنگ", "سفید"),
        personalizationGroup = PersonalizationGroup.ICONS
    ),
    ICON_SIZES(
        category = SettingsCategory.PERSONALIZATION,
        title = "Icon sizes",
        description = "Adjust icon scale separately for Small, Medium, Wide, and Large tiles",
        icon = Icons.Outlined.PhotoSizeSelectLarge,
        searchKeywords = listOf("size", "icon size", "scale", "small", "medium", "wide", "large", "enlarge", "shrink", "سایز", "اندازه", "بزرگ", "کوچک", "آیکون", "ایکون"),
        personalizationGroup = PersonalizationGroup.ICONS
    ),

    // Live Tiles
    LIVE_TILE_BEHAVIOR(
        category = SettingsCategory.LIVE_TILES,
        title = "Tile updates & speed",
        description = "Enable Live Tiles, choose 3D flip or pulse effect, and set speed",
        icon = Icons.Outlined.Tune,
        searchKeywords = listOf("live tiles", "flip", "pulse", "3d", "peek", "slide", "animation", "speed", "slow", "fast", "normal", "disable", "static", "per tile", "لایو تایل", "تایل", "غیرفعال", "خاموش", "استاتیک"),
        subcategoryGroupTitle = "Behavior & animation"
    ),
    CLOCK_TILE(
        category = SettingsCategory.LIVE_TILES,
        title = "Clock tile",
        description = "Choose digital, analog, dual, or flipping clock display",
        icon = Icons.Outlined.Schedule,
        searchKeywords = listOf("clock", "time", "analog", "digital", "dual", "watch", "dial", "ساعت", "آنالوگ", "دیجیتال", "دوگانه", "تایل ساعت"),
        subcategoryGroupTitle = "Built-in live sources"
    ),
    WEATHER_TILE(
        category = SettingsCategory.LIVE_TILES,
        title = "Weather",
        description = "Auto-location forecast, city search, and °C / °F units",
        icon = Icons.Outlined.Cloud,
        searchKeywords = listOf("weather", "city", "location", "gps", "open-meteo", "temperature", "tehran", "seattle", "celsius", "fahrenheit", "آب و هوا", "لوکیشن", "مکان", "شهر"),
        subcategoryGroupTitle = "Built-in live sources"
    ),
    PHOTOS_TILE(
        category = SettingsCategory.LIVE_TILES,
        title = "Photos tile",
        description = "Show photos from Google Photos on the Photos Live Tile",
        icon = Icons.Outlined.PhotoLibrary,
        searchKeywords = listOf("photos", "google photos", "gallery", "slideshow", "images", "picker", "album", "گوگل فوتو", "فوتو", "عکس", "تصاویر", "گالری", "آلبوم", "لایو تایل"),
        subcategoryGroupTitle = "Built-in live sources"
    ),
    PEOPLE_TILE(
        category = SettingsCategory.LIVE_TILES,
        title = "People tile",
        description = "Show your contacts as live avatars on the People tile",
        icon = Icons.Outlined.People,
        searchKeywords = listOf("people", "contacts", "مخاطب", "avatars", "friends", "phonebook"),
        subcategoryGroupTitle = "Built-in live sources"
    ),

    // Apps & Shortcuts
    APPS_LIST_OPTIONS(
        category = SettingsCategory.APPS,
        title = "All apps list",
        description = "Recently added section and hidden apps",
        icon = Icons.Outlined.Apps,
        searchKeywords = listOf("all apps", "recently added", "jump list", "search", "hide", "hidden", "unhide", "مخفی", "پنهان", "برنامه ها"),
        subcategoryGroupTitle = "App drawer"
    ),
    PIN_SHORTCUTS(
        category = SettingsCategory.APPS,
        title = "Widgets & shortcuts",
        description = "Add Android widgets or pin websites onto your Start screen",
        icon = Icons.Outlined.Link,
        searchKeywords = listOf("widget", "widgets", "ویجت", "add widget", "website", "pin", "shortcut", "url", "bookmark", "سایت", "میانبر"),
        subcategoryGroupTitle = "Start shortcuts"
    ),

    // Gestures & Home
    DEFAULT_HOME(
        category = SettingsCategory.GESTURES,
        title = "Default home app",
        description = "Set MetroStart as your device's default launcher",
        icon = Icons.Outlined.Smartphone,
        searchKeywords = listOf("home", "launcher", "default", "لانچر", "پیش فرض"),
        subcategoryGroupTitle = "Launcher role"
    ),
    GESTURES_LOCK(
        category = SettingsCategory.GESTURES,
        title = "Gestures & lock",
        description = "Swipe down for notification center, double-tap empty Start space to lock",
        icon = Icons.Outlined.Lock,
        searchKeywords = listOf("swipe down", "notification center", "shade", "action center", "double tap", "lock", "gesture", "accessibility", "قفل", "ژست"),
        subcategoryGroupTitle = "Touch gestures"
    ),

    // Permissions & Privacy
    PERMISSIONS_HUB(
        category = SettingsCategory.PRIVACY,
        title = "Permissions & access",
        description = "View granted status for runtime and special Android permissions",
        icon = Icons.Outlined.Security,
        searchKeywords = listOf(
            "permissions", "permission", "privacy", "access", "granted", "denied",
            "calendar", "contacts", "location", "notification access", "accessibility",
            "write settings", "usage", "brightness",
            "پرمیشن", "دسترسی", "مجوز", "حریم خصوصی", "اعلان", "مخاطب", "تقویم", "مکان"
        )
    ),

    // System
    DISPLAY_BARS(
        category = SettingsCategory.SYSTEM,
        title = "Display & bars",
        description = "Windows status bar and navigation bar",
        icon = Icons.Outlined.Devices,
        searchKeywords = listOf("status bar", "navigation bar", "nav", "display", "نوار وضعیت"),
        subcategoryGroupTitle = "Screen & chrome"
    ),
    NOTIFICATIONS_ACTION_CENTER(
        category = SettingsCategory.SYSTEM,
        title = "Notifications & actions",
        description = "Action Center notification listener and badges",
        icon = Icons.Outlined.Notifications,
        searchKeywords = listOf("notifications", "action center", "badges", "quick actions", "اعلان", "نوتیفیکیشن"),
        subcategoryGroupTitle = "Screen & chrome"
    ),
    BATTERY_PERFORMANCE(
        category = SettingsCategory.SYSTEM,
        title = "Battery & performance",
        description = "Performance mode and Battery Saver animation rules",
        icon = Icons.Outlined.BatteryStd,
        searchKeywords = listOf("battery", "performance", "speed", "low end", "saver", "animations", "باتری", "سرعت", "عملکرد"),
        subcategoryGroupTitle = "Power & device"
    ),
    ABOUT(
        category = SettingsCategory.SYSTEM,
        title = "About",
        description = "Creators Update build info and Public Live Tile API",
        icon = Icons.Outlined.Info,
        searchKeywords = listOf("about", "version", "api", "content provider", "broadcast", "build", "درباره", "نسخه"),
        subcategoryGroupTitle = "Power & device"
    ),

    // Backup & Reset
    BACKUP_RESTORE(
        category = SettingsCategory.BACKUP,
        title = "Backup, restore & reset",
        description = "Export or import Start layout JSON and reset defaults",
        icon = Icons.Outlined.Backup,
        searchKeywords = listOf("backup", "restore", "export", "import", "json", "reset", "بکاپ", "پشتیبان", "بازگردانی", "ریست")
    );
}

@Immutable
sealed interface SettingsDestination {
    data object Home : SettingsDestination
    data class Category(val category: SettingsCategory) : SettingsDestination
    data class Subcategory(
        val subcategory: SettingsSubcategory,
        val returnToHome: Boolean = false
    ) : SettingsDestination
}

object SettingsSearchIndex {
    fun search(query: String): List<SettingsSubcategory> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return SettingsSubcategory.entries.filter { sub ->
            sub.title.lowercase().contains(q) ||
                sub.description.lowercase().contains(q) ||
                sub.category.title.lowercase().contains(q) ||
                sub.searchKeywords.any { it.lowercase().contains(q) }
        }
    }
}
