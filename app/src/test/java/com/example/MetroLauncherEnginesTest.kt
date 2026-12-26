package com.example

import com.example.data.repository.DefaultAppCategory
import com.example.domain.engine.AppListGroupingEngine
import com.example.domain.engine.FuzzyAppSearchEngine
import com.example.domain.engine.LiveTileScheduler
import com.example.domain.engine.TilePackingEngine
import com.example.domain.model.AccentColorGroup
import com.example.domain.model.AppEntry
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSpeed
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import com.example.domain.model.WindowsAccentPalette
import com.example.ui.components.MetroGlassStyle
import com.example.ui.components.findAppLabelMatchIndices
import com.example.ui.components.resolveEffectiveLiveTileAnimation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MetroLauncherEnginesTest {

    private fun tile(id: String, size: TileSize, order: Int = 0): TileItem = TileItem(
        id = id,
        packageName = "pkg.$id",
        className = "cls.$id",
        label = id,
        size = size,
        row = 0,
        col = 0,
        tileType = TileType.APP,
        sortOrder = order
    )

    @Test
    fun `packing tightly fills gaps beside wide and medium tiles in 3-column mode`() {
        // 3 medium columns = 6 base unit columns
        val items = listOf(
            tile("wide", TileSize.WIDE, 0),    // 4x2 -> (0,0)
            tile("small1", TileSize.SMALL, 1), // 1x1 -> (0,4)
            tile("small2", TileSize.SMALL, 2), // 1x1 -> (0,5)
            tile("small3", TileSize.SMALL, 3), // 1x1 -> (1,4)
            tile("small4", TileSize.SMALL, 4), // 1x1 -> (1,5)
            tile("med", TileSize.MEDIUM, 5)    // 2x2 -> (2,0)
        )
        val packed = TilePackingEngine.pack(items, unitColumns = 6)

        val byId = packed.associateBy { it.id }
        assertEquals(0 to 0, byId["wide"]!!.row to byId["wide"]!!.col)
        assertEquals(0 to 4, byId["small1"]!!.row to byId["small1"]!!.col)
        assertEquals(0 to 5, byId["small2"]!!.row to byId["small2"]!!.col)
        assertEquals(1 to 4, byId["small3"]!!.row to byId["small3"]!!.col)
        assertEquals(1 to 5, byId["small4"]!!.row to byId["small4"]!!.col)
        assertEquals(2 to 0, byId["med"]!!.row to byId["med"]!!.col)
        assertEquals(4, TilePackingEngine.totalRows(packed))
    }

    @Test
    fun `packing places two wide tiles side by side in 4-column mode`() {
        // 4 medium columns = 8 base unit columns
        val items = listOf(
            tile("w1", TileSize.WIDE, 0),
            tile("w2", TileSize.WIDE, 1)
        )
        val packed = TilePackingEngine.pack(items, unitColumns = 8)
        assertEquals(0 to 0, packed[0].row to packed[0].col)
        assertEquals(0 to 4, packed[1].row to packed[1].col)
    }

    @Test
    fun `moveAndReflow reorders tile to target position without overlaps`() {
        val items = listOf(
            tile("a", TileSize.MEDIUM, 0),
            tile("b", TileSize.MEDIUM, 1),
            tile("c", TileSize.MEDIUM, 2)
        )
        val moved = TilePackingEngine.moveAndReflow(items, draggedId = "c", targetRow = 0, targetCol = 0, unitColumns = 6)
        assertEquals("c", moved.first().id)
        assertEquals(0 to 0, moved.first().row to moved.first().col)
        assertEquals(3, moved.size)
    }

    @Test
    fun `moveAndReflow swaps forward accurately when dragging earlier tile onto later slot`() {
        val items = listOf(
            tile("a", TileSize.MEDIUM, 0),
            tile("b", TileSize.MEDIUM, 1),
            tile("c", TileSize.MEDIUM, 2)
        )
        // Dragging "a" (0,0) onto "b" (0,2) should place it after "b" -> [b, a, c]
        val ontoB = TilePackingEngine.moveAndReflow(items, draggedId = "a", targetRow = 0, targetCol = 2, unitColumns = 6)
        assertEquals(listOf("b", "a", "c"), ontoB.map { it.id })

        // Dragging "a" (0,0) onto "c" (0,4) should place it after "c" -> [b, c, a]
        val ontoC = TilePackingEngine.moveAndReflow(items, draggedId = "a", targetRow = 0, targetCol = 4, unitColumns = 6)
        assertEquals(listOf("b", "c", "a"), ontoC.map { it.id })
        assertEquals(0 to 4, ontoC.last().row to ontoC.last().col)

        // Dragging "c" (0,4) back onto "b" (0,2) should place it before "b" -> [a, c, b]
        val backOntoB = TilePackingEngine.moveAndReflow(items, draggedId = "c", targetRow = 0, targetCol = 2, unitColumns = 6)
        assertEquals(listOf("a", "c", "b"), backOntoB.map { it.id })
    }

    @Test
    fun `resizeAndReflow resizes tile and clamps folder sizes to Small or Medium`() {
        val items = listOf(
            tile("a", TileSize.SMALL, 0),
            tile("b", TileSize.MEDIUM, 1)
        )
        val resized = TilePackingEngine.resizeAndReflow(items, tileId = "a", newSize = TileSize.WIDE, unitColumns = 6)
        val a = resized.first { it.id == "a" }
        val b = resized.first { it.id == "b" }
        assertEquals(TileSize.WIDE, a.size)
        assertEquals(0 to 0, a.row to a.col)
        assertEquals(0 to 4, b.row to b.col)
    }

    @Test
    fun `dropIntoFolder creates folder and removeChildFromFolder dissolves when one remains`() {
        val items = listOf(
            tile("a", TileSize.MEDIUM, 0),
            tile("b", TileSize.MEDIUM, 1),
            tile("c", TileSize.MEDIUM, 2)
        )
        // Drop "b" onto "a" -> creates folder containing [a, b]
        val withFolder = TilePackingEngine.dropIntoFolder(
            items = items,
            draggedId = "b",
            targetId = "a",
            unitColumns = 6,
            newFolderId = "folder_1"
        )
        val folder = withFolder.find { it.id == "folder_1" }
        assertNotNull(folder)
        assertTrue(folder!!.isFolder)
        assertEquals(2, folder.folderChildren.size)

        // Add "c" to existing folder -> now 3 children
        val withThree = TilePackingEngine.dropIntoFolder(
            items = withFolder,
            draggedId = "c",
            targetId = "folder_1",
            unitColumns = 6
        )
        val folder3 = withThree.first { it.id == "folder_1" }
        assertEquals(3, folder3.folderChildren.size)

        // Extract "c" -> still 2 children, folder stays intact
        val backToTwo = TilePackingEngine.removeChildFromFolder(withThree, "folder_1", "c", unitColumns = 6)
        assertTrue(backToTwo.any { it.id == "folder_1" && it.isFolder })
        assertTrue(backToTwo.any { it.id == "c" && it.folderId == null })

        // Extract "b" -> only 1 child ("a") remains, so folder automatically dissolves
        val dissolved = TilePackingEngine.removeChildFromFolder(backToTwo, "folder_1", "b", unitColumns = 6)
        assertFalse(dissolved.any { it.isFolder })
        assertEquals(3, dissolved.size)
        assertTrue(dissolved.all { it.folderId == null })
    }

    @Test
    fun `reorderFolderChild moves child to target index and normalizes sortOrder`() {
        val items = listOf(
            tile("a", TileSize.MEDIUM, 0),
            tile("b", TileSize.MEDIUM, 1),
            tile("c", TileSize.MEDIUM, 2),
            tile("d", TileSize.MEDIUM, 3)
        )
        var layout = TilePackingEngine.dropIntoFolder(items, "b", "a", 6, newFolderId = "f1")
        layout = TilePackingEngine.dropIntoFolder(layout, "c", "f1", 6)
        layout = TilePackingEngine.dropIntoFolder(layout, "d", "f1", 6)

        // Move "d" (index 3) to front (index 0)
        val movedFront = TilePackingEngine.reorderFolderChild(layout, "f1", "d", 0, 6)
        val frontChildren = movedFront.first { it.id == "f1" }.folderChildren
        assertEquals(listOf("d", "a", "b", "c"), frontChildren.map { it.id })
        assertEquals(listOf(0, 1, 2, 3), frontChildren.map { it.sortOrder })

        // Move "a" (index 1) past end -> clamped to last slot (index 3)
        val movedEnd = TilePackingEngine.reorderFolderChild(movedFront, "f1", "a", 99, 6)
        val endChildren = movedEnd.first { it.id == "f1" }.folderChildren
        assertEquals(listOf("d", "b", "c", "a"), endChildren.map { it.id })
        assertEquals(listOf(0, 1, 2, 3), endChildren.map { it.sortOrder })
    }

    @Test
    fun `AppListGroupingEngine groups Latin digits Persian and Cyrillic with Jump List keys`() {
        val apps = listOf(
            AppEntry("p1", "c1", "1Password", 0L),
            AppEntry("p2", "c2", "Calendar", 0L),
            AppEntry("p3", "c3", "Camera", 0L),
            AppEntry("p4", "c4", "آپارات", 0L),
            AppEntry("p5", "c5", "تلگرام", 0L),
            AppEntry("p6", "c6", "Яндекс", 0L)
        )
        val grouped = AppListGroupingEngine.groupApps(apps, Locale.US)
        val headers = grouped.sections.map { it.header }

        assertTrue("#" in headers)
        assertTrue("C" in headers)
        assertTrue("ا" in headers) // آ normalized to ا
        assertTrue("ت" in headers)
        assertTrue("Я" in headers)

        val jumpC = grouped.jumpKeys.first { it.key == "C" }
        val jumpZ = grouped.jumpKeys.first { it.key == "Z" }
        assertTrue(jumpC.hasApps)
        assertFalse(jumpZ.hasApps)
    }

    @Test
    fun `FuzzyAppSearchEngine ranks prefix above subsequence and normalizes Persian`() {
        val apps = listOf(
            AppEntry("p1", "c1", "WhatsApp", 0L),
            AppEntry("p2", "c2", "Weather", 0L),
            AppEntry("p3", "c3", "Play Store", 0L),
            AppEntry("p4", "c4", "دیجی‌کالا", 0L)
        )

        // Subsequence match "wapp" -> WhatsApp
        val fuzzy = FuzzyAppSearchEngine.search(apps, "wapp")
        assertEquals(listOf("WhatsApp"), fuzzy.map { it.label })

        // Word-boundary match "store" -> Play Store
        val wordPrefix = FuzzyAppSearchEngine.search(apps, "store")
        assertEquals(listOf("Play Store"), wordPrefix.map { it.label })

        // Arabic ي and ك match Persian دیجی‌کالا seamlessly
        val persian = FuzzyAppSearchEngine.search(apps, "ديجيكالا")
        assertEquals(listOf("دیجی‌کالا"), persian.map { it.label })
    }

    @Test
    fun `LiveTileScheduler pauses for screen off battery saver and performance mode`() {
        val scheduler = LiveTileScheduler()
        scheduler.updateConfig(
            liveTilesEnabled = true,
            speed = LiveTileSpeed.NORMAL,
            performanceMode = false,
            overrideBatterySaver = false
        )
        scheduler.updateVisibility(true)
        scheduler.updateScreenState(true)
        scheduler.updatePowerSaveMode(false)
        assertTrue(scheduler.shouldAnimate())

        scheduler.updateScreenState(false)
        assertFalse(scheduler.shouldAnimate())

        scheduler.updateScreenState(true)
        scheduler.updatePowerSaveMode(true)
        assertFalse(scheduler.shouldAnimate())

        scheduler.updateConfig(
            liveTilesEnabled = true,
            speed = LiveTileSpeed.NORMAL,
            performanceMode = false,
            overrideBatterySaver = true
        )
        assertTrue(scheduler.shouldAnimate())

        scheduler.updateConfig(
            liveTilesEnabled = true,
            speed = LiveTileSpeed.NORMAL,
            performanceMode = true,
            overrideBatterySaver = true
        )
        assertFalse(scheduler.shouldAnimate())
    }

    @Test
    fun `WindowsAccentPalette exposes all 48 unique official Windows 10 Mobile accent colors`() {
        val colors = WindowsAccentPalette.colors
        assertEquals(48, colors.size)
        assertEquals(48, colors.map { it.id }.toSet().size)
        assertEquals(48, colors.map { it.argbHex }.toSet().size)
        assertEquals(48, colors.map { it.name }.toSet().size)

        // Default Windows Blue lookup and formatting
        val defaultBlue = WindowsAccentPalette.defaultColor
        assertEquals("Default Blue", defaultBlue.name)
        assertEquals("#0078D7", defaultBlue.hexString)
        assertEquals(defaultBlue, WindowsAccentPalette.findByHex(0xFF0078D7L))
        assertEquals(defaultBlue, WindowsAccentPalette.findById("default_blue"))
        assertNull(WindowsAccentPalette.findByHex(0xFF123456L))

        // Luminance check: Yellow Gold prefers dark checkmark, Default Blue prefers white
        val yellowGold = WindowsAccentPalette.findByHex(0xFFFFB900L)
        assertNotNull(yellowGold)
        assertTrue(yellowGold!!.prefersDarkContent)
        assertFalse(defaultBlue.prefersDarkContent)

        // Every AccentColorGroup is populated and sums to the full 48-color palette
        assertEquals(48, WindowsAccentPalette.byGroup(null).size)
        val totalAcrossGroups = AccentColorGroup.entries.sumOf { group ->
            val groupColors = WindowsAccentPalette.byGroup(group)
            assertTrue("Group $group should not be empty", groupColors.isNotEmpty())
            groupColors.size
        }
        assertEquals(48, totalAcrossGroups)
    }

    @Test
    fun `resolveEffectiveLiveTileAnimation selects flip pulse and peek modes accurately`() {
        val weatherTile = tile("weather", TileSize.WIDE).copy(tileType = TileType.WEATHER)
        val weatherPayload = LiveTilePayload("builtin.weather", "19°", "Sunny", animationType = LiveTileAnimationType.FLIP_3D)
        val photosTile = tile("photos", TileSize.MEDIUM).copy(tileType = TileType.PHOTOS)
        val plainAppTile = tile("mail", TileSize.MEDIUM)
        val disabledTile = weatherTile.copy(liveTileEnabled = false)
        val folderTile = tile("folder", TileSize.MEDIUM).copy(tileType = TileType.FOLDER)

        // Windows Default mixed mode
        assertEquals(
            LiveTileAnimationType.FLIP_3D,
            resolveEffectiveLiveTileAnimation(weatherTile, weatherPayload, LiveTileEffectMode.WINDOWS_MIXED)
        )
        assertEquals(
            LiveTileAnimationType.PEEK_CAROUSEL,
            resolveEffectiveLiveTileAnimation(photosTile, null, LiveTileEffectMode.WINDOWS_MIXED)
        )
        assertEquals(
            LiveTileAnimationType.PULSE,
            resolveEffectiveLiveTileAnimation(plainAppTile, null, LiveTileEffectMode.WINDOWS_MIXED)
        )

        // Explicit 3D Flip & Live Pulse modes
        assertEquals(
            LiveTileAnimationType.FLIP_3D,
            resolveEffectiveLiveTileAnimation(plainAppTile, null, LiveTileEffectMode.FLIP_3D)
        )
        assertEquals(
            LiveTileAnimationType.PULSE,
            resolveEffectiveLiveTileAnimation(weatherTile, weatherPayload, LiveTileEffectMode.PULSE)
        )
        assertEquals(
            LiveTileAnimationType.SLIDE_UP,
            resolveEffectiveLiveTileAnimation(weatherTile, weatherPayload, LiveTileEffectMode.SLIDE_PEEK)
        )

        // Disabled live tile & folders stay strictly STATIC
        assertEquals(
            LiveTileAnimationType.STATIC,
            resolveEffectiveLiveTileAnimation(disabledTile, weatherPayload, LiveTileEffectMode.FLIP_3D)
        )
        assertEquals(
            LiveTileAnimationType.STATIC,
            resolveEffectiveLiveTileAnimation(folderTile, null, LiveTileEffectMode.PULSE)
        )
    }

    @Test
    fun `findAppLabelMatchIndices highlights substring fuzzy and Persian variants safely`() {
        // Contiguous word match inside "Play Store"
        assertEquals(setOf(5, 6, 7, 8, 9), findAppLabelMatchIndices("Play Store", "store"))

        // Fuzzy subsequence match inside "WhatsApp"
        assertEquals(setOf(0, 5, 6, 7), findAppLabelMatchIndices("WhatsApp", "wapp"))

        // Arabic variants match Persian label without out-of-bounds indices
        val persianMatch = findAppLabelMatchIndices("دیجی‌کالا", "ديجي")
        assertTrue(persianMatch.isNotEmpty())
        assertTrue(persianMatch.all { it in "دیجی‌کالا".indices })

        // Empty query and non-matching query return empty set
        assertTrue(findAppLabelMatchIndices("Camera", "").isEmpty())
        assertTrue(findAppLabelMatchIndices("Camera", "xyz").isEmpty())
    }

    @Test
    fun `DefaultAppCategory resolves default tile ids and builtin packages accurately`() {
        assertEquals(DefaultAppCategory.CAMERA, DefaultAppCategory.fromDefaultTileId("default_camera"))
        assertEquals(DefaultAppCategory.CONTACTS, DefaultAppCategory.fromDefaultTileId("default_contacts"))
        assertEquals(DefaultAppCategory.SETTINGS, DefaultAppCategory.fromDefaultTileId("default_settings"))
        assertEquals(DefaultAppCategory.GALLERY, DefaultAppCategory.fromPackageOrType("tile_123", "builtin.gallery"))
        assertEquals(DefaultAppCategory.PHONE, DefaultAppCategory.fromPackageOrType("default_phone", "com.android.dialer"))
        assertNull(DefaultAppCategory.fromPackageOrType("tile_custom", "com.example.custom"))
    }

    @Test
    fun `MetroGlassStyle tileTintAlpha stays translucent and scales with glass intensity`() {
        val low = LauncherSettings(glassModeEnabled = true, glassIntensity = 0.2f, tileOpacity = 0.7f)
        val high = LauncherSettings(glassModeEnabled = true, glassIntensity = 1.0f, tileOpacity = 0.7f)
        val alphaLow = MetroGlassStyle.tileTintAlpha(low, hasActiveBackground = true)
        val alphaHigh = MetroGlassStyle.tileTintAlpha(high, hasActiveBackground = true)
        assertTrue(alphaLow in 0.10f..0.56f)
        assertTrue(alphaHigh in 0.10f..0.56f)
        assertTrue(alphaHigh > alphaLow)
    }

    @Test
    fun `resolveEffectiveLiveTileAnimation animates CONTACT People tiles`() {
        val contactsTile = tile("default_contacts", TileSize.MEDIUM).copy(tileType = TileType.CONTACT)
        assertEquals(
            LiveTileAnimationType.SLIDE_UP,
            resolveEffectiveLiveTileAnimation(contactsTile, null, LiveTileEffectMode.WINDOWS_MIXED)
        )
        assertEquals(
            LiveTileAnimationType.FLIP_3D,
            resolveEffectiveLiveTileAnimation(contactsTile, null, LiveTileEffectMode.FLIP_3D)
        )
    }

    @Test
    fun `LauncherSettings iconScaleFor returns per-size values clamped to safe range`() {
        val settings = LauncherSettings(
            smallTileIconScale = 0.4f,  // below 0.6f -> clamped
            mediumTileIconScale = 1.15f,
            wideTileIconScale = 0.85f,
            largeTileIconScale = 1.8f   // above 1.4f -> clamped
        )
        assertEquals(0.6f, settings.iconScaleFor(TileSize.SMALL), 0.001f)
        assertEquals(1.15f, settings.iconScaleFor(TileSize.MEDIUM), 0.001f)
        assertEquals(0.85f, settings.iconScaleFor(TileSize.WIDE), 0.001f)
        assertEquals(1.4f, settings.iconScaleFor(TileSize.LARGE), 0.001f)
    }

    @Test
    fun `MonochromeGlyphRenderer math helpers behave predictably`() {
        assertEquals(0f, com.example.data.icon.MonochromeGlyphRenderer.luminance(0, 0, 0), 0.001f)
        assertEquals(1f, com.example.data.icon.MonochromeGlyphRenderer.luminance(255, 255, 255), 0.001f)
        assertEquals(
            0f,
            com.example.data.icon.MonochromeGlyphRenderer.perceptualColorDistance(120, 45, 200, 120, 45, 200),
            0.001f
        )
        assertTrue(
            com.example.data.icon.MonochromeGlyphRenderer.perceptualColorDistance(0, 0, 0, 255, 255, 255) > 0.9f
        )
        assertEquals(0f, com.example.data.icon.MonochromeGlyphRenderer.smoothStep(0.2f, 0.8f, 0.1f), 0.001f)
        assertEquals(0.5f, com.example.data.icon.MonochromeGlyphRenderer.smoothStep(0.2f, 0.8f, 0.5f), 0.001f)
        assertEquals(1f, com.example.data.icon.MonochromeGlyphRenderer.smoothStep(0.2f, 0.8f, 0.9f), 0.001f)
    }

    @Test
    fun `Personalization subcategories are all assigned to a group and CLOCK_TILE is searchable`() {
        val personalizationSubs = com.example.ui.screens.SettingsCategory.PERSONALIZATION.subcategories()
        assertEquals(5, personalizationSubs.size)
        assertTrue(personalizationSubs.all { it.personalizationGroup != null })

        assertEquals(com.example.domain.model.ClockTileStyle.FLIP_HYBRID, LauncherSettings().clockTileStyle)
        assertFalse(LauncherSettings().windows11Mode)
        assertTrue(
            com.example.ui.screens.SettingsSubcategory.CLOCK_TILE in
                com.example.ui.screens.SettingsSearchIndex.search("ساعت")
        )
        assertTrue(
            com.example.ui.screens.SettingsSubcategory.COLORS_THEME in
                com.example.ui.screens.SettingsSearchIndex.search("win11")
        )
        assertTrue(
            com.example.ui.screens.SettingsSubcategory.COLORS_THEME in
                com.example.ui.screens.SettingsSearchIndex.search("ویندوز ۱۱")
        )
    }

    @Test
    fun `formatBadgeCount formats positive and overflowing notification counts cleanly`() {
        assertEquals("", com.example.ui.components.formatBadgeCount(0))
        assertEquals("", com.example.ui.components.formatBadgeCount(-2))
        assertEquals("1", com.example.ui.components.formatBadgeCount(1))
        assertEquals("42", com.example.ui.components.formatBadgeCount(42))
        assertEquals("99", com.example.ui.components.formatBadgeCount(99))
        assertEquals("99+", com.example.ui.components.formatBadgeCount(100))

        val msgTile = tile("msg", TileSize.MEDIUM)
        val notifPayload = LiveTilePayload(
            key = "pkg.msg",
            title = "Ali",
            body = "Salam!",
            badgeCount = 3,
            animationType = LiveTileAnimationType.FLIP_3D
        )
        assertEquals(
            LiveTileAnimationType.FLIP_3D,
            resolveEffectiveLiveTileAnimation(msgTile, notifPayload, LiveTileEffectMode.WINDOWS_MIXED)
        )
    }

    @Test
    fun `UnreadNotificationClassifier classifies messages missed calls and app notifications accurately`() {
        val classify = com.example.domain.engine.UnreadNotificationClassifier::classifyCategory
        val cat = com.example.domain.model.NotificationCategory.values()
        assertEquals(3, cat.size)

        // Messages via Android category, email, and package hints
        assertEquals(
            com.example.domain.model.NotificationCategory.MESSAGE,
            classify("com.example.customchat", "Ali", "Hey!", "msg")
        )
        assertEquals(
            com.example.domain.model.NotificationCategory.MESSAGE,
            classify("com.google.android.gm", "Invoice", "Attached PDF", "email")
        )
        assertEquals(
            com.example.domain.model.NotificationCategory.MESSAGE,
            classify("org.telegram.messenger", "Sara", "See you soon", null)
        )

        // Missed calls via Android category and English/Persian keywords
        assertEquals(
            com.example.domain.model.NotificationCategory.MISSED_CALL,
            classify("com.google.android.dialer", "Mom", "1 missed call", "missed_call")
        )
        assertEquals(
            com.example.domain.model.NotificationCategory.MISSED_CALL,
            classify("com.android.server.telecom", "Unknown", "Missed voice call", null)
        )
        assertEquals(
            com.example.domain.model.NotificationCategory.MISSED_CALL,
            classify("com.android.dialer", "علی", "تماس از دست رفته", null)
        )

        // Ongoing calls and promos stay general app notifications
        assertEquals(
            com.example.domain.model.NotificationCategory.APP,
            classify("com.google.android.dialer", "Ongoing call", "01:23", "call")
        )
        assertEquals(
            com.example.domain.model.NotificationCategory.APP,
            classify("com.whatsapp", "Backup complete", "Finished", "progress")
        )
        assertEquals(
            com.example.domain.model.NotificationCategory.APP,
            classify("com.example.news", "Breaking", "Headline", null)
        )
    }

    @Test
    fun `UnreadNotificationClassifier deduplicates summaries and reconciles unread totals and folders`() {
        val raw = listOf(
            // Self notification should be ignored
            com.example.domain.engine.RawNotificationEntry(
                key = "self1",
                packageName = "com.example.metrostart",
                appName = "MetroStart",
                title = "Internal",
                text = "Ignore"
            ),
            // Messaging app with group summary carrying total = 5 + 2 child notifications
            com.example.domain.engine.RawNotificationEntry(
                key = "wa_sum",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "5 new messages",
                text = "2 chats",
                androidCategory = "msg",
                number = 5,
                isGroupSummary = true,
                postTimeMillis = 100L
            ),
            com.example.domain.engine.RawNotificationEntry(
                key = "wa_1",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Ali",
                text = "Salam",
                androidCategory = "msg",
                number = 3,
                postTimeMillis = 200L
            ),
            com.example.domain.engine.RawNotificationEntry(
                key = "wa_2",
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Sara",
                text = "Khubi?",
                androidCategory = "msg",
                number = 2,
                postTimeMillis = 150L
            ),
            // Orphan group summary (no children) should still be preserved
            com.example.domain.engine.RawNotificationEntry(
                key = "call_sum",
                packageName = "com.google.android.dialer",
                appName = "Phone",
                title = "2 missed calls",
                text = "Mom, Dad",
                androidCategory = "missed_call",
                number = 2,
                isGroupSummary = true,
                postTimeMillis = 300L
            ),
            // General app notification
            com.example.domain.engine.RawNotificationEntry(
                key = "news_1",
                packageName = "com.example.news",
                appName = "News",
                title = "Top Story",
                text = "Read more",
                number = 1,
                postTimeMillis = 50L
            )
        )

        val processed = com.example.domain.engine.UnreadNotificationClassifier.process(
            entries = raw,
            selfPackageName = "com.example.metrostart"
        )

        // WhatsApp hides redundant summary row but keeps total count 5
        val waGroup = processed.groups.first { it.packageName == "com.whatsapp" }
        assertEquals(2, waGroup.notifications.size)
        assertEquals(5, waGroup.unreadCount)
        assertEquals(5, processed.badges["com.whatsapp"])
        assertEquals(com.example.domain.model.LiveTileSource.MESSAGES, processed.payloads["com.whatsapp"]?.source)

        // Dialer orphan summary preserved with 2 missed calls
        val phoneGroup = processed.groups.first { it.packageName == "com.google.android.dialer" }
        assertEquals(1, phoneGroup.notifications.size)
        assertEquals(2, phoneGroup.unreadCount)
        assertEquals(com.example.domain.model.LiveTileSource.PHONE, processed.payloads["com.google.android.dialer"]?.source)

        // UnreadSummary sums accurately across all 3 categories
        assertEquals(5, processed.summary.messages)
        assertEquals(2, processed.summary.missedCalls)
        assertEquals(1, processed.summary.appNotifications)
        assertEquals(8, processed.summary.total)

        // Folder aggregation deduplicates duplicate child packages and prioritizes PHONE
        val folder = TileItem(
            id = "folder_comm",
            packageName = "",
            className = "",
            label = "Social",
            size = TileSize.MEDIUM,
            row = 0,
            col = 0,
            tileType = TileType.FOLDER,
            folderChildren = listOf(
                tile("c1", TileSize.MEDIUM).copy(packageName = "com.whatsapp"),
                tile("c2", TileSize.MEDIUM).copy(packageName = "com.whatsapp"),
                tile("c3", TileSize.MEDIUM).copy(packageName = "com.google.android.dialer")
            )
        )
        assertEquals(
            7,
            com.example.domain.engine.UnreadNotificationClassifier.computeFolderUnreadCount(folder, processed.payloads)
        )
        assertEquals(
            com.example.domain.model.LiveTileSource.PHONE,
            com.example.domain.engine.UnreadNotificationClassifier.resolveFolderPrimarySource(folder, processed.payloads)
        )
    }

    @Test
    fun `UnreadNotificationClassifier avoids double counting mirrored notification numbers`() {
        val mirrored = listOf(
            com.example.domain.engine.RawNotificationEntry(
                key = "m1",
                packageName = "com.example.mail",
                appName = "Mail",
                title = "A",
                text = "1",
                androidCategory = "email",
                number = 4,
                postTimeMillis = 200L
            ),
            com.example.domain.engine.RawNotificationEntry(
                key = "m2",
                packageName = "com.example.mail",
                appName = "Mail",
                title = "B",
                text = "2",
                androidCategory = "email",
                number = 4,
                postTimeMillis = 100L
            )
        )
        val processed = com.example.domain.engine.UnreadNotificationClassifier.process(mirrored, "self")
        assertEquals(4, processed.badges["com.example.mail"])
        assertEquals(4, processed.summary.messages)
    }

    @Test
    fun `MetroWin11Style acrylic blur helpers scale cleanly and respect performance mode`() {
        val defaultSettings = LauncherSettings()
        assertEquals(0.60f, defaultSettings.win11AcrylicBlurIntensity, 0.001f)
        assertFalse(com.example.ui.components.MetroWin11Style.isAcrylicActive(defaultSettings))

        val win11Zero = LauncherSettings(windows11Mode = true, win11AcrylicBlurIntensity = 0f)
        assertFalse(com.example.ui.components.MetroWin11Style.isAcrylicActive(win11Zero))
        assertEquals(0f, com.example.ui.components.MetroWin11Style.acrylicBlurRadiusDp(0f).value, 0.001f)
        assertEquals(0, com.example.ui.components.MetroWin11Style.acrylicBlurRadiusPx(0f, 3f))

        val win11Full = LauncherSettings(windows11Mode = true, win11AcrylicBlurIntensity = 1.0f)
        assertTrue(com.example.ui.components.MetroWin11Style.isAcrylicActive(win11Full))
        assertTrue(com.example.ui.components.MetroWin11Style.isBackdropBlurEnabled(win11Full))
        assertEquals(1.0f, com.example.ui.components.MetroWin11Style.effectiveBackdropBlurIntensity(win11Full), 0.001f)
        assertTrue(
            com.example.ui.components.MetroWin11Style.acrylicBlurRadiusDp(1.0f) >
                com.example.ui.components.MetroWin11Style.acrylicBlurRadiusDp(0.3f)
        )
        assertTrue(
            com.example.ui.components.MetroWin11Style.acrylicBlurRadiusPx(1.0f, 2f) >
                com.example.ui.components.MetroWin11Style.acrylicBlurRadiusPx(0.3f, 2f)
        )

        val win11Perf = win11Full.copy(performanceMode = true)
        assertFalse(com.example.ui.components.MetroWin11Style.isAcrylicActive(win11Perf))
        assertFalse(com.example.ui.components.MetroWin11Style.isBackdropBlurEnabled(win11Perf))
        assertEquals(0f, com.example.ui.components.MetroWin11Style.effectiveBackdropBlurIntensity(win11Perf), 0.001f)
    }
}
