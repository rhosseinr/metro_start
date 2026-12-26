package com.example.domain.engine

import com.example.domain.model.ActionCenterNotification
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource
import com.example.domain.model.NotificationCategory
import com.example.domain.model.NotificationGroup
import com.example.domain.model.PackageBadgeInfo
import com.example.domain.model.TileItem
import com.example.domain.model.UnreadSummary

/**
 * Raw framework-agnostic notification snapshot extracted from StatusBarNotification.
 * Kept free of Android framework imports so categorization and aggregation logic
 * can be unit-tested thoroughly on the JVM.
 */
data class RawNotificationEntry(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val androidCategory: String? = null,
    val number: Int = 0,
    val isGroupSummary: Boolean = false,
    val postTimeMillis: Long = 0L,
    val isClearable: Boolean = true
)

data class ProcessedNotifications(
    val groups: List<NotificationGroup>,
    val badges: Map<String, Int>,
    val packageBadges: Map<String, PackageBadgeInfo>,
    val payloads: Map<String, LiveTilePayload>,
    val summary: UnreadSummary
)

/**
 * Classifies notifications into Messages, Missed Calls, and general App Notifications,
 * deduplicates group summaries, reconciles Notification.number counts, and aggregates
 * folder unread badges without requiring restricted SMS or Call Log permissions.
 */
object UnreadNotificationClassifier {

    private val MESSAGE_ANDROID_CATEGORIES = setOf("msg", "email")
    private val CALL_ANDROID_CATEGORIES = setOf("call", "missed_call")
    private val GENERAL_NON_MESSAGE_CATEGORIES = setOf(
        "promo", "recommendation", "progress", "transport",
        "service", "sys", "alarm", "err", "reminder", "event", "workout", "navigation"
    )

    private val DIALER_PACKAGE_HINTS = listOf(
        "dialer", "telecom", "incallui", "contacts.phone", ".phone", "calllog", "voicemail", "truecaller"
    )

    private val MESSAGE_PACKAGE_HINTS = listOf(
        "messaging", "sms", "mms", "whatsapp", "telegram", "signal", "viber",
        "messenger", "orca", "discord", "slack", "teams", "skype", "wechat",
        "line.android", "kakao", "gmail", "outlook", "email", "mail", "spark",
        "bluebird", "bale", "eitaa", "rubika", "soroush", "igap", "gap", "messages"
    )

    private val MISSED_CALL_KEYWORDS = listOf(
        "missed call",
        "missed video call",
        "missed voice call",
        "voicemail",
        "new voicemail",
        "no answer",
        "unanswered call",
        "تماس از دست رفته",
        "تماس بی‌پاسخ",
        "تماس بی پاسخ",
        "تماس ناموفق",
        "پیام صوتی",
        "پست صوتی"
    )

    private val INCOMING_OR_ONGOING_CALL_KEYWORDS = listOf(
        "ongoing call",
        "active call",
        "incoming call",
        "dialing",
        "calling",
        "تماس در حال انجام",
        "در حال شماره‌گیری"
    )

    fun classifyCategory(
        packageName: String,
        title: String,
        text: String,
        androidCategory: String?
    ): NotificationCategory {
        val pkg = packageName.lowercase()
        val cat = androidCategory?.lowercase()
        val combined = "$title $text".lowercase()

        // 1. Explicit Android missed-call category
        if (cat == "missed_call") return NotificationCategory.MISSED_CALL

        // 2. Missed-call or voicemail keywords (unless it's clearly an ongoing/incoming call)
        val hasMissedKeyword = MISSED_CALL_KEYWORDS.any { combined.contains(it) }
        val isOngoingOrIncoming = INCOMING_OR_ONGOING_CALL_KEYWORDS.any { combined.contains(it) }
        if (hasMissedKeyword && !isOngoingOrIncoming) {
            return NotificationCategory.MISSED_CALL
        }

        // 3. Call-category notifications from dialer/phone packages
        if (cat in CALL_ANDROID_CATEGORIES && !isOngoingOrIncoming) {
            if (combined.contains("missed") || combined.contains("از دست رفته") || combined.contains("بی‌پاسخ")) {
                return NotificationCategory.MISSED_CALL
            }
            return NotificationCategory.APP
        }

        // 4. Explicit message or email category
        if (cat in MESSAGE_ANDROID_CATEGORIES) {
            return NotificationCategory.MESSAGE
        }

        // 5. Known non-message categories stay general app notifications even inside chat apps
        if (cat != null && cat in GENERAL_NON_MESSAGE_CATEGORIES) {
            return NotificationCategory.APP
        }

        // 6. Dialer package with generic "missed" wording
        if (DIALER_PACKAGE_HINTS.any { pkg.contains(it) } &&
            (combined.contains("missed") || combined.contains("از دست رفته") || combined.contains("بی‌پاسخ"))
        ) {
            return NotificationCategory.MISSED_CALL
        }

        // 7. Known messaging / SMS / email apps
        if (MESSAGE_PACKAGE_HINTS.any { pkg.contains(it) }) {
            return NotificationCategory.MESSAGE
        }

        return NotificationCategory.APP
    }

