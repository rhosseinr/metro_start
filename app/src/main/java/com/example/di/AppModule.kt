package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.FolderDao
import com.example.data.local.LayoutTransactionDao
import com.example.data.local.LiveTileDao
import com.example.data.local.MetroDatabase
import com.example.data.local.TileDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideMetroDatabase(@ApplicationContext context: Context): MetroDatabase {
        return Room.databaseBuilder(
            context,
            MetroDatabase::class.java,
            "metro_start.db"
        )
            .addMigrations(MetroDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides
    fun provideTileDao(db: MetroDatabase): TileDao = db.tileDao()

    @Provides
    fun provideFolderDao(db: MetroDatabase): FolderDao = db.folderDao()

    @Provides
    fun provideLiveTileDao(db: MetroDatabase): LiveTileDao = db.liveTileDao()

    @Provides
    fun provideLayoutTransactionDao(db: MetroDatabase): LayoutTransactionDao = db.layoutTransactionDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
