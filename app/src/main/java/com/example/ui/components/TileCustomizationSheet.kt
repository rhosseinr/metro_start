package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize

/**
 * Per-tile Windows 10 Mobile customization dialog:
 * rename, per-tile custom color override, resize, live tile toggle, unpin, app info, uninstall.
 */
@Composable
fun TileCustomizationDialog(
    tile: TileItem,
    unitColumns: Int,
    accentColorHex: Long,
    onSave: (label: String, customColorHex: Long?, liveTileEnabled: Boolean) -> Unit,
    onResize: (TileSize) -> Unit,
    onUnpin: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember(tile.id) { mutableStateOf(tile.label) }
    var selectedColor by remember(tile.id) { mutableStateOf(tile.customColorHex) }
    var liveEnabled by remember(tile.id) { mutableStateOf(tile.liveTileEnabled) }
    val accent = Color(accentColorHex)

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .imePadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                .border(1.dp, accent, RectangleShape)
                .clickable(enabled = false) {}
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .testTag("tile_customization_dialog")
        ) {
            Text(
                text = "CUSTOMIZE TILE",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Tile name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tile_rename_input")
            )

            Spacer(Modifier.height(14.dp))

            // Tile Size selector
            Text("Tile size", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            val allowedSizes = if (tile.isFolder) TileSize.allowedForFolder() else TileSize.allowedForTile(unitColumns)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                allowedSizes.forEach { sz ->
                    val active = sz == tile.size
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (active) accent else MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { onResize(sz) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sz.displayName,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (!tile.isFolder) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live tile", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                        Text(
                            text = if (liveEnabled) "Shows live flips & updates" else "Static icon only",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = liveEnabled,
                        onCheckedChange = { liveEnabled = it },
                        modifier = Modifier.testTag("tile_live_toggle")
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Per-tile color override using the unified Windows 10 Mobile 48-color palette
            Text("Tile color", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            AccentColorPalettePicker(
                selectedColorHex = selectedColor,
                onSelectColor = { selectedColor = it },
                showLivePreview = false,
                showGroupFilters = true,
                compactColumns = 6,
                allowSystemAccentReset = true,
                systemAccentHex = accentColorHex,
                onResetToSystemAccent = { selectedColor = null }
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(10.dp))

            // Quick utility actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { onAppInfo(); onDismiss() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("App info", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { onUninstall(); onDismiss() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Uninstall", color = Color(0xFFE81123), fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { onUnpin(); onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Unpin", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .background(accent)
                        .clickable { onSave(label, selectedColor, liveEnabled) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("tile_customize_save")
                ) {
                    Text("Save", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
