package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun grantedStatusColor(): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) Color(0xFF4CC38A) else Color(0xFF107C41)
}

@Composable
internal fun missingStatusColor(): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) Color(0xFFFFB020) else Color(0xFFBF5A00)
}

internal fun contrastOnColor(bg: Color): Color =
    if (bg.luminance() > 0.55f) Color(0xFF111111) else Color.White

private fun permissionIcon(id: AppPermissionId): ImageVector = when (id) {
    AppPermissionId.NOTIFICATIONS_POST -> Icons.Outlined.NotificationsNone
    AppPermissionId.CALENDAR -> Icons.Outlined.CalendarMonth
    AppPermissionId.CONTACTS -> Icons.Outlined.Contacts
    AppPermissionId.LOCATION -> Icons.Outlined.LocationOn
    AppPermissionId.NOTIFICATION_LISTENER -> Icons.Outlined.NotificationsActive
    AppPermissionId.ACCESSIBILITY -> Icons.Outlined.AccessibilityNew
    AppPermissionId.WRITE_SETTINGS -> Icons.Outlined.Tune
    AppPermissionId.USAGE_STATS -> Icons.Outlined.Insights
}

/**
 * Authentic Windows 10 Mobile Privacy -> App permissions layout:
 * - Seamless canvas with thin horizontal progress bar (no boxed summary card)
 * - Classic Windows 10 Pivot underline filter tabs (All / Allowed / Not allowed)
 * - Hairline-separated flat permission rows with unmistakable Allowed / Not allowed state
 * - Compact left-aligned rectangular Windows 10 command buttons
 */
