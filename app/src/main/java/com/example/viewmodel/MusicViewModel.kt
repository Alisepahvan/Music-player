package com.example.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.audio.AudioEffectsController
import com.example.audio.SynthWaveGenerator
import com.example.data.MusicPreferencesRepository
import com.example.data.PlaylistRepository
import com.example.data.local.SonoraDatabase
import com.example.model.AppDestination
import com.example.model.LibraryFilter
import com.example.model.LibraryTab
import com.example.model.PlayerUiState
import com.example.model.Playlist
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.player.CrossfadeEngine
import com.example.player.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicPreferencesRepository(application)
    private val playlistRepository = PlaylistRepository(
        SonoraDatabase.getInstance(application).playlistDao()
    )

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var isUserScrubbing = false
    private var playerItemsPopulated = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                syncProgressFromPlayer()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            val queue = _uiState.value.queueTracks
            val index = controller.currentMediaItemIndex
            val matchedTrack = queue.getOrNull(index)
                ?: queue.firstOrNull { it.id == mediaItem?.mediaId }
            if (matchedTrack != null) {
                val safeDur = controller.duration.takeIf { it > 0L } ?: matchedTrack.durationMs
                val resolvedIdx = queue.indexOf(matchedTrack).coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        currentTrack = matchedTrack,
                        currentIndex = resolvedIdx,
                        nextTrackTitle = computeNextTrackTitle(controller, queue, resolvedIdx),
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = safeDur,
                        errorMessage = null
                    )
                }
                viewModelScope.launch {
                    repository.saveLastTrackId(matchedTrack.id)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncProgressFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                else -> RepeatModeState.OFF
            }
            _uiState.update { state ->
                state.copy(
                    repeatMode = mapped,
                    nextTrackTitle = computeNextTrackTitle(mediaController, state.queueTracks, state.currentIndex)
                )
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { state ->
                state.copy(
                    shuffleEnabled = shuffleModeEnabled,
                    nextTrackTitle = computeNextTrackTitle(mediaController, state.queueTracks, state.currentIndex)
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Unable to play this audio file (${error.errorCodeName})."
                )
            }
        }
    }

    init {
        initializeTracksAndPlayer()
        observePlaylists()
        observeEqualizer()
        observeCrossfade()
    }

    private fun observeCrossfade() {
        viewModelScope.launch {
            CrossfadeEngine.state.collect { cfState ->
                _uiState.update {
                    it.copy(
                        crossfadeDurationSec = cfState.durationSec,
                        isCrossfading = cfState.isCrossfading
                    )
                }
            }
        }
    }

    private fun observeEqualizer() {
        viewModelScope.launch {
            AudioEffectsController.state.collect { eqState ->
                _uiState.update { it.copy(equalizerState = eqState) }
            }
        }
    }

    private fun observePlaylists() {
        viewModelScope.launch {
            playlistRepository.playlistsFlow.collect { playlists ->
                val state = _uiState.value
                val selectedExists = state.selectedPlaylistId == null ||
                    playlists.any { it.id == state.selectedPlaylistId }

                _uiState.update {
                    it.copy(
                        playlists = playlists,
                        selectedPlaylistId = if (selectedExists) it.selectedPlaylistId else null
                    )
                }

                // Keep active playlist queue synchronized if edited while playing
                val activeId = state.activePlaylistId
                if (activeId != null) {
                    val activePlaylist = playlists.firstOrNull { it.id == activeId }
                    if (activePlaylist == null) {
                        // Active playlist was deleted; revert queue label to full library cleanly
                        _uiState.update {
                            it.copy(
                                activePlaylistId = null,
                                activePlaylistName = null
                            )
                        }
                    } else {
                        syncEditedActivePlaylistQueue(activePlaylist)
                    }
                }
            }
        }
    }

    private fun syncEditedActivePlaylistQueue(playlist: Playlist) {
        val allTracks = _uiState.value.tracks
        val trackMap = allTracks.associateBy { it.id }
        val newQueue = playlist.trackIds.mapNotNull { trackMap[it] }
        val oldQueue = _uiState.value.queueTracks
        if (newQueue == oldQueue && _uiState.value.activePlaylistName == playlist.name) return

        val controller = mediaController
        val currentId = _uiState.value.currentTrack?.id

        if (newQueue.isEmpty()) {
            // Fall back to full library if user removed the last track from the active playlist
            _uiState.update {
                it.copy(
                    activePlaylistId = null,
                    activePlaylistName = null,
                    queueTracks = allTracks,
                    currentIndex = allTracks.indexOfFirst { t -> t.id == currentId }.coerceAtLeast(0)
                )
            }
            return
        }

        val newIdx = currentId?.let { id -> newQueue.indexOfFirst { it.id == id } } ?: -1
        if (controller != null) {
            val wasPlaying = controller.isPlaying
            val pos = if (newIdx >= 0) controller.currentPosition else 0L
            val targetIdx = if (newIdx >= 0) newIdx else 0
            controller.setMediaItems(newQueue.map { it.toMediaItem() }, targetIdx, pos)
            controller.prepare()
            if (wasPlaying) controller.play()
        }

        val resolvedIdx = if (newIdx >= 0) newIdx else 0
        val resolvedTrack = newQueue.getOrNull(resolvedIdx)
        _uiState.update {
            it.copy(
                activePlaylistName = playlist.name,
                queueTracks = newQueue,
                currentTrack = resolvedTrack,
                currentIndex = resolvedIdx,
                durationMs = resolvedTrack?.durationMs ?: it.durationMs,
                nextTrackTitle = computeNextTrackTitle(controller, newQueue, resolvedIdx)
            )
        }
    }

    private fun initializeTracksAndPlayer() {
        viewModelScope.launch {
            val prefs = repository.getSavedPrefs()
            val builtInTracks = withContext(Dispatchers.IO) {
                SynthWaveGenerator.ensureBuiltInTracks(getApplication())
            }
            val localTracks = prefs.importedUris.mapNotNull { uriStr ->
                repository.loadLocalTrackFromUri(uriStr)
            }
            val allTracks = builtInTracks + localTracks
            val initialIndex = prefs.lastTrackId
                ?.let { savedId -> allTracks.indexOfFirst { it.id == savedId } }
                ?.takeIf { it >= 0 }
                ?: 0
            val initialTrack = allTracks.getOrNull(initialIndex)

            AudioEffectsController.restoreSavedSettings(
                enabled = prefs.eqEnabled,
                profileId = prefs.eqProfileId,
                bandLevelsMb = prefs.eqBandLevelsMb,
                bassBoostStrength = prefs.bassBoostStrength,
                virtualizerStrength = prefs.virtualizerStrength
            )
            CrossfadeEngine.setDurationSec(prefs.crossfadeDurationSec)

            _uiState.update {
                it.copy(
                    tracks = allTracks,
                    queueTracks = allTracks,
                    currentTrack = initialTrack,
                    currentIndex = initialIndex,
                    durationMs = initialTrack?.durationMs ?: 0L,
                    favoriteIds = prefs.favoriteIds,
                    shuffleEnabled = prefs.shuffleEnabled,
                    repeatMode = prefs.repeatMode,
                    crossfadeDurationSec = prefs.crossfadeDurationSec,
                    isLoadingTracks = false
                )
            }

            connectMediaController()
        }
    }

    private fun connectMediaController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener({
            val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
            mediaController = controller
            controller.addListener(playerListener)
            syncQueueToController(controller)
        }, ContextCompat.getMainExecutor(context))
    }

    private fun syncQueueToController(controller: MediaController) {
        val state = _uiState.value
        val queue = state.queueTracks
        if (queue.isEmpty()) return

        if (controller.mediaItemCount == 0 || !playerItemsPopulated) {
            val mediaItems = queue.map { it.toMediaItem() }
            controller.setMediaItems(mediaItems, state.currentIndex.coerceIn(0, queue.lastIndex), 0L)
            controller.shuffleModeEnabled = state.shuffleEnabled
            controller.repeatMode = state.repeatMode.toPlayerRepeatMode()
            controller.setPlaybackSpeed(state.playbackSpeed)
            controller.prepare()
            playerItemsPopulated = true
            _uiState.update {
                it.copy(nextTrackTitle = computeNextTrackTitle(controller, queue, state.currentIndex))
            }
        } else {
            val activeIdx = controller.currentMediaItemIndex.coerceIn(0, queue.lastIndex)
            val activeTrack = queue[activeIdx]
            _uiState.update {
                it.copy(
                    currentTrack = activeTrack,
                    currentIndex = activeIdx,
                    nextTrackTitle = computeNextTrackTitle(controller, queue, activeIdx),
                    isPlaying = controller.isPlaying,
                    positionMs = controller.currentPosition.coerceAtLeast(0L),
                    durationMs = controller.duration.takeIf { d -> d > 0L } ?: activeTrack.durationMs
                )
            }
            if (controller.isPlaying) {
                startPositionTicker()
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller == null) {
            connectMediaController()
            return
        }
        if (controller.mediaItemCount == 0 && _uiState.value.queueTracks.isNotEmpty()) {
            syncQueueToController(controller)
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0, 0L)
            }
            controller.play()
        }
    }

    fun skipForward() {
        val controller = mediaController ?: return
        val queue = _uiState.value.queueTracks
        if (queue.isEmpty()) return

        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else {
            controller.seekTo(0, 0L)
        }
        if (!controller.isPlaying) {
            controller.play()
        }
    }

    fun skipBackward() {
        val controller = mediaController ?: return
        val queue = _uiState.value.queueTracks
        if (queue.isEmpty()) return

        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(queue.lastIndex, 0L)
        }
        if (!controller.isPlaying) {
            controller.play()
        }
    }

    fun seekForwardBy(deltaMs: Long = 10_000L) {
        val controller = mediaController ?: return
        val maxDur = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        val target = (controller.currentPosition + deltaMs).coerceAtMost(maxDur)
        controller.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun seekBackwardBy(deltaMs: Long = 10_000L) {
        val controller = mediaController ?: return
        val target = (controller.currentPosition - deltaMs).coerceAtLeast(0L)
        controller.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun onScrubStart() {
        isUserScrubbing = true
    }

    fun onScrubChange(positionMs: Long) {
        _uiState.update { it.copy(positionMs = positionMs) }
    }

    fun onScrubFinish(positionMs: Long) {
        isUserScrubbing = false
        mediaController?.seekTo(positionMs)
        _uiState.update { it.copy(positionMs = positionMs) }
    }

    fun selectTrackFromLibrary(trackId: String) {
        val allTracks = _uiState.value.tracks
        val index = allTracks.indexOfFirst { it.id == trackId }
        if (index < 0) return

        val selected = allTracks[index]
        val needsQueueSwitch = _uiState.value.activePlaylistId != null ||
            _uiState.value.queueTracks != allTracks

        _uiState.update {
            it.copy(
                activePlaylistId = null,
                activePlaylistName = null,
                queueTracks = allTracks,
                currentTrack = selected,
                currentIndex = index,
                positionMs = 0L,
                durationMs = selected.durationMs,
                errorMessage = null
            )
        }

        val controller = mediaController
        if (controller != null) {
            if (needsQueueSwitch || controller.mediaItemCount != allTracks.size) {
                controller.setMediaItems(allTracks.map { it.toMediaItem() }, index, 0L)
                controller.prepare()
            } else {
                controller.seekTo(index, 0L)
            }
            controller.play()
            _uiState.update {
                it.copy(nextTrackTitle = computeNextTrackTitle(controller, allTracks, index))
            }
        }

        viewModelScope.launch {
            repository.saveLastTrackId(selected.id)
        }
    }

    fun selectTrackInActiveQueue(trackId: String) {
        val queue = _uiState.value.queueTracks
        val index = queue.indexOfFirst { it.id == trackId }
        if (index < 0) {
            selectTrackFromLibrary(trackId)
            return
        }
        val selected = queue[index]
        _uiState.update {
            it.copy(
                currentTrack = selected,
                currentIndex = index,
                positionMs = 0L,
                durationMs = selected.durationMs,
                errorMessage = null
            )
        }
        val controller = mediaController
        if (controller != null) {
            if (controller.mediaItemCount != queue.size) {
                controller.setMediaItems(queue.map { it.toMediaItem() }, index, 0L)
                controller.prepare()
            } else {
                controller.seekTo(index, 0L)
            }
            controller.play()
            _uiState.update {
                it.copy(nextTrackTitle = computeNextTrackTitle(controller, queue, index))
            }
        }
        viewModelScope.launch {
            repository.saveLastTrackId(selected.id)
        }
    }

    fun playPlaylist(
        playlistId: String,
        startTrackId: String? = null,
        shuffle: Boolean = false
    ) {
        val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val trackMap = _uiState.value.tracks.associateBy { it.id }
        val orderedTracks = playlist.trackIds.mapNotNull { trackMap[it] }
        if (orderedTracks.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one song to play \"${playlist.name}\".") }
            return
        }

        val startIndex = when {
            startTrackId != null -> orderedTracks.indexOfFirst { it.id == startTrackId }.coerceAtLeast(0)
            shuffle -> (0..orderedTracks.lastIndex).random()
            else -> 0
        }
        val startTrack = orderedTracks[startIndex]

        _uiState.update {
            it.copy(
                activePlaylistId = playlist.id,
                activePlaylistName = playlist.name,
                queueTracks = orderedTracks,
                currentTrack = startTrack,
                currentIndex = startIndex,
                shuffleEnabled = shuffle,
                positionMs = 0L,
                durationMs = startTrack.durationMs,
                errorMessage = null
            )
        }

        val controller = mediaController
        if (controller != null) {
            controller.shuffleModeEnabled = shuffle
            controller.setMediaItems(orderedTracks.map { it.toMediaItem() }, startIndex, 0L)
            controller.prepare()
            controller.play()
            _uiState.update {
                it.copy(nextTrackTitle = computeNextTrackTitle(controller, orderedTracks, startIndex))
            }
        }

        viewModelScope.launch {
            repository.saveShuffleEnabled(shuffle)
            repository.saveLastTrackId(startTrack.id)
        }
    }

    fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList(), openAfterCreate: Boolean = false) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val newId = playlistRepository.createPlaylist(trimmed, initialTrackIds)
            if (openAfterCreate) {
                _uiState.update {
                    it.copy(
                        libraryTab = LibraryTab.PLAYLISTS,
                        selectedPlaylistId = newId
                    )
                }
            }
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
        }
    }

    fun toggleTrackInPlaylist(playlistId: String, trackId: String) {
        val playlist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        viewModelScope.launch {
            if (trackId in playlist.trackIds) {
                playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
            } else {
                playlistRepository.addTrackToPlaylist(playlistId, trackId)
            }
        }
    }

    fun addTracksToPlaylist(playlistId: String, trackIds: List<String>) {
        viewModelScope.launch {
            playlistRepository.addTracksToPlaylist(playlistId, trackIds)
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            playlistRepository.moveTrack(playlistId, fromIndex, toIndex)
        }
    }

    fun openPlaylistDetail(playlistId: String?) {
        _uiState.update { it.copy(selectedPlaylistId = playlistId) }
    }

    fun setLibraryTab(tab: LibraryTab) {
        _uiState.update { it.copy(libraryTab = tab, selectedPlaylistId = null) }
    }

    fun toggleFavorite(trackId: String) {
        viewModelScope.launch {
            val updated = repository.toggleFavorite(trackId)
            _uiState.update { it.copy(favoriteIds = updated) }
        }
    }

    fun toggleShuffle() {
        setShuffle(!_uiState.value.shuffleEnabled)
    }

    fun setShuffle(enabled: Boolean) {
        mediaController?.shuffleModeEnabled = enabled
        _uiState.update { state ->
            state.copy(
                shuffleEnabled = enabled,
                nextTrackTitle = computeNextTrackTitle(mediaController, state.queueTracks, state.currentIndex)
            )
        }
        viewModelScope.launch {
            repository.saveShuffleEnabled(enabled)
        }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        setRepeatMode(next)
    }

    fun setRepeatMode(mode: RepeatModeState) {
        mediaController?.repeatMode = mode.toPlayerRepeatMode()
        _uiState.update { state ->
            state.copy(
                repeatMode = mode,
                nextTrackTitle = computeNextTrackTitle(mediaController, state.queueTracks, state.currentIndex)
            )
        }
        viewModelScope.launch {
            repository.saveRepeatMode(mode)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setCrossfadeDurationSec(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        CrossfadeEngine.setDurationSec(clamped)
        _uiState.update { it.copy(crossfadeDurationSec = clamped) }
        viewModelScope.launch {
            repository.saveCrossfadeDurationSec(clamped)
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerMinutesRemaining = null) }
            return
        }
        _uiState.update { it.copy(sleepTimerMinutesRemaining = minutes) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0 && isActive) {
                delay(60_000L)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerMinutesRemaining = if (remaining > 0) remaining else null) }
            }
            if (isActive) {
                mediaController?.pause()
            }
        }
    }

    fun importLocalTracks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val contentResolver = getApplication<Application>().contentResolver
        uris.forEach { uri ->
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }

        viewModelScope.launch {
            repository.addImportedUris(uris)
            val existingIds = _uiState.value.tracks.map { it.id }.toSet()
            val newTracks = uris.mapNotNull { uri ->
                repository.loadLocalTrackFromUri(uri.toString())
            }.filter { it.id !in existingIds }

            if (newTracks.isNotEmpty()) {
                val updatedTracks = _uiState.value.tracks + newTracks
                val usingFullLibrary = _uiState.value.activePlaylistId == null
                _uiState.update {
                    it.copy(
                        tracks = updatedTracks,
                        queueTracks = if (usingFullLibrary) updatedTracks else it.queueTracks,
                        errorMessage = null
                    )
                }
                if (usingFullLibrary) {
                    mediaController?.addMediaItems(newTracks.map { it.toMediaItem() })
                }
                selectTrackFromLibrary(newTracks.first().id)
            }
        }
    }

    fun removeLocalTrack(track: Track) {
        if (!track.isLocalImport) return
        viewModelScope.launch {
            repository.removeImportedUri(track.uriString)
            val currentList = _uiState.value.tracks
            val updatedList = currentList.filterNot { it.id == track.id }
            val currentQueue = _uiState.value.queueTracks
            val removeQueueIdx = currentQueue.indexOfFirst { it.id == track.id }
            val updatedQueue = currentQueue.filterNot { it.id == track.id }

            if (removeQueueIdx >= 0) {
                mediaController?.removeMediaItem(removeQueueIdx)
            }
            val nextIndex = _uiState.value.currentIndex.coerceIn(0, (updatedQueue.size - 1).coerceAtLeast(0))
            _uiState.update {
                it.copy(
                    tracks = updatedList,
                    queueTracks = updatedQueue,
                    currentTrack = updatedQueue.getOrNull(nextIndex),
                    currentIndex = nextIndex
                )
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        AudioEffectsController.setEnabled(enabled)
        persistEqualizerState()
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        AudioEffectsController.setBandLevel(bandIndex, levelMb)
        persistEqualizerState()
    }

    fun applyEqualizerProfile(profileId: String) {
        AudioEffectsController.applyProfile(profileId)
        persistEqualizerState()
    }

    fun setBassBoostStrength(strength: Int) {
        AudioEffectsController.setBassBoostStrength(strength)
        persistEqualizerState()
    }

    fun setVirtualizerStrength(strength: Int) {
        AudioEffectsController.setVirtualizerStrength(strength)
        persistEqualizerState()
    }

    fun resetEqualizer() {
        AudioEffectsController.resetToFlat()
        persistEqualizerState()
    }

    private fun persistEqualizerState() {
        val eq = AudioEffectsController.state.value
        viewModelScope.launch {
            repository.saveEqualizerSettings(
                enabled = eq.isEnabled,
                profileId = eq.activeProfileId,
                bandLevelsMb = eq.bands.map { it.levelMb },
                bassBoostStrength = eq.bassBoostStrength,
                virtualizerStrength = eq.virtualizerStrength
            )
        }
    }

    private fun computeNextTrackTitle(
        controller: MediaController?,
        queue: List<Track>,
        currentIndex: Int
    ): String? {
        if (queue.isEmpty()) return null
        if (controller != null && !controller.currentTimeline.isEmpty) {
            val nextIdx = controller.nextMediaItemIndex
            if (nextIdx != C.INDEX_UNSET && nextIdx in queue.indices) {
                val t = queue[nextIdx]
                return "${t.title} · ${t.artist}"
            }
        }
        val fallbackIdx = (currentIndex + 1) % queue.size
        val fallback = queue.getOrNull(fallbackIdx) ?: return null
        return "${fallback.title} · ${fallback.artist}"
    }

    private fun startPositionTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                if (!isUserScrubbing) {
                    syncProgressFromPlayer()
                }
                delay(200L)
            }
        }
    }

    private fun stopPositionTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun syncProgressFromPlayer() {
        val controller = mediaController ?: return
        val queue = _uiState.value.queueTracks
        val controllerMediaId = controller.currentMediaItem?.mediaId
        val currentStateTrack = _uiState.value.currentTrack

        if (controllerMediaId != null && controllerMediaId != currentStateTrack?.id) {
            val idx = controller.currentMediaItemIndex
            val matchedTrack = queue.getOrNull(idx)?.takeIf { it.id == controllerMediaId }
                ?: queue.firstOrNull { it.id == controllerMediaId }
            if (matchedTrack != null) {
                val resolvedIdx = queue.indexOf(matchedTrack).coerceAtLeast(0)
                val safeDur = controller.duration.takeIf { it > 0L } ?: matchedTrack.durationMs
                val safePos = controller.currentPosition.coerceIn(0L, safeDur.coerceAtLeast(0L))
                _uiState.update {
                    it.copy(
                        currentTrack = matchedTrack,
                        currentIndex = resolvedIdx,
                        nextTrackTitle = computeNextTrackTitle(controller, queue, resolvedIdx),
                        positionMs = safePos,
                        durationMs = safeDur,
                        isPlaying = controller.isPlaying,
                        errorMessage = null
                    )
                }
                viewModelScope.launch {
                    repository.saveLastTrackId(matchedTrack.id)
                }
                return
            }
        }

        val duration = controller.duration.takeIf { it > 0L }
            ?: currentStateTrack?.durationMs
            ?: 0L
        val position = controller.currentPosition.coerceIn(0L, duration.coerceAtLeast(0L))
        _uiState.update {
            it.copy(
                positionMs = position,
                durationMs = duration
            )
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun RepeatModeState.toPlayerRepeatMode(): Int = when (this) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
    }

    override fun onCleared() {
        stopPositionTicker()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
