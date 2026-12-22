package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val size: String,
    val row: Int,
    val col: Int,
    val customColorHex: Long? = null,
    val sortOrder: Int = 0
) {
    fun toDomain(children: List<TileItem>): TileItem = TileItem(
        id = id,
        packageName = "",
        className = "",
        label = title,
        size = runCatching { TileSize.valueOf(size) }.getOrDefault(TileSize.MEDIUM),
        row = row,
        col = col,
        tileType = TileType.FOLDER,
        folderId = null,
        customColorHex = customColorHex,
        liveTileEnabled = false,
        sortOrder = sortOrder,
        folderChildren = children
    )

    companion object {
        fun fromDomain(item: TileItem): FolderEntity = FolderEntity(
            id = item.id,
            title = item.label,
            size = item.size.name,
            row = item.row,
            col = item.col,
            customColorHex = item.customColorHex,
            sortOrder = item.sortOrder
        )
    }
}
