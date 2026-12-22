package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        TileEntity::class,
        FolderEntity::class,
        LiveTileCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MetroDatabase : RoomDatabase() {
    abstract fun tileDao(): TileDao
    abstract fun folderDao(): FolderDao
    abstract fun liveTileDao(): LiveTileDao
    abstract fun layoutTransactionDao(): LayoutTransactionDao
}
