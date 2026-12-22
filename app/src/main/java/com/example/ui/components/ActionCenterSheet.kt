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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DoNotDisturb
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.ActionCenterNotification
import com.example.domain.model.NotificationGroup
import com.example.domain.model.QuickActionState
import com.example.domain.model.QuickActionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Windows 10 Mobile pull-down Action Center overlay:
 * - Grouped notifications with horizontal swipe-to-dismiss & Clear All
 * - Expandable / Collapsible 4-column Quick Actions tile grid
 * - Inline Quick Actions reorder customization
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
    glassModeEnabled: Boolean = false,
    glassIntensity: Float = 0.65f
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
        modifier = modifier
    ) {
        val context = LocalContext.current
        val accent = Color(accentColorHex)
        val windowsStatusBarHeight = rememberWindowsStatusBarHeight()
        var expandedQuickActions by remember { mutableStateOf(true) }
        var editingQuickActions by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (glassModeEnabled) {
                        Modifier.background(
                            MetroGlassStyle.glassSheetBackground(
                                baseColor = Color(0xFF0E1117),
                                intensity = glassIntensity
                            )
                        )
                    } else {
                        Modifier.background(Color(0xF50B0B0B))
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date()),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Light
                    )
                    Text(
                        text = stringResource(R.string.action_center_title),
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (notificationGroups.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.clear_all),
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable(onClick = onClearAll)
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("action_center_clear_all")
                        )
                    }
                    Text(
                        text = "All settings",
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("action_center_settings")
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1A1A1A))
                                .border(1.dp, accent)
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
                                text = "Grant optional Notification Access to view live notifications here and power notification-driven Live Tiles.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .background(accent)
                                    .clickable {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("enable_notification_access_button")
                            ) {
                                Text("Enable Notification Access", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                } else if (notificationGroups.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.no_notifications),
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                    }
                } else {
                    items(notificationGroups, key = { it.packageName }) { group ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = group.appName.uppercase(Locale.getDefault()),
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                            group.notifications.forEach { notif ->
                                SwipeableNotificationRow(
                                    notif = notif,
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
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expandedQuickActions) stringResource(R.string.collapse) else stringResource(R.string.expand),
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable { expandedQuickActions = !expandedQuickActions }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("quick_actions_expand_toggle")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { editingQuickActions = !editingQuickActions }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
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
                    .clickable(onClick = onClose)
                    .padding(vertical = 10.dp)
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
private fun SwipeableNotificationRow(
    notif: ActionCenterNotification,
    onDismiss: () -> Unit
) {
    var dragOffsetX by remember(notif.key) { mutableFloatStateOf(0f) }

    Box(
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
            .background(Color(0xFF1E1E1E), RectangleShape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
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
                Text(
                    text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(notif.postTimeMillis)),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp
                )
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

@Composable
private fun QuickActionTile(
    state: QuickActionState,
    accent: Color,
    isEditing: Boolean,
    glassModeEnabled: Boolean,
    glassIntensity: Float,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        glassModeEnabled && state.isActive -> accent.copy(alpha = 0.56f)
        glassModeEnabled -> Color.White.copy(alpha = 0.12f)
        state.isActive -> accent
        else -> Color(0xFF262626)
    }
    Box(
        modifier = modifier
            .height(64.dp)
            .background(bg, RectangleShape)
            .then(
                when {
                    isEditing -> Modifier.border(1.dp, Color.White, RectangleShape)
                    glassModeEnabled -> Modifier.metroGlassBorder(intensity = glassIntensity, width = 1.dp)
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
