package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.model.Track
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

object SynthWaveGenerator {

    private const val SAMPLE_RATE = 22050
    private const val TWO_PI = 2.0 * PI

    private data class TrackPreset(
        val id: String,
        val fileName: String,
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val durationSeconds: Int,
        val artworkResId: Int,
        val accentColorHex: Long,
        val secondaryColorHex: Long,
        val chords: List<DoubleArray>,
        val arpPattern: IntArray,
        val bpm: Double,
        val warmness: Double
    )

    private val presets = listOf(
        TrackPreset(
            id = "track_midnight_echo",
            fileName = "midnight_echo.wav",
            title = "Midnight Echo",
            artist = "Kaelen Voss",
            album = "Rain Over Shibuya",
            genre = "Nocturnal Lo-Fi",
            durationSeconds = 42,
            artworkResId = R.drawable.img_album_midnight_echo_1794770089431,
            accentColorHex = 0xFFF5A623L,
            secondaryColorHex = 0xFF2EE6C5L,
            // Fm9 -> DbMaj7 -> AbMaj7 -> Eb6
            chords = listOf(
                doubleArrayOf(174.61, 207.65, 261.63, 311.13, 392.00),
                doubleArrayOf(138.59, 174.61, 207.65, 261.63, 349.23),
                doubleArrayOf(103.83, 155.56, 207.65, 246.94, 311.13),
                doubleArrayOf(155.56, 196.00, 233.08, 261.63, 349.23)
            ),
            arpPattern = intArrayOf(0, 2, 4, 3, 1, 4, 2, 3),
            bpm = 76.0,
            warmness = 0.85
        ),
        TrackPreset(
            id = "track_solar_drift",
            fileName = "solar_drift.wav",
            title = "Solar Drift",
            artist = "Aria Solis",
            album = "Horizon Eclipse",
            genre = "Analog Ambient",
            durationSeconds = 44,
            artworkResId = R.drawable.img_album_solar_drift_1794770089980,
            accentColorHex = 0xFFE88D38L,
            secondaryColorHex = 0xFFFFD180L,
            // Dmaj9 -> Bm7 -> Gmaj7 -> A6
            chords = listOf(
                doubleArrayOf(146.83, 220.00, 277.18, 329.63, 369.99),
                doubleArrayOf(123.47, 185.00, 220.00, 293.66, 369.99),
                doubleArrayOf(98.00, 146.83, 196.00, 246.94, 369.99),
                doubleArrayOf(110.00, 164.81, 220.00, 277.18, 329.63)
            ),
            arpPattern = intArrayOf(0, 1, 3, 4, 2, 4, 3, 1),
            bpm = 84.0,
            warmness = 0.65
        ),
        TrackPreset(
            id = "track_velvet_static",
            fileName = "velvet_static.wav",
            title = "Velvet Static",
            artist = "Noir Ensemble",
            album = "Late Studio Tape",
            genre = "Nu-Jazz Chill",
            durationSeconds = 38,
            artworkResId = R.drawable.img_album_velvet_static_1794770089936,
            accentColorHex = 0xFFE04F6DL,
            secondaryColorHex = 0xFFF5B971L,
            // Cm9 -> AbMaj9 -> Fm7 -> G7alt
            chords = listOf(
                doubleArrayOf(130.81, 155.56, 196.00, 233.08, 293.66),
                doubleArrayOf(103.83, 155.56, 196.00, 233.08, 261.63),
                doubleArrayOf(174.61, 207.65, 261.63, 311.13, 392.00),
                doubleArrayOf(98.00, 146.83, 185.00, 233.08, 311.13)
            ),
            arpPattern = intArrayOf(0, 3, 2, 4, 1, 2, 4, 3),
            bpm = 72.0,
            warmness = 0.92
        ),
        TrackPreset(
            id = "track_glass_horizon",
            fileName = "glass_horizon.wav",
            title = "Glass Horizon",
            artist = "Lumen Tide",
            album = "Aurora Reflections",
            genre = "Crystal Synth",
            durationSeconds = 46,
            artworkResId = R.drawable.img_album_glass_horizon_1794770090874,
            accentColorHex = 0xFF2EE6C5L,
            secondaryColorHex = 0xFF64B5F6L,
            // Em9 -> Cmaj7 -> Gmaj9 -> Dsus4
            chords = listOf(
                doubleArrayOf(164.81, 196.00, 246.94, 293.66, 369.99),
                doubleArrayOf(130.81, 196.00, 246.94, 329.63, 392.00),
                doubleArrayOf(98.00, 146.83, 196.00, 246.94, 440.00),
                doubleArrayOf(146.83, 220.00, 293.66, 392.00, 440.00)
            ),
            arpPattern = intArrayOf(4, 2, 3, 1, 4, 0, 2, 3),
            bpm = 68.0,
            warmness = 0.50
        )
    )

