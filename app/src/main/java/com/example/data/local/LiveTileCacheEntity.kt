package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource

@Entity(tableName = "live_tile_cache")
data class LiveTileCacheEntity(
    @PrimaryKey val key: String,
    val title: String,
    val body: String,
    val subtitle: String,
    val badgeCount: Int,
    val imageUri: String?,
    val animationType: String,
    val source: String,
    val timestampMillis: Long
) {
    fun toDomain(): LiveTilePayload = LiveTilePayload(
        key = key,
        title = title,
        body = body,
        subtitle = subtitle,
        badgeCount = badgeCount,
        imageUri = imageUri,
        animationType = runCatching { LiveTileAnimationType.valueOf(animationType) }
            .getOrDefault(LiveTileAnimationType.FLIP_3D),
        source = runCatching { LiveTileSource.valueOf(source) }
            .getOrDefault(LiveTileSource.THIRD_PARTY),
        timestampMillis = timestampMillis
    )

    companion object {
        fun fromDomain(payload: LiveTilePayload): LiveTileCacheEntity = LiveTileCacheEntity(
            key = payload.key,
            title = payload.title,
            body = payload.body,
            subtitle = payload.subtitle,
            badgeCount = payload.badgeCount,
            imageUri = payload.imageUri,
            animationType = payload.animationType.name,
            source = payload.source.name,
            timestampMillis = payload.timestampMillis
        )
    }
}
