package com.example.player

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.audio.AudioEffectsController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var deckA: ExoPlayer
    private lateinit var deckB: ExoPlayer
    private lateinit var activeDeck: ExoPlayer
    private lateinit var standbyDeck: ExoPlayer
    private lateinit var musicAudioAttributes: AudioAttributes

    private var mediaSession: MediaSession? = null
    private var monitorJob: Job? = null
    private var fadeJob: Job? = null

    private var standbyPreparedIndex: Int = C.INDEX_UNSET
    private var standbyPreparedMediaId: String? = null

    private val activePlayerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            AudioEffectsController.attachToAudioSession(audioSessionId)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startMonitorLoop()
            } else {
                stopOutgoingFadeIfActive()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
            ) {
                cancelStandbyPreparation()
                stopOutgoingFadeIfActive()
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            cancelStandbyPreparation()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            cancelStandbyPreparation()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            cancelStandbyPreparation()
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        musicAudioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        deckA = buildExoPlayer(handleAudioFocus = true)
        deckB = buildExoPlayer(handleAudioFocus = false)
        activeDeck = deckA
        standbyDeck = deckB

        activeDeck.repeatMode = Player.REPEAT_MODE_ALL
        activeDeck.addListener(activePlayerListener)

        if (activeDeck.audioSessionId != C.AUDIO_SESSION_ID_UNSET && activeDeck.audioSessionId > 0) {
            AudioEffectsController.attachToAudioSession(activeDeck.audioSessionId)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, activeDeck)
            .setSessionActivity(sessionActivityIntent)
            .build()

        serviceScope.launch {
            CrossfadeEngine.state.collect { state ->
                if (state.durationSec <= 0) {
                    cancelStandbyPreparation()
                    stopOutgoingFadeIfActive()
                } else if (::activeDeck.isInitialized && activeDeck.isPlaying) {
                    startMonitorLoop()
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildExoPlayer(handleAudioFocus: Boolean): ExoPlayer {
        return ExoPlayer.Builder(this)
            .setAudioAttributes(musicAudioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
    }

    private fun startMonitorLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                val active = activeDeck
                val configuredSec = CrossfadeEngine.state.value.durationSec
                if (!active.isPlaying || configuredSec <= 0) {
                    if (!active.isPlaying) break
                    delay(120L)
                    continue
                }

                if (fadeJob?.isActive != true &&
                    active.repeatMode != Player.REPEAT_MODE_ONE &&
                    active.mediaItemCount > 0
                ) {
                    val nextIndex = active.nextMediaItemIndex
                    val durationMs = active.duration
                    val positionMs = active.currentPosition
                    val crossfadeMs = CrossfadeEngine.effectiveCrossfadeMs(durationMs, configuredSec)

                    if (nextIndex != C.INDEX_UNSET && crossfadeMs > 0L) {
                        when {
                            CrossfadeEngine.shouldTriggerCrossfade(positionMs, durationMs, crossfadeMs) -> {
                                startCrossfadeTransition(active, nextIndex, crossfadeMs)
                            }
                            CrossfadeEngine.shouldPrebufferNextTrack(positionMs, durationMs, crossfadeMs) -> {
                                prebufferStandbyDeck(active, nextIndex)
                            }
                        }
                    }
                }
                delay(80L)
            }
            monitorJob = null
        }
    }

    private fun prebufferStandbyDeck(active: ExoPlayer, nextIndex: Int) {
        if (nextIndex !in 0 until active.mediaItemCount) return
        val targetItem = active.getMediaItemAt(nextIndex)
        if (standbyPreparedIndex == nextIndex &&
            standbyPreparedMediaId == targetItem.mediaId &&
            standbyDeck.playbackState != Player.STATE_IDLE
        ) {
            return
        }

        val queueItems = (0 until active.mediaItemCount).map { active.getMediaItemAt(it) }
        standbyDeck.stop()
        standbyDeck.clearMediaItems()
        standbyDeck.setMediaItems(queueItems, nextIndex, 0L)
        standbyDeck.repeatMode = active.repeatMode
        standbyDeck.shuffleModeEnabled = active.shuffleModeEnabled
        standbyDeck.playbackParameters = active.playbackParameters
        standbyDeck.volume = 0f
        standbyDeck.playWhenReady = false
        standbyDeck.prepare()

        standbyPreparedIndex = nextIndex
        standbyPreparedMediaId = targetItem.mediaId
    }

    @OptIn(UnstableApi::class)
    private fun startCrossfadeTransition(
        outgoing: ExoPlayer,
        nextIndex: Int,
        crossfadeMs: Long
    ) {
        if (fadeJob?.isActive == true) return
        prebufferStandbyDeck(outgoing, nextIndex)
        val incoming = standbyDeck

        fadeJob = serviceScope.launch {
            var swapped = false
            try {
                // Wait briefly if standby track is still completing initial prepare
                var waitAttempts = 0
                while (incoming.playbackState != Player.STATE_READY &&
                    waitAttempts < 20 &&
                    outgoing.isPlaying &&
                    isActive
                ) {
                    delay(20L)
                    waitAttempts++
                }
                if (!outgoing.isPlaying || !isActive || incoming.mediaItemCount == 0) {
                    return@launch
                }

                incoming.volume = 0f
                incoming.play()

                outgoing.removeListener(activePlayerListener)
                outgoing.setAudioAttributes(musicAudioAttributes, false)
                incoming.setAudioAttributes(musicAudioAttributes, true)

                activeDeck = incoming
                standbyDeck = outgoing
                standbyPreparedIndex = C.INDEX_UNSET
                standbyPreparedMediaId = null

                incoming.addListener(activePlayerListener)
                if (incoming.audioSessionId != C.AUDIO_SESSION_ID_UNSET && incoming.audioSessionId > 0) {
                    AudioEffectsController.attachToAudioSession(incoming.audioSessionId)
                }
                mediaSession?.player = incoming
                swapped = true
                CrossfadeEngine.setCrossfading(true)

                val fadeStartTime = SystemClock.elapsedRealtime()
                while (isActive && incoming.playWhenReady) {
                    val elapsed = SystemClock.elapsedRealtime() - fadeStartTime
                    val progress = (elapsed.toFloat() / crossfadeMs.toFloat()).coerceIn(0f, 1f)
                    val (outVol, inVol) = CrossfadeEngine.computeEqualPowerVolumes(progress)
                    outgoing.volume = outVol
                    incoming.volume = inVol
                    if (progress >= 1f) break
                    delay(32L)
                }
            } finally {
                if (swapped) {
                    incoming.volume = 1f
                    outgoing.pause()
                    outgoing.stop()
                    outgoing.clearMediaItems()
                    outgoing.volume = 1f
                } else {
                    outgoing.volume = 1f
                    incoming.pause()
                    incoming.stop()
                    incoming.clearMediaItems()
                    incoming.volume = 1f
                }
                CrossfadeEngine.setCrossfading(false)
                fadeJob = null
            }
        }
    }

    private fun cancelStandbyPreparation() {
        if (fadeJob?.isActive == true) return
        if (standbyPreparedIndex != C.INDEX_UNSET) {
            standbyDeck.stop()
            standbyDeck.clearMediaItems()
            standbyDeck.volume = 1f
            standbyPreparedIndex = C.INDEX_UNSET
            standbyPreparedMediaId = null
        }
    }

    private fun stopOutgoingFadeIfActive() {
        if (fadeJob?.isActive == true) {
            fadeJob?.cancel()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        fadeJob?.cancel()
        serviceScope.cancel()
        CrossfadeEngine.setCrossfading(false)
        AudioEffectsController.release()
        mediaSession?.release()
        mediaSession = null
        if (::deckA.isInitialized) {
            deckA.removeListener(activePlayerListener)
            deckA.release()
        }
        if (::deckB.isInitialized) {
            deckB.removeListener(activePlayerListener)
            deckB.release()
        }
        super.onDestroy()
    }
}