@Composable
fun PermissionsSettingsSection(
    snapshot: AppPermissionsSnapshot,
    context: Context,
    accent: Color,
    onRefresh: () -> Unit,
    onRequestRuntimePermission: (AppPermissionId) -> Unit,
    onOpenIntent: (Intent) -> Unit
) {
    var activeFilter by remember { mutableStateOf(PermissionFilter.ALL) }
    val grantedColor = grantedStatusColor()
    val missingColor = missingStatusColor()
    val filteredItems = remember(snapshot, activeFilter) { snapshot.filtered(activeFilter) }

    val progressFraction by animateFloatAsState(
        targetValue = if (snapshot.totalCount == 0) 0f else snapshot.grantedCount.toFloat() / snapshot.totalCount.toFloat(),
        animationSpec = spring(),
        label = "permissionProgress"
    )
    val barColor by animateColorAsState(
        targetValue = if (snapshot.totalCount > 0 && snapshot.missingCount == 0) grantedColor else accent,
        animationSpec = spring(),
        label = "permissionProgressColor"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permissions_summary_card")
    ) {
        // Open-canvas Windows 10 Privacy header & thin progress indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${snapshot.grantedCount} of ${snapshot.totalCount} allowed",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        snapshot.totalCount == 0 -> "Checking permission status…"
                        snapshot.missingCount == 0 -> "All optional permissions are currently allowed."
                        else -> "${snapshot.missingCount} permission(s) not allowed yet. Every permission is optional."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("permissions_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh permission status",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Classic flat 3.dp Windows 10 progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RectangleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressFraction)
                    .fillMaxHeight()
                    .background(barColor, RectangleShape)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Classic Windows 10 Pivot underline filter tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            PermissionFilter.entries.forEach { filter ->
                val count = when (filter) {
                    PermissionFilter.ALL -> snapshot.totalCount
                    PermissionFilter.GRANTED -> snapshot.grantedCount
                    PermissionFilter.NOT_GRANTED -> snapshot.missingCount
                }
                val tabLabel = when (filter) {
                    PermissionFilter.ALL -> "All ($count)"
                    PermissionFilter.GRANTED -> "Allowed ($count)"
                    PermissionFilter.NOT_GRANTED -> "Not allowed ($count)"
                }
                val selected = activeFilter == filter
                val underlineColor = when {
                    !selected -> Color.Transparent
                    filter == PermissionFilter.GRANTED -> grantedColor
                    filter == PermissionFilter.NOT_GRANTED -> missingColor
                    else -> accent
                }
                Column(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { activeFilter = filter }
                        .padding(vertical = 8.dp)
                        .testTag("permissions_filter_${filter.name.lowercase()}"),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = tabLabel,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(if (selected) 36.dp else 0.dp)
                            .height(2.5.dp)
                            .background(underlineColor, RectangleShape)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        Spacer(Modifier.height(8.dp))

        if (filteredItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = when (activeFilter) {
                        PermissionFilter.GRANTED -> "No permissions allowed yet"
                        PermissionFilter.NOT_GRANTED -> "All permissions are allowed"
                        PermissionFilter.ALL -> "No permissions found"
                    },
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal
                )
                Text(
                    text = "Select the All tab above to inspect every permission.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.5.sp
                )
            }
        } else {
            val runtimeItems = filteredItems.filter { it.id.kind == PermissionKind.RUNTIME }
            val specialItems = filteredItems.filter { it.id.kind == PermissionKind.SPECIAL_ACCESS }

            if (runtimeItems.isNotEmpty()) {
                SettingsGroupHeader(title = "App permissions", accent = accent)
                runtimeItems.forEachIndexed { idx, item ->
                    Windows10PermissionRow(
                        item = item,
                        accent = accent,
                        onPrimaryAction = {
                            if (item.isGranted) {
                                onOpenIntent(PermissionStatusHelper.appDetailsSettingsIntent(context))
                            } else {
                                onRequestRuntimePermission(item.id)
                            }
                        },
                        onSecondaryAction = if (!item.isGranted) {
                            { onOpenIntent(PermissionStatusHelper.appDetailsSettingsIntent(context)) }
                        } else {
                            null
                        }
                    )
                    if (idx < runtimeItems.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
                }
            }

            if (specialItems.isNotEmpty()) {
                if (runtimeItems.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    Spacer(Modifier.height(10.dp))
                }
                SettingsGroupHeader(title = "Special system access", accent = accent)
                specialItems.forEachIndexed { idx, item ->
                    Windows10PermissionRow(
                        item = item,
                        accent = accent,
                        onPrimaryAction = {
                            onOpenIntent(PermissionStatusHelper.specialAccessIntent(context, item.id))
                        },
                        onSecondaryAction = null
                    )
                    if (idx < specialItems.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        Spacer(Modifier.height(12.dp))

        Text(
            text = "Manage in Android",
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Open MetroStart's system App Info page to review or revoke any permission directly.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(10.dp))
        Windows10CommandButton(
            label = "Open App Info",
            accent = accent,
            emphasized = false,
            onClick = { onOpenIntent(PermissionStatusHelper.appDetailsSettingsIntent(context)) },
            testTag = "setting_permission_app_info"
        )
    }
}

@Composable
private fun Windows10PermissionRow(
    item: PermissionStatusItem,
    accent: Color,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: (() -> Unit)?
) {
    val grantedColor = grantedStatusColor()
    val missingColor = missingStatusColor()
    val statusColor = if (item.isGranted) grantedColor else missingColor
    val isRuntime = item.id.kind == PermissionKind.RUNTIME

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
            .testTag("${item.id.testTag}_card"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = permissionIcon(item.id),
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.id.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                )
                InlinePermissionState(
                    granted = item.isGranted,
                    label = if (item.isGranted) "Allowed" else "Not allowed",
                    testTag = "${item.id.testTag}_status"
                )
            }

            Text(
                text = item.id.featureLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = item.id.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            if (!item.detailNote.isNullOrBlank()) {
                Text(
                    text = item.detailNote,
                    color = statusColor,
                    fontSize = 11.5.sp
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val primaryLabel = when {
                    isRuntime && !item.isGranted -> "Allow"
                    isRuntime && item.isGranted -> "Manage"
                    !item.isGranted -> "Open settings"
                    else -> "Manage access"
                }
                Windows10CommandButton(
                    label = primaryLabel,
                    accent = accent,
                    emphasized = !item.isGranted,
                    onClick = onPrimaryAction,
                    testTag = item.id.testTag
                )
                if (onSecondaryAction != null) {
                    Text(
                        text = "App info",
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onSecondaryAction)
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                            .testTag("${item.id.testTag}_system")
                    )
                }
            }
        }
    }
}

/**
 * Compact Windows 10 flat rectangular command button.
 */
@Composable
internal fun Windows10CommandButton(
    label: String,
    accent: Color,
    emphasized: Boolean,
    onClick: () -> Unit,
    testTag: String = ""
) {
    val bg = if (emphasized) accent else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (emphasized) contrastOnColor(accent) else MaterialTheme.colorScheme.onBackground
    val borderColor = if (emphasized) accent else MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .background(bg, RectangleShape)
            .border(1.5.dp, borderColor, RectangleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
internal fun InlinePermissionState(
    granted: Boolean,
    label: String = if (granted) "Allowed" else "Not allowed",
    testTag: String = ""
) {
    val color = if (granted) grantedStatusColor() else missingStatusColor()
    Row(
        modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun PermissionStatusPill(
    granted: Boolean,
    grantedLabel: String = "Allowed",
    missingLabel: String = "Not allowed",
    testTag: String = ""
) {
    InlinePermissionState(
        granted = granted,
        label = if (granted) grantedLabel else missingLabel,
        testTag = testTag
    )
}

/**
 * Clean open-canvas Windows 10 status notice (no thick card border).
 */
@Composable
internal fun PermissionStatusBanner(
    title: String,
    granted: Boolean,
    grantedMessage: String,
    missingMessage: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            InlinePermissionState(granted = granted)
        }
        Text(
            text = if (granted) grantedMessage else missingMessage,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.5.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    }
}

@Composable
internal fun SettingsGroupHeader(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        color = accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 4.dp, bottom = 4.dp)
    )
}
