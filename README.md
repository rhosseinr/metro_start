# MetroStart — Windows 10 Mobile Launcher for Android

Production-quality Android HOME launcher faithfully recreating the **Windows 10 Mobile (Creators Update, build 15254)** Start screen, Live Tiles, Folders, Action Center, and All Apps experience in Kotlin and Jetpack Compose.

---

## Architecture & Package Structure

```text
app/src/main/java/com/example/
├── MetroStartApp.kt                   # @HiltAndroidApp + WorkManager periodic weather scheduling
├── MainActivity.kt                    # @AndroidEntryPoint HOME launcher, edge-to-edge, screen/power receivers
├── di/
│   └── AppModule.kt                   # Hilt SingletonComponent providers (Room, DAOs, OkHttp)
├── data/
│   ├── local/                         # Room entities (TileEntity, FolderEntity, LiveTileCacheEntity) & DAOs
│   ├── preferences/                   # DataStore<Preferences> LauncherSettingsStore
│   ├── icon/                          # LruCache + disk thumbnail TileIconCache & API 33+ monochrome glyph extractor
│   ├── weather/                       # Keyless Open-Meteo REST client
│   └── repository/                    # InstalledAppsRepository (LauncherApps), StartLayoutRepository, LiveTileRepository
├── domain/
│   ├── model/                         # @Immutable domain models, 24 W10M accent colors, Backup DTOs
│   └── engine/                        # TilePackingEngine, AppListGroupingEngine, FuzzyAppSearchEngine, LiveTileScheduler
├── service/
│   ├── MetroNotificationListener.kt   # NotificationListenerService (Action Center, badges, Live Tiles, MediaSession)
│   ├── LiveTileContentProvider.kt     # Public 3rd-party Live Tile ContentProvider + BroadcastReceiver + XML parser
│   ├── ScreenLockAccessibilityService.kt # Biometric-safe Android 9+ double-tap-to-lock AccessibilityService
│   ├── WeatherSyncWorker.kt           # Battery-friendly WorkManager periodic weather updater (45m, network only)
│   └── QuickActionsController.kt      # Real Android system APIs / Settings Panels for Quick Actions
├── widget/
│   └── MetroWidgetHost.kt             # Experimental AppWidgetHost wrapper for Large/Wide tiles
└── ui/
    ├── theme/                         # Flat zero-radius Metro theme, pure #000000/#FFFFFF surfaces, bundled Open Sans/Noto Sans
    ├── state/                         # LauncherViewModel (UDF StateFlow)
    ├── components/                    # MetroTileView, FolderInlineExpander, ActionCenterSheet, WindowsStatusBar, TileCustomizationDialog
    └── screens/                       # LauncherRootScreen, StartScreen, AllAppsScreen, SettingsScreen, OnboardingScreen
```

---

## Key Features

- **Start Screen & Tight Reflow Engine**: 3-column (6 base units) and 4-column ("Show more tiles", 8 base units) layouts supporting Small (`1×1`), Medium (`2×2`), Wide (`4×2`), and Large (`4×4`) tiles with 4dp uniform gutters and deterministic row-based first-fit gap packing (`TilePackingEngine`).
- **Edit Mode & Folders**: Long-press enters Edit Mode (tile lift/shrink, top-right Unpin, bottom-right Resize popup, top-left Customize). Drag-and-drop reorders tiles with spring reflow and viewport-edge auto-scroll. Dropping one tile onto another creates a Windows 10 Mobile Folder with 2×2 icon preview, inline slide expansion, inline rename, and automatic dissolution when extracted.
- **Centralized Live Tile Engine**: Single coroutine ticker (`LiveTileScheduler`) with staggered tile phases, 3D `rotateX` flip, vertical slide-up, and photo peek animations. Pauses automatically on screen off, background, offscreen scroll, Battery Saver, and Performance Mode. Built-in sources: Clock, Calendar (`CalendarContract`), Weather (Open-Meteo, no API key), Photos (zero-permission Photo Picker), Notifications/Badges/Phone/Messages (`NotificationListenerService`), and Music Now Playing (`MediaSessionManager`).
- **Tile Customization & Parallax Transparency**: 24 official Windows 10 Mobile accent colors, per-tile color override, Dark/Light/Auto themes, Transparent Tiles with opacity slider, Parallax Start Background Picture (built-in Hero/Aurora/Sunset + custom Photo Picker), monochrome white glyph icon extraction, and JSON Backup/Restore.
- **All Apps & Multi-Script Jump List**: Horizontal swipe from Start or bottom-right arrow button, "Recently added" section, sticky square letter headers (`#`, `A–Z`, Persian/Arabic, Cyrillic via `java.text.Collator`), full-screen Jump List grid, long-press app menu, and bottom fuzzy/prefix search bar (English + Persian/Arabic).
- **Action Center**: Pull down from top of Start screen for grouped notifications with swipe-to-dismiss and Clear All + expandable/customizable 4-column Quick Actions grid (Wi-Fi Panel, Bluetooth, Flashlight, Airplane, Rotation Lock, Location, Quiet Hours, Brightness, Hotspot, Settings).
- **Performance & Play Policy Compliance**: `ProfileInstaller` baseline profile support, `LruCache` + disk thumbnail caching, `@Immutable` Compose models, Performance Mode toggle, R8 full shrinking in release, and zero broad storage/call-log/SMS permissions.

