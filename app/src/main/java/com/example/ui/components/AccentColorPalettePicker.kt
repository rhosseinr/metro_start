package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AccentColorGroup
import com.example.domain.model.WindowsAccentColor
import com.example.domain.model.WindowsAccentPalette
import java.util.Locale

/**
 * Windows 10 Mobile (Creators Update) accent color palette picker.
 *
 * Displays an optional live Metro Start & UI accent preview, active color metadata strip,
 * optional color family filters, and a flat zero-radius adaptive swatch grid covering all
 * 48 official Windows 10 Mobile accent colors.
 */
@Composable
fun AccentColorPalettePicker(
    selectedColorHex: Long?,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showLivePreview: Boolean = true,
    showGroupFilters: Boolean = true,
    showCustomColorPicker: Boolean = false,
    compactColumns: Int = 6,
    allowSystemAccentReset: Boolean = false,
    systemAccentHex: Long = WindowsAccentPalette.DEFAULT_ACCENT_HEX,
    onResetToSystemAccent: (() -> Unit)? = null,
    systemLabelOverride: String? = null
) {
    var activeGroup by remember { mutableStateOf<AccentColorGroup?>(null) }
    var showCustomEditor by remember { mutableStateOf(false) }

    val effectiveHex = selectedColorHex ?: systemAccentHex
    val selectedSwatch = remember(selectedColorHex) {
        selectedColorHex?.let { WindowsAccentPalette.findByHex(it) }
    }
    val effectiveSwatch = remember(effectiveHex) {
        WindowsAccentPalette.findByHex(effectiveHex)
    }
    val animatedAccent by animateColorAsState(
        targetValue = Color(effectiveHex),
        animationSpec = tween(durationMillis = 180),
        label = "accentPalettePreviewColor"
    )
    val visibleColors = remember(activeGroup) {
        WindowsAccentPalette.byGroup(activeGroup)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("accent_color_palette_picker"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showLivePreview) {
            MetroAccentLivePreview(
                accent = animatedAccent,
                colorName = when {
                    selectedColorHex == null && systemLabelOverride != null -> systemLabelOverride
                    effectiveSwatch != null -> effectiveSwatch.name
                    else -> stringResource(R.string.accent_color_custom)
                },
                hexString = effectiveSwatch?.hexString
                    ?: String.format(Locale.US, "#%06X", effectiveHex and 0x00FFFFFFL)
            )
        }

        // Selected color info bar + optional reset-to-system-accent button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(animatedAccent, RectangleShape)
                    .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f), RectangleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        selectedColorHex == null && systemLabelOverride != null -> systemLabelOverride
                        selectedColorHex == null && allowSystemAccentReset ->
                            stringResource(R.string.accent_color_following_system)
                        selectedSwatch != null -> selectedSwatch.name
                        else -> stringResource(R.string.accent_color_custom)
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("accent_selected_name")
                )
                val subtitleHex = String.format(Locale.US, "#%06X", effectiveHex and 0x00FFFFFFL)
                val groupSuffix = selectedSwatch?.group?.displayName?.let { " · $it" } ?: ""
                Text(
                    text = "$subtitleHex$groupSuffix",
                    color = animatedAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("accent_selected_hex")
                )
            }
            if (allowSystemAccentReset && onResetToSystemAccent != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onResetToSystemAccent)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.accent_color_use_system),
                        color = animatedAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("accent_reset_system_button")
                    )
                }
            }
        }

        // Optional flat Metro color-family filter bar
        if (showGroupFilters) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("accent_group_filter_row"),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AccentGroupFilterChip(
                    label = stringResource(R.string.accent_color_all_filter, WindowsAccentPalette.colors.size),
                    isSelected = activeGroup == null,
                    accent = animatedAccent,
                    onClick = { activeGroup = null },
                    testTag = "accent_filter_all"
                )
                AccentColorGroup.entries.forEach { group ->
                    AccentGroupFilterChip(
                        label = group.displayName,
                        isSelected = activeGroup == group,
                        accent = animatedAccent,
                        onClick = { activeGroup = group },
                        testTag = "accent_filter_${group.name.lowercase(Locale.US)}"
                    )
                }
            }
        }

        // Sharp, zero-radius Windows 10 Mobile swatch matrix (6 columns on phones, 8 on tablets)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columnCount = when {
                maxWidth >= 520.dp -> 8
                else -> compactColumns.coerceIn(4, 8)
            }
            val rows = remember(visibleColors, columnCount) {
                visibleColors.chunked(columnCount)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accent_swatch_grid"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowColors.forEach { colorOption ->
                            val isSelected = selectedColorHex == colorOption.argbHex
                            MetroAccentSwatch(
                                option = colorOption,
                                isSelected = isSelected,
                                onClick = { onSelectColor(colorOption.argbHex) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val emptySlots = columnCount - rowColors.size
                        repeat(emptySlots) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Optional expandable Custom Hex / RGB color editor
        if (showCustomColorPicker) {
            CustomColorEditorSection(
                currentHex = effectiveHex,
                accent = animatedAccent,
                expanded = showCustomEditor,
                onToggleExpanded = { showCustomEditor = !showCustomEditor },
                onApplyColor = onSelectColor
            )
        }
    }
}

@Composable
private fun CustomColorEditorSection(
    currentHex: Long,
    accent: Color,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onApplyColor: (Long) -> Unit
) {
    var red by remember { mutableFloatStateOf(((currentHex shr 16) and 0xFF).toFloat()) }
    var green by remember { mutableFloatStateOf(((currentHex shr 8) and 0xFF).toFloat()) }
    var blue by remember { mutableFloatStateOf((currentHex and 0xFF).toFloat()) }
    var hexText by remember {
        mutableStateOf(String.format(Locale.US, "#%06X", currentHex and 0x00FFFFFFL))
    }

    LaunchedEffect(currentHex, expanded) {
        if (expanded) {
            red = ((currentHex shr 16) and 0xFF).toFloat()
            green = ((currentHex shr 8) and 0xFF).toFloat()
            blue = (currentHex and 0xFF).toFloat()
            hexText = String.format(Locale.US, "#%06X", currentHex and 0x00FFFFFFL)
        }
    }

    val draftHex = (0xFFL shl 24) or
        (red.toInt().coerceIn(0, 255).toLong() shl 16) or
        (green.toInt().coerceIn(0, 255).toLong() shl 8) or
        blue.toInt().coerceIn(0, 255).toLong()
    val draftColor = Color(draftHex)
    val applyTextColor = if (draftColor.luminance() > 0.55f) Color.Black else Color.White

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                .border(
                    width = 1.dp,
                    color = if (expanded) accent else MaterialTheme.colorScheme.outline,
                    shape = RectangleShape
                )
                .clickable(role = Role.Button, onClick = onToggleExpanded)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("accent_custom_picker_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Colorize,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.accent_color_custom_picker_toggle),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(draftColor, RectangleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                    .border(1.dp, accent.copy(alpha = 0.65f), RectangleShape)
                    .padding(12.dp)
                    .testTag("accent_custom_picker_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(draftColor, RectangleShape)
                            .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f), RectangleShape)
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase(Locale.US).take(7)
                            hexText = cleaned
                            val digits = cleaned.removePrefix("#")
                            if (digits.length == 6 && digits.all { it in '0'..'9' || it in 'A'..'F' }) {
                                val parsed = digits.toLong(16)
                                red = ((parsed shr 16) and 0xFF).toFloat()
                                green = ((parsed shr 8) and 0xFF).toFloat()
                                blue = (parsed and 0xFF).toFloat()
                            }
                        },
                        label = { Text(stringResource(R.string.accent_color_hex_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("accent_custom_hex_input")
                    )
                }

                RgbChannelSlider(
                    label = "R",
                    value = red,
                    channelColor = Color(0xFFE81123),
                    onValueChange = {
                        red = it
                        val h = (0xFFL shl 24) or
                            (red.toInt().coerceIn(0, 255).toLong() shl 16) or
                            (green.toInt().coerceIn(0, 255).toLong() shl 8) or
                            blue.toInt().coerceIn(0, 255).toLong()
                        hexText = String.format(Locale.US, "#%06X", h and 0x00FFFFFFL)
                    }
                )
                RgbChannelSlider(
                    label = "G",
                    value = green,
                    channelColor = Color(0xFF10893E),
                    onValueChange = {
                        green = it
                        val h = (0xFFL shl 24) or
                            (red.toInt().coerceIn(0, 255).toLong() shl 16) or
                            (green.toInt().coerceIn(0, 255).toLong() shl 8) or
                            blue.toInt().coerceIn(0, 255).toLong()
                        hexText = String.format(Locale.US, "#%06X", h and 0x00FFFFFFL)
                    }
                )
                RgbChannelSlider(
                    label = "B",
                    value = blue,
                    channelColor = Color(0xFF0078D7),
                    onValueChange = {
                        blue = it
                        val h = (0xFFL shl 24) or
                            (red.toInt().coerceIn(0, 255).toLong() shl 16) or
                            (green.toInt().coerceIn(0, 255).toLong() shl 8) or
                            blue.toInt().coerceIn(0, 255).toLong()
                        hexText = String.format(Locale.US, "#%06X", h and 0x00FFFFFFL)
                    }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(draftColor, RectangleShape)
                        .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f), RectangleShape)
                        .clickable(role = Role.Button) { onApplyColor(draftHex) }
                        .testTag("accent_custom_apply_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.accent_color_apply),
                        color = applyTextColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun RgbChannelSlider(
    label: String,
    value: Float,
    channelColor: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = channelColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(16.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = channelColor,
                activeTrackColor = channelColor
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toInt().toString(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.width(30.dp)
        )
    }
}

@Composable
private fun MetroAccentSwatch(
    option: WindowsAccentColor,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedSuffix = stringResource(R.string.accent_color_selected_desc)
    val swatchDescription = if (isSelected) {
        "${option.name}, ${option.hexString}, $selectedSuffix"
    } else {
        "${option.name}, ${option.hexString}"
    }
    val frameColor = MaterialTheme.colorScheme.onBackground
    val checkTint = if (option.prefersDarkContent) Color.Black else Color.White

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .heightIn(min = 48.dp)
            .semantics {
                selected = isSelected
                contentDescription = swatchDescription
            }
            .then(
                if (isSelected) {
                    Modifier
                        .border(2.dp, frameColor, RectangleShape)
                        .padding(3.dp)
                } else {
                    Modifier
                }
            )
            .background(Color(option.argbHex), RectangleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag("accent_swatch_${option.id}"),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = checkTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AccentGroupFilterChip(
    label: String,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .background(
                color = if (isSelected) accent else MaterialTheme.colorScheme.surfaceVariant,
                shape = RectangleShape
            )
            .border(
                width = 1.dp,
                color = if (isSelected) accent else MaterialTheme.colorScheme.outline,
                shape = RectangleShape
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected) {
                if (accent.luminance() > 0.55f) Color.Black else Color.White
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/**
 * Miniature flat Windows 10 Mobile preview card showing how the selected accent color
 * transforms Start tiles, Quick Actions, and Settings headers in real time.
 */
@Composable
private fun MetroAccentLivePreview(
    accent: Color,
    colorName: String,
    hexString: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
            .padding(12.dp)
            .testTag("accent_live_preview"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.accent_color_preview_label),
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = "$colorName · $hexString",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Miniature Medium Tile (Mail)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(accent, RectangleShape)
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Email,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.Center)
                )
                Text(
                    text = "Mail",
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
                Text(
                    text = "3",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }

            // Miniature Wide Live Tile (Calendar)
            Box(
                modifier = Modifier
                    .weight(1.8f)
                    .fillMaxHeight()
                    .background(accent.copy(alpha = 0.88f), RectangleShape)
                    .padding(8.dp)
            ) {
                Column(modifier = Modifier.align(Alignment.TopStart)) {
                    Text(
                        text = "Creators Update",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Live tile accent preview",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Calendar",
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }

            // Two Miniature Small Tiles stacked (Phone + Camera / Quick Action)
            Column(
                modifier = Modifier
                    .weight(0.7f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(accent, RectangleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(accent, RectangleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(accent, RectangleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
