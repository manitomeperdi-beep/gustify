/**
 * Gustify, based on Metrolist (C) 2026
 * Licensed under GPL-3.0
 */

package com.metrolist.shared.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/** Loudness of each stretch of a song, learned while it plays and drawn as the seek bar. */
object SoundTrail {
    const val BUCKETS = 110

    class Trail(
        val songId: String?,
        val levels: FloatArray,
    )

    interface Store {
        suspend fun load(songId: String): ByteArray?

        suspend fun save(
            songId: String,
            levels: ByteArray,
        )
    }

    /** Loudness of the PCM being played, written from the audio thread. */
    @Volatile
    var level = 0f

    private val _trail = MutableStateFlow(Trail(null, FloatArray(BUCKETS)))
    val trail: StateFlow<Trail> = _trail.asStateFlow()

    private var changedSinceSave = false

    /** Adds the current loudness at [positionMs]. Call from a single coroutine. */
    suspend fun record(
        songId: String?,
        positionMs: Long,
        durationMs: Long,
        store: Store?,
    ) {
        if (songId == null || durationMs <= 0L) return
        if (_trail.value.songId != songId) {
            save(store)
            val saved = store?.load(songId)?.takeIf { it.size == BUCKETS }
            _trail.value =
                Trail(songId, FloatArray(BUCKETS) { i -> if (saved == null) 0f else (saved[i].toInt() and 0xFF) / 255f })
            return
        }
        val index = bucketAt(positionMs, durationMs)
        val current = _trail.value
        val value = level.coerceIn(0f, 1f)
        if (value <= current.levels[index]) return
        val levels = current.levels.copyOf()
        levels[index] = value
        _trail.value = Trail(songId, levels)
        changedSinceSave = true
    }

    suspend fun save(store: Store?) {
        val current = _trail.value
        val songId = current.songId ?: return
        if (!changedSinceSave || store == null) return
        changedSinceSave = false
        store.save(songId, ByteArray(BUCKETS) { (current.levels[it] * 255f).toInt().toByte() })
    }

    internal fun bucketAt(
        positionMs: Long,
        durationMs: Long,
    ): Int = ((positionMs.toDouble() / durationMs) * BUCKETS).toInt().coerceIn(0, BUCKETS - 1)

    /** Bar heights from 0 to 1, relative to the loudest stretch heard so far. */
    fun barHeights(levels: FloatArray): FloatArray {
        val loudest = levels.maxOrNull()?.takeIf { it > 0f } ?: return FloatArray(levels.size)
        return FloatArray(levels.size) { i ->
            val relative = levels[i] / loudest
            relative * relative
        }
    }
}
