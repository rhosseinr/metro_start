package com.example.ui.components

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.widget.MetroWidgetHost
import com.example.widget.WidgetAppGroup
import com.example.widget.WidgetProviderItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen Windows 10 Mobile styled Android AppWidget picker overlay.
 */
@Composable
fun WidgetPickerOverlay(
    widgetHost: MetroWidgetHost,
    accentColorHex: Long,
    useWindowsStatusBar: Boolean,
    onSelectWidget: (WidgetProviderItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(accentColorHex)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White
    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()

    var query by remember { mutableStateOf("") }
    var refreshKey by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var allGroups by remember { mutableStateOf<List<WidgetAppGroup>>(emptyList()) }

    LaunchedEffect(refreshKey) {
        isLoading = true
        allGroups = widgetHost.loadGroupedProviders()
        isLoading = false
    }

    val filteredGroups = remember(allGroups, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            allGroups
        } else {
            allGroups.mapNotNull { group ->
                val appMatches = group.appLabel.lowercase().contains(q) ||
                    group.packageName.lowercase().contains(q)
                val matchedWidgets = if (appMatches) {
                    group.widgets
                } else {
                    group.widgets.filter { w ->
                        w.widgetLabel.lowercase().contains(q) ||
                            w.description?.lowercase()?.contains(q) == true
                    }
                }
                if (matchedWidgets.isEmpty()) null else group.copy(widgets = matchedWidgets)
            }
        }
    }

    BackHandler(onBack = onClose)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("widget_picker_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .metroTopBarPadding(
                    useWindowsStatusBar = useWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
                .imePadding()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("widget_picker_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.folder_collapse_action),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.widget_picker_title).uppercase(),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = stringResource(R.string.add_widget),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Light
                    )
                }
                IconButton(
                    onClick = { refreshKey++ },
                    modifier = Modifier.testTag("widget_picker_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh widgets",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Search input + subtitle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.widget_picker_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.5.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(MaterialTheme.colorScheme.background, RectangleShape)
                        .border(
                            1.5.dp,
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            RectangleShape
                        )
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.widget_picker_search_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.5.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 14.5.sp
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("widget_picker_search_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.testTag("widget_picker_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear_search),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = accent, strokeWidth = 2.dp)
                            Text(
                                text = stringResource(R.string.widget_picker_loading),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                filteredGroups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Widgets,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (query.isBlank()) {
                                    stringResource(R.string.widget_picker_empty_title)
                                } else {
                                    stringResource(R.string.widget_picker_no_results, query)
                                },
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (query.isBlank()) {
                                    stringResource(R.string.widget_picker_empty_desc)
                                } else {
                                    stringResource(R.string.search_empty_hint)
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("widget_picker_list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        filteredGroups.forEach { group ->
                            item(key = "header_${group.packageName}") {
                                WidgetAppGroupHeader(
                                    group = group,
                                    widgetHost = widgetHost,
                                    accent = accent
                                )
                            }
                            items(
                                items = group.widgets,
                                key = { it.providerKey }
                            ) { providerItem ->
                                WidgetProviderCard(
                                    item = providerItem,
                                    widgetHost = widgetHost,
                                    accent = accent,
                                    onAccent = onAccent,
                                    onSelect = { onSelectWidget(providerItem) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetAppGroupHeader(
    group: WidgetAppGroup,
    widgetHost: MetroWidgetHost,
    accent: Color
) {
    val appIcon by rememberDrawableBitmap(group.packageName) {
        widgetHost.loadAppIconDrawable(group.packageName)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (appIcon != null) {
            Image(
                bitmap = appIcon!!,
                contentDescription = group.appLabel,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Widgets,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = group.appLabel,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.widget_picker_count, group.widgets.size),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp
        )
    }
}

@Composable
private fun WidgetProviderCard(
    item: WidgetProviderItem,
    widgetHost: MetroWidgetHost,
    accent: Color,
    onAccent: Color,
    onSelect: () -> Unit
) {
    val previewBitmap by rememberDrawableBitmap(item.providerKey, maxSizePx = 320) {
        widgetHost.loadPreviewDrawable(item.info)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
            .clickable(onClick = onSelect)
            .padding(12.dp)
            .testTag("widget_provider_${item.providerKey}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Preview banner area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f), RectangleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RectangleShape)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap!!,
                    contentDescription = item.widgetLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Widgets,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        // Metadata + Add action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.widgetLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.description.isNullOrBlank()) {
                    Text(
                        text = item.description,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.widget_picker_size_label,
                            item.cellWidthLabel,
                            item.cellHeightLabel
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            R.string.widget_picker_default_tile_label,
                            item.suggestedSize.displayName
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                    if (item.requiresConfiguration) {
                        Text(
                            text = stringResource(R.string.widget_picker_setup_badge),
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .background(accent, RectangleShape)
                    .clickable(onClick = onSelect)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.widget_picker_add_button),
                    color = onAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun rememberDrawableBitmap(
    key: String,
    maxSizePx: Int = 96,
    loader: () -> Drawable?
): androidx.compose.runtime.State<ImageBitmap?> {
    return produceState<ImageBitmap?>(initialValue = null, key1 = key) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = loader() ?: return@withContext null
                val rawW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
                val rawH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
                val scale = minOf(
                    1f,
                    maxSizePx.toFloat() / maxOf(rawW, rawH).toFloat()
                )
                val targetW = (rawW * scale).toInt().coerceAtLeast(1)
                val targetH = (rawH * scale).toInt().coerceAtLeast(1)
                drawable.toBitmap(width = targetW, height = targetH).asImageBitmap()
            }.getOrNull()
        }
    }
}

/**
 * Flat Windows 10 Mobile quick-actions menu shown when long-pressing empty space on Start.
 */
@Composable
fun StartScreenQuickMenuDialog(
    accentColorHex: Long,
    onAddWidget: () -> Unit,
    onPinWebsite: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = Color(accentColorHex)
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                .border(1.dp, accent, RectangleShape)
                .clickable(enabled = false) {}
                .padding(vertical = 12.dp)
                .testTag("start_quick_menu")
        ) {
            Text(
                text = stringResource(R.string.start_menu_title),
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            StartMenuRow(
                icon = Icons.Outlined.Widgets,
                title = stringResource(R.string.start_menu_add_widget),
                subtitle = stringResource(R.string.start_menu_add_widget_desc),
                accent = accent,
                testTag = "start_menu_add_widget",
                onClick = {
                    onDismiss()
                    onAddWidget()
                }
            )
            StartMenuRow(
                icon = Icons.Outlined.Link,
                title = stringResource(R.string.start_menu_pin_website),
                subtitle = stringResource(R.string.start_menu_pin_website_desc),
                accent = accent,
                testTag = "start_menu_pin_website",
                onClick = {
                    onDismiss()
                    onPinWebsite()
                }
            )
            StartMenuRow(
                icon = Icons.Outlined.Settings,
                title = stringResource(R.string.start_menu_settings),
                subtitle = stringResource(R.string.start_menu_settings_desc),
                accent = accent,
                testTag = "start_menu_open_settings",
                onClick = {
                    onDismiss()
                    onOpenSettings()
                }
            )
        }
    }
}

@Composable
private fun StartMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}