    fun ensureBuiltInTracks(context: Context): List<Track> {
        val dir = File(context.filesDir, "sonora_tracks").apply {
            if (!exists()) mkdirs()
        }

        return presets.map { preset ->
            val outFile = File(dir, preset.fileName)
            if (!outFile.exists() || outFile.length() < 44L) {
                writeWavFile(outFile, preset)
            }
            Track(
                id = preset.id,
                title = preset.title,
                artist = preset.artist,
                album = preset.album,
                genre = preset.genre,
                durationMs = preset.durationSeconds * 1000L,
                uriString = Uri.fromFile(outFile).toString(),
                artworkResId = preset.artworkResId,
                accentColorHex = preset.accentColorHex,
                secondaryColorHex = preset.secondaryColorHex,
                isLocalImport = false
            )
        }
    }

    private fun writeWavFile(file: File, preset: TrackPreset) {
        val totalSamples = preset.durationSeconds * SAMPLE_RATE
        val dataByteCount = totalSamples * 2 // 16-bit mono PCM
        val beatDuration = 60.0 / preset.bpm
        val barDuration = beatDuration * 4.0
        val stepDuration = beatDuration * 0.5

        BufferedOutputStream(FileOutputStream(file), 32768).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(36 + dataByteCount)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16) // PCM chunk size
            header.putShort(1) // AudioFormat = PCM
            header.putShort(1) // NumChannels = Mono
            header.putInt(SAMPLE_RATE)
            header.putInt(SAMPLE_RATE * 2) // ByteRate
            header.putShort(2) // BlockAlign
            header.putShort(16) // BitsPerSample
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataByteCount)
            out.write(header.array())

            val buffer = ByteArray(4096)
            var bufIdx = 0

            val chordCount = preset.chords.size
            val arpLen = preset.arpPattern.size
            val totalDuration = preset.durationSeconds.toDouble()

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val barIndex = ((t / barDuration).toInt()) % chordCount
                val chord = preset.chords[barIndex]

                val posInBar = t % barDuration
                val padEnv = smoothBarEnvelope(posInBar, barDuration)

                // Warm sub bass (root note an octave down)
                val bassFreq = chord[0] * 0.5
                val subBass = sin(TWO_PI * bassFreq * t) * 0.24

                // Lush detuned chord pad
                var pad = 0.0
                for (n in 1 until chord.size) {
                    val f = chord[n]
                    val osc1 = sin(TWO_PI * f * t)
                    val osc2 = sin(TWO_PI * (f * 1.0025) * t)
                    val harmonic = sin(TWO_PI * (f * 2.0) * t) * (1.0 - preset.warmness) * 0.35
                    pad += (osc1 + osc2) * 0.5 + harmonic
                }
                pad = (pad / (chord.size - 1)) * 0.34 * padEnv

                // Pluck / bell arpeggio note
                val stepIndex = (t / stepDuration).toInt()
                val stepTime = t - (stepIndex * stepDuration)
                val arpNoteIdx = preset.arpPattern[stepIndex % arpLen].coerceIn(0, chord.lastIndex)
                val arpFreq = chord[arpNoteIdx] * 2.0
                val pluckEnv = exp(-stepTime * 5.2) * (1.0 - exp(-stepTime * 140.0))
                val bellOver = sin(TWO_PI * (arpFreq * 2.0) * t) * 0.22 * exp(-stepTime * 8.0)
                val arp = (sin(TWO_PI * arpFreq * t) + bellOver) * 0.20 * pluckEnv

                // Soft rhythmic pulse on quarter beats
                val beatTime = t % beatDuration
                val kickEnv = exp(-beatTime * 18.0)
                val kickPitch = 52.0 + 48.0 * exp(-beatTime * 28.0)
                val pulse = sin(TWO_PI * kickPitch * beatTime) * 0.16 * kickEnv

                // Master fade in / fade out
                val fadeIn = (t / 1.8).coerceIn(0.0, 1.0)
                val fadeOut = ((totalDuration - t) / 2.5).coerceIn(0.0, 1.0)
                val masterEnv = fadeIn.pow(0.8) * fadeOut.pow(0.8)

                val mixed = ((subBass + pad + arp + pulse) * masterEnv).coerceIn(-0.95, 0.95)
                val sample = (mixed * 32767.0).toInt().toShort()

                buffer[bufIdx++] = (sample.toInt() and 0xFF).toByte()
                buffer[bufIdx++] = ((sample.toInt() shr 8) and 0xFF).toByte()
                if (bufIdx == buffer.size) {
                    out.write(buffer)
                    bufIdx = 0
                }
            }

            if (bufIdx > 0) {
                out.write(buffer, 0, bufIdx)
            }
        }
    }

    private fun smoothBarEnvelope(posInBar: Double, barDuration: Double): Double {
        val attack = (posInBar / 0.35).coerceIn(0.0, 1.0)
        val release = ((barDuration - posInBar) / 0.45).coerceIn(0.0, 1.0)
        return (attack * release).coerceAtLeast(0.25)
    }
}
