package com.example.domain.engine

import com.example.domain.model.LiveTileSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Single centralized coroutine-based Live Tile scheduler.
 *
 * Design guarantees:
 * - Zero per-tile timers or wakelocks: one lightweight ticker loop drives all visible tiles.
 * - Staggered tile updates: deterministic hash offset per tile ID ensures tiles flip asynchronously
 *   like authentic Windows 10 Mobile instead of animating in unison.
 * - Automatic pausing when the launcher is backgrounded, screen is off, Battery Saver is active
 *   (unless overridden), or Performance Mode is enabled.
 */
@Singleton
class LiveTileScheduler @Inject constructor() {

    private val _tilePhases = MutableStateFlow<Map<String, Int>>(emptyMap())
    val tilePhases: StateFlow<Map<String, Int>> = _tilePhases.asStateFlow()

    @Volatile private var isVisible: Boolean = true
    @Volatile private var isScreenOn: Boolean = true
    @Volatile private var isPowerSave: Boolean = false
    @Volatile private var performanceMode: Boolean = false
    @Volatile private var liveTilesEnabled: Boolean = true
    @Volatile private var overrideBatterySaver: Boolean = false
    @Volatile private var speed: LiveTileSpeed = LiveTileSpeed.NORMAL
    @Volatile private var visibleTileIds: Set<String> = emptySet()

    private var tickerJob: Job? = null
    private var tickCount: Long = 0L

    fun start(scope: CoroutineScope) {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            var isFirstTick = true
            while (isActive) {
                val stepMs = if (isFirstTick) {
                    950L
                } else {
                    when (speed) {
                        LiveTileSpeed.FAST -> 1050L
                        LiveTileSpeed.NORMAL -> 1650L
                        LiveTileSpeed.SLOW -> 2600L
                    }
                }
                delay(stepMs)
                isFirstTick = false

                if (!shouldAnimate()) continue

                val candidates = visibleTileIds
                if (candidates.isEmpty()) continue

                tickCount++
                // Advance staggered subset of tiles per tick based on deterministic hash bucket
                val bucketCount = when (speed) {
                    LiveTileSpeed.FAST -> 3
                    LiveTileSpeed.NORMAL -> 4
                    LiveTileSpeed.SLOW -> 5
                }
                val activeBucket = (tickCount % bucketCount).toInt()

                _tilePhases.update { current ->
                    val next = current.toMutableMap()
                    for (tileId in candidates) {
                        val tileBucket = abs(tileId.hashCode()) % bucketCount
                        if (tileBucket == activeBucket) {
                            next[tileId] = (next[tileId] ?: 0) + 1
                        }
                    }
                    next
                }
            }
        }
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun updateVisibility(launcherVisible: Boolean) {
        isVisible = launcherVisible
    }

    fun updateScreenState(screenOn: Boolean) {
        isScreenOn = screenOn
    }

    fun updatePowerSaveMode(powerSave: Boolean) {
        isPowerSave = powerSave
    }

    fun updateConfig(
        liveTilesEnabled: Boolean,
        speed: LiveTileSpeed,
        performanceMode: Boolean,
        overrideBatterySaver: Boolean
    ) {
        this.liveTilesEnabled = liveTilesEnabled
        this.speed = speed
        this.performanceMode = performanceMode
        this.overrideBatterySaver = overrideBatterySaver
    }

    fun setVisibleTiles(ids: Set<String>) {
        visibleTileIds = ids
    }

    fun shouldAnimate(): Boolean {
        if (!liveTilesEnabled || performanceMode) return false
        if (!isVisible || !isScreenOn) return false
        if (isPowerSave && !overrideBatterySaver) return false
        return true
    }
}
