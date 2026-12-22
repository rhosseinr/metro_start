package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TileDao {
    @Query("SELECT * FROM tiles ORDER BY sortOrder ASC")
    fun observeAllTiles(): Flow<List<TileEntity>>

    @Query("SELECT * FROM tiles ORDER BY sortOrder ASC")
    suspend fun getAllTilesOnce(): List<TileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tiles: List<TileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tile: TileEntity)

    @Query("DELETE FROM tiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tiles WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM tiles")
    suspend fun deleteAll()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY sortOrder ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY sortOrder ASC")
    suspend fun getAllFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM folders")
    suspend fun deleteAll()
}

@Dao
interface LiveTileDao {
    @Query("SELECT * FROM live_tile_cache")
    fun observeAllPayloads(): Flow<List<LiveTileCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(payload: LiveTileCacheEntity)

    @Query("DELETE FROM live_tile_cache WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM live_tile_cache WHERE source = :source")
    suspend fun deleteBySource(source: String)
}

@Dao
interface LayoutTransactionDao {
    @Transaction
    suspend fun replaceEntireLayout(
        tileDao: TileDao,
        folderDao: FolderDao,
        folders: List<FolderEntity>,
        tiles: List<TileEntity>
    ) {
        tileDao.deleteAll()
        folderDao.deleteAll()
        if (folders.isNotEmpty()) folderDao.upsertAll(folders)
        if (tiles.isNotEmpty()) tileDao.upsertAll(tiles)
    }
}
