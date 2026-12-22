package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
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
    compactColumns: Int = 6,
    allowSystemAccentReset: Boolean = false,
    systemAccentHex: Long = WindowsAccentPalette.DEFAULT_ACCENT_HEX,
    onResetToSystemAccent: (() -> Unit)? = null
) {
    var activeGroup by remember { mutableStateOf<AccentColorGroup?>(null) }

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
                colorName = effectiveSwatch?.name
                    ?: stringResource(R.string.accent_color_custom),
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
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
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
