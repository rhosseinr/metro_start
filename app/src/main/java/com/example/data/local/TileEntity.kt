package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType

@Entity(tableName = "tiles")
data class TileEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val className: String,
    val label: String,
    val size: String,
    val row: Int,
    val col: Int,
    val tileType: String,
    val folderId: String? = null,
    val customColorHex: Long? = null,
    val iconOverride: String? = null,
    val liveTileEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val widgetId: Int = -1,
    val shortcutId: String? = null,
    val uri: String? = null
) {
    fun toDomain(): TileItem = TileItem(
        id = id,
        packageName = packageName,
        className = className,
        label = label,
        size = runCatching { TileSize.valueOf(size) }.getOrDefault(TileSize.MEDIUM),
        row = row,
        col = col,
        tileType = runCatching { TileType.valueOf(tileType) }.getOrDefault(TileType.APP),
        folderId = folderId,
        customColorHex = customColorHex,
        iconOverride = iconOverride,
        liveTileEnabled = liveTileEnabled,
        sortOrder = sortOrder,
        widgetId = widgetId,
        shortcutId = shortcutId,
        uri = uri
    )

    companion object {
        fun fromDomain(item: TileItem): TileEntity = TileEntity(
            id = item.id,
            packageName = item.packageName,
            className = item.className,
            label = item.label,
            size = item.size.name,
            row = item.row,
            col = item.col,
            tileType = item.tileType.name,
            folderId = item.folderId,
            customColorHex = item.customColorHex,
            iconOverride = item.iconOverride,
            liveTileEnabled = item.liveTileEnabled,
            sortOrder = item.sortOrder,
            widgetId = item.widgetId,
            shortcutId = item.shortcutId,
            uri = item.uri
        )
    }
}