---

## Public Live Tile API (Third-Party Apps)

External Android apps can push live updates to any pinned tile using either the Broadcast Intent or ContentProvider:

### Option 1: Broadcast Intent
```kotlin
val intent = Intent("com.metrostart.action.UPDATE_LIVE_TILE").apply {
    putExtra("package_name", "com.yourcompany.yourapp")
    putExtra(
        "xml_payload",
        """
        <tile>
            <title>Breaking News</title>
            <text>Your live tile update text appears on the back face.</text>
            <subtitle>Just now</subtitle>
            <badge>3</badge>
            <animation>FLIP_3D</animation>
        </tile>
        """.trimIndent()
    )
}
context.sendBroadcast(intent)
```
Supported `<animation>` values: `FLIP_3D`, `SLIDE_UP`, `PEEK_CAROUSEL`, `STATIC`.

### Option 2: ContentProvider
```kotlin
val uri = Uri.parse("content://com.aistudio.metrostart.kxpwzq.livetile/tile")
val values = ContentValues().apply {
    put("package_name", "com.yourcompany.yourapp")
    put("title", "Package Shipped")
    put("text", "Arriving tomorrow by 5 PM")
    put("badge", 1)
    put("animation", "SLIDE_UP")
}
context.contentResolver.insert(uri, values)
```

---

## Build & Test Instructions

```bash
# Compile debug APK
./gradlew :app:assembleDebug

# Run JVM unit tests (TilePackingEngine, Folder logic, Jump List, Fuzzy Search, Scheduler)
./gradlew :app:testDebugUnitTest
```

---

## Automated GitHub Releases

Two GitHub Actions workflows are included under `.github/workflows/`:

- **`ci.yml` (`Android CI`)** — runs JVM unit tests and builds a Debug APK artifact on every push or pull request to `main`/`master`.
- **`release.yml` (`GitHub Release`)** — runs tests, builds release artifacts with SHA-256 checksums, and publishes them to **GitHub Releases**.

### Triggering a Release
- **Tag push:** Push a version tag starting with `v`:
  ```bash
  git tag v1.0.0
  git push origin v1.0.0
  ```
- **Manual run:** Open **Actions → GitHub Release → Run workflow** in GitHub (leave `tag_name` empty to use `v<versionName>` from `app/build.gradle.kts`).

### Signing Secrets (for Signed Release APK & AAB)
In your GitHub repository, open **Settings → Secrets and variables → Actions** and add:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded contents of your `.jks` upload keystore |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |

> **Note:** `app/build.gradle.kts` expects `keyAlias = "upload"`. To generate a compatible keystore:
> ```bash
> keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
>   -keyalg RSA -keysize 2048 -validity 10000
> base64 -w 0 my-upload-key.jks
> ```
> If these secrets are not configured yet, the workflow still succeeds and publishes an installable `-debug.apk` **pre-release** with a reminder until you add them.

### Double-Tap Lock Trade-Off Note
MetroStart uses `AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN` (Android 9+, `canRetrieveWindowContent="false"`) instead of `DevicePolicyManager.lockNow()`, because `DevicePolicyManager` forces PIN/password entry on unlock and disables fingerprint/Face Unlock on modern Android versions.

