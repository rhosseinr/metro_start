package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.MonochromeIconStyle
import kotlin.math.round

/**
 * Personalization -> Icons & icon packs settings page.
 * All visual previews are rendered by the shared [PersonalizationLivePreview] header.
 */
@Composable
fun IconPacksAndMonochromeSection(
    settings: LauncherSettings,
    accent: Color,
    installedIconPacks: List<IconPackInfo>,
    iconCache: TileIconCache?,
    onRefreshIconPacks: () -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Monochrome Windows glyph controls
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MetroToggleRow(
                title = stringResource(R.string.monochrome_icons_title),
                subtitle = stringResource(R.string.monochrome_icons_subtitle),
                checked = settings.monochromeIcons,
                onCheckedChange = { enabled -> onUpdateSettings { it.copy(monochromeIcons = enabled) } },
                testTag = "setting_monochrome_icons"
            )

        if (settings.monochromeIcons) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.monochrome_style_title),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MonochromeIconStyle.entries.forEach { style ->
                        val selected = settings.monochromeIconStyle == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .background(
                                    if (selected) accent else MaterialTheme.colorScheme.surfaceVariant,
                                    RectangleShape
                                )
                                .border(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outline,
                                    RectangleShape
                                )
                                .clickable {
                                    onUpdateSettings { it.copy(monochromeIconStyle = style) }
                                }
                                .padding(horizontal = 6.dp, vertical = 12.dp)
                                .testTag("setting_mono_style_${style.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.displayName,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    text = settings.monochromeIconStyle.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                Spacer(Modifier.height(2.dp))
                Column {
                    Text(
                        text = stringResource(
                            R.string.monochrome_contrast_label,
                            (settings.monochromeContrast * 100).toInt()
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    Slider(
                        value = settings.monochromeContrast,
                        onValueChange = { value ->
                            onUpdateSettings { it.copy(monochromeContrast = value) }
                        },
                        valueRange = 0.5f..1.5f,
                        modifier = Modifier.testTag("setting_monochrome_contrast")
                    )
                }

                if (!settings.iconPackPackage.isNullOrBlank()) {
                    MetroToggleRow(
                        title = stringResource(R.string.monochrome_apply_pack_title),
                        subtitle = stringResource(R.string.monochrome_apply_pack_subtitle),
                        checked = settings.monochromeApplyToIconPack,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(monochromeApplyToIconPack = enabled) }
                        },
                        testTag = "setting_monochrome_apply_pack"
                    )
                }
            }
        }
        }

        // Installed icon packs section
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.icon_pack_section_title),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.icon_pack_section_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            IconButton(
                onClick = onRefreshIconPacks,
                modifier = Modifier.testTag("icon_packs_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.icon_pack_refresh_cd),
                    tint = accent
                )
            }
        }

        val systemSelected = settings.iconPackPackage.isNullOrBlank()
        IconPackOptionRow(
            label = stringResource(R.string.icon_pack_system_default),
            subtitle = stringResource(R.string.icon_pack_system_default_desc),
            selected = systemSelected,
            accent = accent,
            iconBitmap = null,
            fallbackIcon = Icons.Default.Apps,
            onClick = { onSelectIconPack(null) },
            testTag = "icon_pack_option_default"
        )

        if (installedIconPacks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                    .padding(14.dp)
                    .testTag("icon_packs_empty_state"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesomeMosaic,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.icon_pack_empty_title),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = stringResource(R.string.icon_pack_empty_desc),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        } else {
            installedIconPacks.forEach { pack ->
                var packBmp by remember(pack.packageName, iconCache) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(pack.packageName, iconCache) {
                    if (iconCache != null) {
                        packBmp = iconCache.getPackIconBitmap(pack.packageName, 96)
                    }
                }
                IconPackOptionRow(
                    label = pack.label,
                    subtitle = pack.packageName,
                    selected = settings.iconPackPackage == pack.packageName,
                    accent = accent,
                    iconBitmap = packBmp,
                    fallbackIcon = Icons.Outlined.AutoAwesomeMosaic,
                    onClick = { onSelectIconPack(pack.packageName) },
                    testTag = "icon_pack_option_${pack.packageName}"
                )
            }
        }
        }
    }
}

/**
 * Personalization -> Icon sizes settings page.
 * Controls per-tile-size icon scale factors while reflecting live inside [PersonalizationLivePreview].
 */
@Composable
fun IconSizesSection(
    settings: LauncherSettings,
    accent: Color,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.icon_size_section_title),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.icon_size_section_subtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        IconSizeSliderRow(
            label = stringResource(R.string.icon_size_small_label, (settings.smallTileIconScale * 100).toInt()),
            value = settings.smallTileIconScale,
            onValueChange = { v -> onUpdateSettings { it.copy(smallTileIconScale = v) } },
            testTag = "setting_icon_size_small"
        )
        IconSizeSliderRow(
            label = stringResource(R.string.icon_size_medium_label, (settings.mediumTileIconScale * 100).toInt()),
            value = settings.mediumTileIconScale,
            onValueChange = { v -> onUpdateSettings { it.copy(mediumTileIconScale = v) } },
            testTag = "setting_icon_size_medium"
        )
        IconSizeSliderRow(
            label = stringResource(R.string.icon_size_wide_label, (settings.wideTileIconScale * 100).toInt()),
            value = settings.wideTileIconScale,
            onValueChange = { v -> onUpdateSettings { it.copy(wideTileIconScale = v) } },
            testTag = "setting_icon_size_wide"
        )
        IconSizeSliderRow(
            label = stringResource(R.string.icon_size_large_label, (settings.largeTileIconScale * 100).toInt()),
            value = settings.largeTileIconScale,
            onValueChange = { v -> onUpdateSettings { it.copy(largeTileIconScale = v) } },
            testTag = "setting_icon_size_large"
        )

        Spacer(Modifier.height(4.dp))

        MetroFlatButton(
            label = stringResource(R.string.icon_size_reset),
            accent = accent,
            onClick = {
                onUpdateSettings {
                    it.copy(
                        smallTileIconScale = 1.0f,
                        mediumTileIconScale = 1.0f,
                        wideTileIconScale = 1.0f,
                        largeTileIconScale = 1.0f
                    )
                }
            },
            testTag = "setting_icon_size_reset"
        )
    }
}

@Composable
private fun IconPackOptionRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    iconBitmap: Bitmap?,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(
                if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                RectangleShape
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                shape = RectangleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(if (iconBitmap != null) Color.Transparent else accent, RectangleShape),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = label,
                    modifier = Modifier.size(38.dp)
                )
            } else {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.accent_color_selected_desc),
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun IconSizeSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
        Slider(
            value = value.coerceIn(0.6f, 1.4f),
            onValueChange = { raw ->
                val snapped = (round(raw * 20f) / 20f).coerceIn(0.6f, 1.4f)
                onValueChange(snapped)
            },
            valueRange = 0.6f..1.4f,
            modifier = Modifier.testTag(testTag)
        )
    }
}
