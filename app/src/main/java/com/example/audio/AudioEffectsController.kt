package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.model.EqualizerBand
import com.example.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object AudioEffectsController {

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var attachedSessionId: Int = 0

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        releaseHardwareEffects()
        attachedSessionId = audioSessionId

        var hardwareReady = false
        runCatching {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            hardwareReady = true
        }
        runCatching {
            bassBoost = BassBoost(0, audioSessionId)
        }
        runCatching {
            virtualizer = Virtualizer(0, audioSessionId)
        }

        _state.update { it.copy(hardwareAttached = hardwareReady) }
        applyStateToHardware(_state.value)
    }

    fun restoreSavedSettings(
        enabled: Boolean,
        profileId: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int
    ) {
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            band.copy(
                levelMb = bandLevelsMb.getOrElse(idx) { 0 }
                    .coerceIn(current.minLevelMb, current.maxLevelMb)
            )
        }
        val next = current.copy(
            isEnabled = enabled,
            activeProfileId = profileId,
            bands = updatedBands,
            bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
            virtualizerStrength = virtualizerStrength.coerceIn(0, 1000)
        )
        _state.value = next
        applyStateToHardware(next)
    }

    fun setEnabled(enabled: Boolean) {
        val next = _state.value.copy(isEnabled = enabled)
        _state.value = next
        applyStateToHardware(next)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        if (bandIndex !in current.bands.indices) return
        val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
        val updatedBands = current.bands.mapIndexed { idx, band ->
            if (idx == bandIndex) band.copy(levelMb = clamped) else band
        }
        val next = current.copy(
            activeProfileId = "custom",
            bands = updatedBands
        )
        _state.value = next
        applyStateToHardware(next)
    }

    fun applyProfile(profileId: String) {
        val profile = EqualizerState.PRESET_PROFILES.firstOrNull { it.id == profileId } ?: return
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            band.copy(
                levelMb = profile.bandLevelsMb.getOrElse(idx) { 0 }
                    .coerceIn(current.minLevelMb, current.maxLevelMb)
            )
        }
        val next = current.copy(
            activeProfileId = profile.id,
            bands = updatedBands,
            bassBoostStrength = profile.bassBoostStrength.coerceIn(0, 1000),
            virtualizerStrength = profile.virtualizerStrength.coerceIn(0, 1000)
        )
        _state.value = next
        applyStateToHardware(next)
    }

    fun setBassBoostStrength(strength: Int) {
        val current = _state.value
        val clamped = strength.coerceIn(0, 1000)
        val next = current.copy(
            activeProfileId = "custom",
            bassBoostStrength = clamped
        )
        _state.value = next
        applyStateToHardware(next)
    }

    fun setVirtualizerStrength(strength: Int) {
        val current = _state.value
        val clamped = strength.coerceIn(0, 1000)
        val next = current.copy(
            activeProfileId = "custom",
            virtualizerStrength = clamped
        )
        _state.value = next
        applyStateToHardware(next)
    }

    fun resetToFlat() {
        val current = _state.value
        val next = current.copy(
            isEnabled = true,
            activeProfileId = "flat",
            bands = EqualizerState.defaultBands(),
            bassBoostStrength = 0,
            virtualizerStrength = 0
        )
        _state.value = next
        applyStateToHardware(next)
    }

    @Synchronized
    fun release() {
        releaseHardwareEffects()
        attachedSessionId = 0
        _state.update { it.copy(hardwareAttached = false) }
    }

    private fun releaseHardwareEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }

    private fun applyStateToHardware(eqState: EqualizerState) {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = eqState.isEnabled
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                for (i in 0 until minOf(numBands, eqState.bands.size)) {
                    val target = eqState.bands[i].levelMb.coerceIn(minLevel, maxLevel).toShort()
                    eq.setBandLevel(i.toShort(), target)
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = eqState.isEnabled && eqState.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(eqState.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { vz ->
                vz.enabled = eqState.isEnabled && eqState.virtualizerStrength > 0
                if (vz.strengthSupported) {
                    vz.setStrength(eqState.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
    }
}