    fun process(
        entries: List<RawNotificationEntry>,
        selfPackageName: String
    ): ProcessedNotifications {
        val byPackage = entries
            .filter { it.packageName.isNotBlank() && it.packageName != selfPackageName }
            .groupBy { it.packageName }

        val groups = mutableListOf<NotificationGroup>()
        val badges = mutableMapOf<String, Int>()
        val packageBadges = mutableMapOf<String, PackageBadgeInfo>()
        val payloads = mutableMapOf<String, LiveTilePayload>()

        for ((pkg, pkgEntries) in byPackage) {
            val summaries = pkgEntries.filter { it.isGroupSummary }
            val nonSummaries = pkgEntries.filterNot { it.isGroupSummary }

            val meaningfulChildren = nonSummaries.filter { entry ->
                entry.title.isNotBlank() || entry.text.isNotBlank() || entry.number > 0 ||
                    entry.androidCategory == "missed_call"
            }

            // Keep a group summary only when no non-summary child notification exists
            val displayEntries = if (meaningfulChildren.isNotEmpty()) {
                meaningfulChildren
            } else {
                summaries.filter { entry ->
                    entry.title.isNotBlank() || entry.text.isNotBlank() || entry.number > 0 ||
                        entry.androidCategory == "missed_call"
                }
            }

            if (displayEntries.isEmpty()) continue

            val sortedEntries = displayEntries.sortedByDescending { it.postTimeMillis }
            val notifications = sortedEntries.map { entry ->
                val category = classifyCategory(
                    packageName = entry.packageName,
                    title = entry.title,
                    text = entry.text,
                    androidCategory = entry.androidCategory
                )
                val resolvedTitle = when {
                    entry.title.isNotBlank() -> entry.title
                    category == NotificationCategory.MISSED_CALL -> entry.appName.ifBlank { "Missed call" }
                    else -> entry.appName
                }
                ActionCenterNotification(
                    key = entry.key,
                    packageName = entry.packageName,
                    appName = entry.appName.ifBlank { entry.packageName },
                    title = resolvedTitle,
                    text = entry.text,
                    postTimeMillis = entry.postTimeMillis,
                    isClearable = entry.isClearable,
                    category = category,
                    unreadCount = entry.number.coerceAtLeast(1)
                )
            }

            val summaryMaxNumber = summaries.maxOfOrNull { it.number } ?: 0
            val packageUnreadCount = resolvePackageUnreadCount(
                displayEntries = sortedEntries,
                summaryMaxNumber = summaryMaxNumber
            )

            val group = NotificationGroup(
                packageName = pkg,
                appName = notifications.first().appName,
                notifications = notifications,
                unreadCount = packageUnreadCount
            )
            groups += group
            badges[pkg] = packageUnreadCount
            packageBadges[pkg] = PackageBadgeInfo(
                count = packageUnreadCount,
                category = group.primaryCategory
            )

            val latest = group.notifications.first()
            val source = group.primaryCategory.toLiveTileSource()
            val subtitle = buildLiveTileSubtitle(
                category = group.primaryCategory,
                totalUnread = packageUnreadCount,
                notificationRowCount = group.notifications.size
            )

            payloads[pkg] = LiveTilePayload(
                key = pkg,
                title = latest.title.ifBlank { group.appName },
                body = latest.text,
                subtitle = subtitle,
                badgeCount = packageUnreadCount,
                animationType = LiveTileAnimationType.FLIP_3D,
                source = source,
                timestampMillis = latest.postTimeMillis
            )
        }

        val sortedGroups = groups.sortedByDescending { it.latestPostTimeMillis }
        val summary = computeUnreadSummary(sortedGroups)

        return ProcessedNotifications(
            groups = sortedGroups,
            badges = badges,
            packageBadges = packageBadges,
            payloads = payloads,
            summary = summary
        )
    }

