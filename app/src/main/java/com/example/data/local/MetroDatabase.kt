package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TileEntity::class,
        FolderEntity::class,
        LiveTileCacheEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MetroDatabase : RoomDatabase() {
    abstract fun tileDao(): TileDao
    abstract fun folderDao(): FolderDao
    abstract fun liveTileDao(): LiveTileDao
    abstract fun layoutTransactionDao(): LayoutTransactionDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN previewStyle TEXT NOT NULL DEFAULT 'GRID_2X2'")
                db.execSQL("ALTER TABLE folders ADD COLUMN previewUseChildColors INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
