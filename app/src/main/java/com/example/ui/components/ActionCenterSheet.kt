package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.DoNotDisturb
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.ActionCenterNotification
import com.example.domain.model.NotificationCategory
import com.example.domain.model.NotificationGroup
import com.example.domain.model.QuickActionState
import com.example.domain.model.QuickActionType
import com.example.domain.model.UnreadSummary
import com.example.ui.theme.LocalIsWindows11
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val MissedCallAccent = Color(0xFFEF5350)

/**
 * Windows 10 Mobile / Windows 11 pull-down Action Center overlay:
 * - Live unread count summary & filter strip (All / Messages / Missed calls / Apps)
 * - Grouped notifications with per-group unread badges, category icons, tap-to-open,
 *   horizontal swipe-to-dismiss, and Clear All / Clear category
 * - Expandable / Collapsible 4-column Quick Actions tile grid with inline reorder
 */
@Composable
fun ActionCenterSheet(
    visible: Boolean,
    accentColorHex: Long,
    useWindowsStatusBar: Boolean = false,
    notificationGroups: List<NotificationGroup>,
    isNotificationAccessEnabled: Boolean,
    quickActions: List<QuickActionState>,
    onQuickActionClick: (QuickActionType) -> Unit,
    onReorderQuickAction: (QuickActionType, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    unreadSummary: UnreadSummary = UnreadSummary(),
    onClearCategory: (NotificationCategory) -> Unit = {},
    onOpenApp: (String) -> Unit = {},
    glassModeEnabled: Boolean = false,
    glassIntensity: Float = 0.65f,
    acrylicBlurIntensity: Float = 0.60f,
    performanceMode: Boolean = false
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
        modifier = modifier
    ) {
        val context = LocalContext.current
        val accent = Color(accentColorHex)
        val isWin11 = LocalIsWindows11.current
        val windowsStatusBarHeight = rememberWindowsStatusBarHeight()
        var expandedQuickActions by remember { mutableStateOf(true) }
        var editingQuickActions by remember { mutableStateOf(false) }
        var selectedFilter by remember { mutableStateOf<NotificationCategory?>(null) }

        val effectiveSummary = remember(unreadSummary, notificationGroups) {
            if (unreadSummary.total > 0 || notificationGroups.isEmpty()) {
                unreadSummary
            } else {
                com.example.domain.engine.UnreadNotificationClassifier.computeUnreadSummary(notificationGroups)
            }
        }

        val displayedGroups = remember(notificationGroups, selectedFilter) {
            val filter = selectedFilter ?: return@remember notificationGroups
            notificationGroups.mapNotNull { group ->
                val filteredRows = group.notifications.filter { it.category == filter }
                if (filteredRows.isEmpty()) {
                    null
                } else {
                    val hasOnlyFilter = filteredRows.size == group.notifications.size
                    val count = if (hasOnlyFilter) {
                        group.unreadCount
                    } else {
                        filteredRows.sumOf { it.unreadCount.coerceAtLeast(1) }
                    }
                    group.copy(notifications = filteredRows, unreadCount = count)
                }
            }
        }

        val useWin11Acrylic = isWin11 && !performanceMode && acrylicBlurIntensity > 0.01f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        useWin11Acrylic -> Modifier.background(
                            MetroWin11Style.acrylicPanelBrush(
                                baseColor = Color(0xFF141821),
                                intensity = if (glassModeEnabled) maxOf(glassIntensity, acrylicBlurIntensity) else acrylicBlurIntensity
                            )
                        )
                        glassModeEnabled -> Modifier.background(
                            MetroGlassStyle.glassSheetBackground(
                                baseColor = Color(0xFF0E1117),
                                intensity = glassIntensity
                            )
                        )
                        isWin11 -> Modifier.background(Color(0xEE1B1F27))
                        else -> Modifier.background(Color(0xF50B0B0B))
                    }
                )
                .metroTopBarPadding(
                    useWindowsStatusBar = useWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
                .testTag("action_center_overlay")
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date()),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Light,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (effectiveSummary.total > 0) {
                                stringResource(R.string.action_center_unread_count, effectiveSummary.total)
                            } else {
                                stringResource(R.string.action_center_title)
                            },
                            color = if (effectiveSummary.total > 0) accent else Color.White.copy(alpha = 0.65f),
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = if (effectiveSummary.total > 0) FontWeight.SemiBold else FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            modifier = Modifier.testTag("action_center_unread_total")
                        )
                    }
                }

                if (displayedGroups.isNotEmpty()) {
                    val activeFilter = selectedFilter
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                if (activeFilter == null) onClearAll() else onClearCategory(activeFilter)
                            }
                            .padding(horizontal = 10.dp)
                            .testTag("action_center_clear_all"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeFilter == null) {
                                stringResource(R.string.clear_all)
                            } else {
                                stringResource(R.string.action_center_clear_category)
                            },
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Live unread category summary & interactive filter strip
            if (isNotificationAccessEnabled) {
                UnreadSummaryFilterStrip(
                    summary = effectiveSummary,
                    selectedFilter = selectedFilter,
                    accent = accent,
                    isWin11 = isWin11,
                    glassModeEnabled = glassModeEnabled,
                    useWin11Acrylic = useWin11Acrylic,
                    acrylicBlurIntensity = acrylicBlurIntensity,
                    onSelectFilter = { selectedFilter = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                )
            }

            // Grouped Notifications List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }

                if (!isNotificationAccessEnabled) {
                    item {
                        val noticeShape = MetroWin11Style.cardShape(isWin11)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    when {
                                        useWin11Acrylic -> MetroWin11Style.acrylicCardColor(Color(0xFF262B36), acrylicBlurIntensity)
                                        isWin11 -> Color(0xFF262B36)
                                        else -> Color(0xFF1A1A1A)
                                    },
                                    noticeShape
                                )
                                .border(1.dp, accent, noticeShape)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Notification Access Disabled",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Grant optional Notification Access to view live unread counts for messages, missed calls, and app notifications here and on Start tiles.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .background(accent, MetroWin11Style.controlShape(isWin11))
                                    .clickable {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 14.dp)
                                    .testTag("enable_notification_access_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Enable Notification Access", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                } else if (displayedGroups.isEmpty()) {
                    item {
                        val emptyText = when (selectedFilter) {
                            null -> stringResource(R.string.no_notifications)
                            NotificationCategory.MESSAGE -> stringResource(R.string.action_center_empty_messages)
                            NotificationCategory.MISSED_CALL -> stringResource(R.string.action_center_empty_missed_calls)
                            NotificationCategory.APP -> stringResource(R.string.action_center_empty_apps)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = categoryIcon(selectedFilter),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.30f),
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = emptyText,
                                    color = Color.White.copy(alpha = 0.58f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Light
                                )
                            }
                        }
                    }
                } else {
                    items(displayedGroups, key = { it.packageName }) { group ->
                        val groupCategory = group.primaryCategory
                        val groupAccent = categoryColor(groupCategory, accent)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = group.appName.uppercase(Locale.getDefault()),
                                        color = groupAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (groupCategory != NotificationCategory.APP) {
                                        val tagShape = if (isWin11) RoundedCornerShape(4.dp) else RectangleShape
                                        Text(
                                            text = categoryShortLabel(groupCategory),
                                            color = groupAccent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .background(groupAccent.copy(alpha = 0.16f), tagShape)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (group.unreadCount > 0) {
                                    val badgeShape = if (isWin11) RoundedCornerShape(999.dp) else RectangleShape
                                    Box(
                                        modifier = Modifier
                                            .background(groupAccent.copy(alpha = if (groupCategory == NotificationCategory.APP) 0.22f else 0.90f), badgeShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                            .testTag("action_center_group_badge_${group.packageName}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = formatBadgeCount(group.unreadCount),
                                            color = Color.White,
                                            style = TextStyle(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                }
                            }
                            group.notifications.forEach { notif ->
                                SwipeableNotificationRow(
                                    notif = notif,
                                    accent = accent,
                                    isWin11 = isWin11,
                                    useWin11Acrylic = useWin11Acrylic,
                                    acrylicBlurIntensity = acrylicBlurIntensity,
                                    onClick = { onOpenApp(notif.packageName) },
                                    onDismiss = { onDismissNotification(notif.key) }
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            // Quick Actions toolbar: Expand/Collapse + Edit order
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { expandedQuickActions = !expandedQuickActions }
                        .padding(horizontal = 4.dp)
                        .testTag("quick_actions_expand_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (expandedQuickActions) stringResource(R.string.collapse) else stringResource(R.string.expand),
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { editingQuickActions = !editingQuickActions }
                        .padding(horizontal = 6.dp)
                        .testTag("quick_actions_edit_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit quick actions",
                        tint = if (editingQuickActions) accent else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (editingQuickActions) "Done editing" else "Edit",
                        color = if (editingQuickActions) accent else Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }
            }

            // Quick Actions 4-column flat grid
            val visibleActions = if (expandedQuickActions) quickActions else quickActions.take(4)
            val rows = visibleActions.chunked(4)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowItems.forEach { qa ->
                            QuickActionTile(
                                state = qa,
                                accent = accent,
                                isEditing = editingQuickActions,
                                glassModeEnabled = glassModeEnabled,
                                glassIntensity = glassIntensity,
                                useWin11Acrylic = useWin11Acrylic,
                                acrylicBlurIntensity = acrylicBlurIntensity,
                                onClick = { onQuickActionClick(qa.type) },
                                onMoveUp = { onReorderQuickAction(qa.type, true) },
                                onMoveDown = { onReorderQuickAction(qa.type, false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Bottom close grabber handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onClose)
                    .padding(vertical = 8.dp)
                    .testTag("action_center_close_handle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Close Action Center",
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun UnreadSummaryFilterStrip(
    summary: UnreadSummary,
    selectedFilter: NotificationCategory?,
    accent: Color,
    isWin11: Boolean,
    glassModeEnabled: Boolean,
    useWin11Acrylic: Boolean,
    acrylicBlurIntensity: Float,
    onSelectFilter: (NotificationCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        UnreadFilterChip(
            label = stringResource(R.string.action_center_filter_all),
            count = summary.total,
            icon = Icons.Default.Notifications,
            isSelected = selectedFilter == null,
            tintColor = accent,
            isWin11 = isWin11,
            glassModeEnabled = glassModeEnabled,
            useWin11Acrylic = useWin11Acrylic,
            acrylicBlurIntensity = acrylicBlurIntensity,
            testTag = "action_center_filter_all",
            onClick = { onSelectFilter(null) },
            modifier = Modifier.weight(1f)
        )
        UnreadFilterChip(
            label = stringResource(R.string.action_center_filter_messages),
            count = summary.messages,
            icon = Icons.AutoMirrored.Filled.Message,
            isSelected = selectedFilter == NotificationCategory.MESSAGE,
            tintColor = accent,
            isWin11 = isWin11,
            glassModeEnabled = glassModeEnabled,
            useWin11Acrylic = useWin11Acrylic,
            acrylicBlurIntensity = acrylicBlurIntensity,
            testTag = "action_center_filter_messages",
            onClick = {
                onSelectFilter(if (selectedFilter == NotificationCategory.MESSAGE) null else NotificationCategory.MESSAGE)
            },
            modifier = Modifier.weight(1f)
        )
        UnreadFilterChip(
            label = stringResource(R.string.action_center_filter_missed_calls),
            count = summary.missedCalls,
            icon = Icons.Default.CallMissed,
            isSelected = selectedFilter == NotificationCategory.MISSED_CALL,
            tintColor = MissedCallAccent,
            isWin11 = isWin11,
            glassModeEnabled = glassModeEnabled,
            useWin11Acrylic = useWin11Acrylic,
            acrylicBlurIntensity = acrylicBlurIntensity,
            testTag = "action_center_filter_missed_calls",
            onClick = {
                onSelectFilter(if (selectedFilter == NotificationCategory.MISSED_CALL) null else NotificationCategory.MISSED_CALL)
            },
            modifier = Modifier.weight(1f)
        )
        UnreadFilterChip(
            label = stringResource(R.string.action_center_filter_apps),
            count = summary.appNotifications,
            icon = Icons.Default.NotificationsActive,
            isSelected = selectedFilter == NotificationCategory.APP,
            tintColor = Color(0xFF90A4AE),
            isWin11 = isWin11,
            glassModeEnabled = glassModeEnabled,
            useWin11Acrylic = useWin11Acrylic,
            acrylicBlurIntensity = acrylicBlurIntensity,
            testTag = "action_center_filter_apps",
            onClick = {
                onSelectFilter(if (selectedFilter == NotificationCategory.APP) null else NotificationCategory.APP)
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun UnreadFilterChip(
    label: String,
    count: Int,
    icon: ImageVector,
    isSelected: Boolean,
    tintColor: Color,
    isWin11: Boolean,
    glassModeEnabled: Boolean,
    useWin11Acrylic: Boolean,
    acrylicBlurIntensity: Float,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = MetroWin11Style.controlShape(isWin11)
    val bgColor = when {
        isSelected -> tintColor.copy(alpha = if (isWin11) 0.28f else 0.34f)
        useWin11Acrylic -> MetroWin11Style.acrylicCardColor(Color(0xFF252A35), acrylicBlurIntensity)
        glassModeEnabled -> Color.White.copy(alpha = 0.08f)
        isWin11 -> Color(0xFF252A35)
        else -> Color(0xFF181818)
    }
    val borderColor = when {
        isSelected -> tintColor
        count > 0 && tintColor == MissedCallAccent -> MissedCallAccent.copy(alpha = 0.55f)
        isWin11 -> Color.White.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val cd = stringResource(R.string.action_center_filter_cd, label, count)

    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .background(bgColor, shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = cd
                selected = isSelected
            }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    isSelected -> Color.White
                    count > 0 -> tintColor
                    else -> Color.White.copy(alpha = 0.50f)
                },
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (count > 99) "99+" else count.toString(),
                color = if (count > 0 || isSelected) Color.White else Color.White.copy(alpha = 0.52f),
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.68f),
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SwipeableNotificationRow(
    notif: ActionCenterNotification,
    accent: Color,
    isWin11: Boolean,
    useWin11Acrylic: Boolean,
    acrylicBlurIntensity: Float,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    var dragOffsetX by remember(notif.key) { mutableFloatStateOf(0f) }
    val cardShape = MetroWin11Style.cardShape(isWin11)
    val catColor = categoryColor(notif.category, accent)
    val openCd = stringResource(R.string.action_center_open_app_cd, notif.appName)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    if (notif.isClearable) dragOffsetX += delta
                },
                onDragStopped = {
                    if (notif.isClearable && abs(dragOffsetX) > 160f) {
                        onDismiss()
                    } else {
                        dragOffsetX = 0f
                    }
                }
            )
            .background(
                color = when {
                    useWin11Acrylic -> MetroWin11Style.acrylicCardColor(Color(0xFF262B36), acrylicBlurIntensity)
                    isWin11 -> Color(0xFF262B36)
                    else -> Color(0xFF1E1E1E)
                },
                shape = cardShape
            )
            .then(
                when {
                    notif.category == NotificationCategory.MISSED_CALL -> Modifier.border(
                        1.dp,
                        MissedCallAccent.copy(alpha = 0.42f),
                        cardShape
                    )
                    isWin11 -> Modifier.border(
                        1.dp,
                        Color.White.copy(alpha = 0.08f),
                        cardShape
                    )
                    else -> Modifier
                }
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = openCd }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val iconBoxShape = if (isWin11) RoundedCornerShape(8.dp) else RectangleShape
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(28.dp)
                .background(catColor.copy(alpha = 0.18f), iconBoxShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon(notif.category),
                contentDescription = categoryShortLabel(notif.category),
                tint = catColor,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = notif.title.ifBlank { notif.appName },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (notif.unreadCount > 1) {
                        val chipShape = if (isWin11) RoundedCornerShape(999.dp) else RectangleShape
                        Text(
                            text = formatBadgeCount(notif.unreadCount),
                            color = Color.White,
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            modifier = Modifier
                                .background(catColor.copy(alpha = 0.85f), chipShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(notif.postTimeMillis)),
                        color = Color.White.copy(alpha = 0.55f),
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
            if (notif.text.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = notif.text,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun categoryIcon(category: NotificationCategory?): ImageVector = when (category) {
    null -> Icons.Default.Notifications
    NotificationCategory.MESSAGE -> Icons.AutoMirrored.Filled.Message
    NotificationCategory.MISSED_CALL -> Icons.Default.CallMissed
    NotificationCategory.APP -> Icons.Default.NotificationsActive
}

private fun categoryColor(category: NotificationCategory, accent: Color): Color = when (category) {
    NotificationCategory.MISSED_CALL -> MissedCallAccent
    NotificationCategory.MESSAGE -> accent
    NotificationCategory.APP -> Color.White.copy(alpha = 0.82f)
}

@Composable
private fun categoryShortLabel(category: NotificationCategory): String = when (category) {
    NotificationCategory.MESSAGE -> stringResource(R.string.action_center_category_message)
    NotificationCategory.MISSED_CALL -> stringResource(R.string.action_center_category_missed_call)
    NotificationCategory.APP -> stringResource(R.string.action_center_category_app)
}

@Composable
private fun QuickActionTile(
    state: QuickActionState,
    accent: Color,
    isEditing: Boolean,
    glassModeEnabled: Boolean,
    glassIntensity: Float,
    useWin11Acrylic: Boolean,
    acrylicBlurIntensity: Float,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWin11 = LocalIsWindows11.current
    val qaShape = MetroWin11Style.controlShape(isWin11)
    val bg = when {
        glassModeEnabled && state.isActive -> accent.copy(alpha = 0.56f)
        glassModeEnabled -> Color.White.copy(alpha = 0.12f)
        state.isActive -> accent
        useWin11Acrylic -> MetroWin11Style.acrylicCardColor(Color(0xFF2B303C), acrylicBlurIntensity)
        isWin11 -> Color(0xFF2B303C)
        else -> Color(0xFF262626)
    }
    Box(
        modifier = modifier
            .height(64.dp)
            .background(bg, qaShape)
            .then(
                when {
                    isEditing -> Modifier.border(1.dp, Color.White, qaShape)
                    glassModeEnabled -> Modifier.metroGlassBorder(intensity = glassIntensity, width = 1.dp, shape = qaShape)
                    isWin11 -> Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), qaShape)
                    else -> Modifier
                }
            )
            .clickable(enabled = !isEditing, onClick = onClick)
            .padding(6.dp)
            .testTag("quick_action_${state.type.name.lowercase()}")
    ) {
        if (isEditing) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = Color.White, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = onMoveDown, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        } else {
            Icon(
                imageVector = quickActionIcon(state.type),
                contentDescription = state.label,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(20.dp)
            )
        }

        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = state.label,
                color = Color.White,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!state.subtitle.isNullOrBlank()) {
                Text(
                    text = state.subtitle,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }
        }
    }
}

private fun quickActionIcon(type: QuickActionType): ImageVector = when (type) {
    QuickActionType.WIFI -> Icons.Default.Wifi
    QuickActionType.BLUETOOTH -> Icons.Default.Bluetooth
    QuickActionType.FLASHLIGHT -> Icons.Default.FlashlightOn
    QuickActionType.AIRPLANE -> Icons.Default.AirplanemodeActive
    QuickActionType.ROTATION_LOCK -> Icons.Default.ScreenLockRotation
    QuickActionType.LOCATION -> Icons.Default.LocationOn
    QuickActionType.DO_NOT_DISTURB -> Icons.Default.DoNotDisturb
    QuickActionType.BRIGHTNESS -> Icons.Default.Brightness6
    QuickActionType.HOTSPOT -> Icons.Default.WifiTethering
    QuickActionType.SETTINGS -> Icons.Default.Settings
}