    /**
     * Resolves an accurate package unread count while guarding against double-counting
     * apps that mirror the total unread count on every child notification.
     */
    internal fun resolvePackageUnreadCount(
        displayEntries: List<RawNotificationEntry>,
        summaryMaxNumber: Int
    ): Int {
        if (displayEntries.isEmpty()) return summaryMaxNumber.coerceAtLeast(0)

        val childCount = displayEntries.size
        if (summaryMaxNumber > 0) {
            return maxOf(childCount, summaryMaxNumber)
        }

        if (childCount == 1) {
            return maxOf(1, displayEntries.first().number)
        }

        val positiveNumbers = displayEntries.map { it.number }.filter { it > 0 }
        if (positiveNumbers.isEmpty()) return childCount

        // Some apps set the package-wide total identically on every child notification.
        val allSameAndCoversChildren = positiveNumbers.size == childCount &&
            positiveNumbers.distinct().size == 1 &&
            positiveNumbers.first() >= childCount
        if (allSameAndCoversChildren) {
            return positiveNumbers.first()
        }

        return maxOf(childCount, displayEntries.sumOf { it.number.coerceAtLeast(1) })
    }

    /**
     * Aggregates unread counts across Messages, Missed Calls, and App Notifications
     * so that `summary.total` always matches the sum of group unread counts.
     */
    fun computeUnreadSummary(groups: List<NotificationGroup>): UnreadSummary {
        var messages = 0
        var missedCalls = 0
        var appNotifications = 0

        for (group in groups) {
            if (group.notifications.isEmpty()) continue
            val categories = group.notifications.map { it.category }.distinct()
            if (categories.size == 1) {
                when (categories.first()) {
                    NotificationCategory.MESSAGE -> messages += group.unreadCount
                    NotificationCategory.MISSED_CALL -> missedCalls += group.unreadCount
                    NotificationCategory.APP -> appNotifications += group.unreadCount
                }
            } else {
                // Mixed categories inside one package (e.g., missed call + voicemail/status alert)
                var msgRaw = 0
                var callRaw = 0
                var appRaw = 0
                for (n in group.notifications) {
                    val c = n.unreadCount.coerceAtLeast(1)
                    when (n.category) {
                        NotificationCategory.MESSAGE -> msgRaw += c
                        NotificationCategory.MISSED_CALL -> callRaw += c
                        NotificationCategory.APP -> appRaw += c
                    }
                }
                val rawSum = msgRaw + callRaw + appRaw
                val diff = group.unreadCount - rawSum
                if (diff > 0) {
                    when (group.primaryCategory) {
                        NotificationCategory.MESSAGE -> msgRaw += diff
                        NotificationCategory.MISSED_CALL -> callRaw += diff
                        NotificationCategory.APP -> appRaw += diff
                    }
                }
                messages += msgRaw
                missedCalls += callRaw
                appNotifications += appRaw
            }
        }

        return UnreadSummary(
            messages = messages,
            missedCalls = missedCalls,
            appNotifications = appNotifications
        )
    }

    fun computeFolderUnreadCount(
        folder: TileItem,
        payloads: Map<String, LiveTilePayload>
    ): Int {
        if (!folder.isFolder) return 0
        val uniquePackages = folder.folderChildren
            .map { it.packageName }
            .filter { it.isNotBlank() && !it.startsWith("builtin.") }
            .distinct()
        return uniquePackages.sumOf { pkg -> (payloads[pkg]?.badgeCount ?: 0).coerceAtLeast(0) }
    }

    fun resolveFolderPrimarySource(
        folder: TileItem,
        payloads: Map<String, LiveTilePayload>
    ): LiveTileSource? {
        if (!folder.isFolder) return null
        val activeSources = folder.folderChildren
            .map { it.packageName }
            .filter { it.isNotBlank() && !it.startsWith("builtin.") }
            .distinct()
            .mapNotNull { pkg ->
                payloads[pkg]?.takeIf { it.badgeCount > 0 }?.source
            }
        return when {
            LiveTileSource.PHONE in activeSources -> LiveTileSource.PHONE
            LiveTileSource.MESSAGES in activeSources -> LiveTileSource.MESSAGES
            activeSources.isNotEmpty() -> LiveTileSource.NOTIFICATION
            else -> null
        }
    }

    fun NotificationCategory.toLiveTileSource(): LiveTileSource = when (this) {
        NotificationCategory.MISSED_CALL -> LiveTileSource.PHONE
        NotificationCategory.MESSAGE -> LiveTileSource.MESSAGES
        NotificationCategory.APP -> LiveTileSource.NOTIFICATION
    }

    private fun buildLiveTileSubtitle(
        category: NotificationCategory,
        totalUnread: Int,
        notificationRowCount: Int
    ): String = when {
        category == NotificationCategory.MISSED_CALL && totalUnread == 1 -> "1 missed call"
        category == NotificationCategory.MISSED_CALL -> "$totalUnread missed calls"
        category == NotificationCategory.MESSAGE && totalUnread == 1 -> "1 unread message"
        category == NotificationCategory.MESSAGE -> "$totalUnread unread messages"
        notificationRowCount > 1 -> "+${notificationRowCount - 1} more"
        totalUnread > 1 -> "$totalUnread unread"
        else -> ""
    }
}
