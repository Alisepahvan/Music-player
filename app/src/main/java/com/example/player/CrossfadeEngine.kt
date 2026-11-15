package com.example.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CrossfadeState(
    val durationSec: Int = DEFAULT_CROSSFADE_SEC,
    val isCrossfading: Boolean = false
) {
    companion object {
        const val MIN_CROSSFADE_SEC = 0
        const val MAX_CROSSFADE_SEC = 12
        const val DEFAULT_CROSSFADE_SEC = 4
        val PRESET_SECONDS = listOf(0, 2, 4, 6, 8, 12)
    }
}

object CrossfadeEngine {

    private val _state = MutableStateFlow(CrossfadeState())
    val state: StateFlow<CrossfadeState> = _state.asStateFlow()

    fun setDurationSec(seconds: Int) {
        val clamped = seconds.coerceIn(CrossfadeState.MIN_CROSSFADE_SEC, CrossfadeState.MAX_CROSSFADE_SEC)
        _state.update { it.copy(durationSec = clamped) }
    }

    fun setCrossfading(active: Boolean) {
        _state.update { it.copy(isCrossfading = active) }
    }

    /**
     * Computes effective crossfade window in milliseconds for a given track duration.
     * Short tracks are capped to one third of their length so tracks never fade out immediately.
     */
    fun effectiveCrossfadeMs(trackDurationMs: Long, configuredSec: Int = _state.value.durationSec): Long {
        if (configuredSec <= 0 || trackDurationMs < 4_000L) return 0L
        val requestedMs = configuredSec * 1_000L
        return minOf(requestedMs, trackDurationMs / 3L)
    }

    /**
     * Equal-power crossfade curve (cosine out / sine in) that preserves perceived loudness
     * throughout the overlap between consecutive tracks.
     */
    fun computeEqualPowerVolumes(progress: Float): Pair<Float, Float> {
        val clamped = progress.coerceIn(0f, 1f)
        val angle = clamped * (PI / 2.0)
        val outgoing = cos(angle).toFloat().coerceIn(0f, 1f)
        val incoming = sin(angle).toFloat().coerceIn(0f, 1f)
        return outgoing to incoming
    }

    fun shouldPrebufferNextTrack(
        positionMs: Long,
        durationMs: Long,
        crossfadeMs: Long,
        prebufferLeadMs: Long = 2_500L
    ): Boolean {
        if (crossfadeMs <= 0L || durationMs <= 0L) return false
        val remainingMs = durationMs - positionMs
        return remainingMs in 1L..(crossfadeMs + prebufferLeadMs)
    }

    fun shouldTriggerCrossfade(
        positionMs: Long,
        durationMs: Long,
        crossfadeMs: Long
    ): Boolean {
        if (crossfadeMs <= 0L || durationMs <= 0L) return false
        val remainingMs = durationMs - positionMs
        return remainingMs in 150L..crossfadeMs
    }
}
