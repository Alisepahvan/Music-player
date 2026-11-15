package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.ShareHelper
import com.example.model.AppDestination
import com.example.model.Playlist
import com.example.model.Track
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.AudioOptionsSheet
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.PersistentMiniPlayerScaffold
import com.example.ui.components.PickSongsForPlaylistSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.RenamePlaylistDialog
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.viewmodel.MusicViewModel

@Composable
fun SonoraApp(
    viewModel: MusicViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showQueueSheet by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var trackForAddToPlaylist by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var preselectedTrackForNewPlaylist by remember { mutableStateOf<String?>(null) }
    var playlistForAddSongsId by remember { mutableStateOf<String?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Playback proceeds regardless; notification appears if granted */ }
    )

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importLocalTracks(uris)
            }
        }
    )

    val launchAudioPicker = {
        audioPickerLauncher.launch(arrayOf("audio/*"))
    }

    val handlePlayPauseWithNotificationPermission = {
        if (!askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.togglePlayPause()
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTwoPane = maxWidth >= 840.dp

            if (isTwoPane) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NowPlayingScreen(
                        uiState = uiState,
                        showLibraryButton = false,
                        onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                        onSkipForwardClick = viewModel::skipForward,
                        onSkipBackwardClick = viewModel::skipBackward,
                        onSeekForward10s = { viewModel.seekForwardBy(10_000L) },
                        onSeekBackward10s = { viewModel.seekBackwardBy(10_000L) },
                        onScrubStart = viewModel::onScrubStart,
                        onScrubChange = viewModel::onScrubChange,
                        onScrubFinish = viewModel::onScrubFinish,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { track -> trackForAddToPlaylist = track },
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onOpenLibrary = {},
                        onOpenQueue = { showQueueSheet = true },
                        onOpenEqualizer = {
                            val next = if (uiState.currentDestination == AppDestination.EQUALIZER) {
                                AppDestination.LIBRARY
                            } else {
                                AppDestination.EQUALIZER
                            }
                            viewModel.navigateTo(next)
                        },
                        onOpenOptions = { showOptionsSheet = true },
                        modifier = Modifier.weight(0.54f)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    )

                    if (uiState.currentDestination == AppDestination.EQUALIZER) {
                        EqualizerScreen(
                            uiState = uiState,
                            showBackButton = true,
                            onBack = { viewModel.navigateTo(AppDestination.LIBRARY) },
                            onToggleEnabled = viewModel::setEqualizerEnabled,
                            onBandLevelChange = viewModel::setEqualizerBandLevel,
                            onSelectProfile = viewModel::applyEqualizerProfile,
                            onBassBoostChange = viewModel::setBassBoostStrength,
                            onVirtualizerChange = viewModel::setVirtualizerStrength,
                            onReset = viewModel::resetEqualizer,
                            onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                            onSkipForwardClick = viewModel::skipForward,
                            modifier = Modifier.weight(0.46f)
                        )
                    } else {
                        LibraryScreen(
                            uiState = uiState,
                            isTwoPane = true,
                            onSelectTrack = viewModel::selectTrackFromLibrary,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddTrackToPlaylist = { track -> trackForAddToPlaylist = track },
                            onTabChange = viewModel::setLibraryTab,
                            onFilterChange = viewModel::setLibraryFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onImportAudio = launchAudioPicker,
                            onRemoveLocalTrack = viewModel::removeLocalTrack,
                            onOpenCreatePlaylist = {
                                preselectedTrackForNewPlaylist = null
                                showCreatePlaylistDialog = true
                            },
                            onOpenPlaylistDetail = viewModel::openPlaylistDetail,
                            onPlayPlaylist = viewModel::playPlaylist,
                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                            onMoveTrackInPlaylist = viewModel::moveTrackInPlaylist,
                            onOpenAddSongsToPlaylist = { playlist -> playlistForAddSongsId = playlist.id },
                            onRequestRenamePlaylist = { playlist -> playlistToRename = playlist },
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onBackToPlayer = {},
                            onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                            onSkipForwardClick = viewModel::skipForward,
                            modifier = Modifier.weight(0.46f)
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = uiState.currentDestination == AppDestination.NOW_PLAYING,
                    transitionSpec = {
                        if (!targetState) {
                            (slideInVertically { it / 6 } + fadeIn()) togetherWith fadeOut()
                        } else {
                            fadeIn() togetherWith (slideOutVertically { it / 6 } + fadeOut())
                        }
                    },
                    label = "player_shell_transition"
                ) { isNowPlaying ->
                    if (isNowPlaying) {
                        NowPlayingScreen(
                            uiState = uiState,
                            showLibraryButton = true,
                            onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                            onSkipForwardClick = viewModel::skipForward,
                            onSkipBackwardClick = viewModel::skipBackward,
                            onSeekForward10s = { viewModel.seekForwardBy(10_000L) },
                            onSeekBackward10s = { viewModel.seekBackwardBy(10_000L) },
                            onScrubStart = viewModel::onScrubStart,
                            onScrubChange = viewModel::onScrubChange,
                            onScrubFinish = viewModel::onScrubFinish,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { track -> trackForAddToPlaylist = track },
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onOpenLibrary = { viewModel.navigateTo(AppDestination.LIBRARY) },
                            onOpenQueue = { showQueueSheet = true },
                            onOpenEqualizer = { viewModel.navigateTo(AppDestination.EQUALIZER) },
                            onOpenOptions = { showOptionsSheet = true }
                        )
                    } else {
                        PersistentMiniPlayerScaffold(
                            uiState = uiState,
                            showMiniPlayer = true,
                            onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                            onSkipForwardClick = viewModel::skipForward,
                            onSkipBackwardClick = viewModel::skipBackward,
                            onScrubFinish = viewModel::onScrubFinish,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onOpenQueue = { showQueueSheet = true },
                            onOpenFullPlayer = { viewModel.navigateTo(AppDestination.NOW_PLAYING) }
                        ) { sheetPadding ->
                            AnimatedContent(
                                targetState = uiState.currentDestination,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "sub_destination_transition"
                            ) { subDestination ->
                                when (subDestination) {
                                    AppDestination.EQUALIZER -> {
                                        EqualizerScreen(
                                            uiState = uiState,
                                            showBackButton = true,
                                            onBack = { viewModel.navigateTo(AppDestination.NOW_PLAYING) },
                                            onToggleEnabled = viewModel::setEqualizerEnabled,
                                            onBandLevelChange = viewModel::setEqualizerBandLevel,
                                            onSelectProfile = viewModel::applyEqualizerProfile,
                                            onBassBoostChange = viewModel::setBassBoostStrength,
                                            onVirtualizerChange = viewModel::setVirtualizerStrength,
                                            onReset = viewModel::resetEqualizer,
                                            onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                                            onSkipForwardClick = viewModel::skipForward,
                                            showMiniPlayer = false,
                                            bottomOverlayPadding = sheetPadding.calculateBottomPadding()
                                        )
                                    }
                                    else -> {
                                        LibraryScreen(
                                            uiState = uiState,
                                            isTwoPane = false,
                                            onSelectTrack = viewModel::selectTrackFromLibrary,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onAddTrackToPlaylist = { track -> trackForAddToPlaylist = track },
                                            onTabChange = viewModel::setLibraryTab,
                                            onFilterChange = viewModel::setLibraryFilter,
                                            onSearchQueryChange = viewModel::setSearchQuery,
                                            onImportAudio = launchAudioPicker,
                                            onRemoveLocalTrack = viewModel::removeLocalTrack,
                                            onOpenCreatePlaylist = {
                                                preselectedTrackForNewPlaylist = null
                                                showCreatePlaylistDialog = true
                                            },
                                            onOpenPlaylistDetail = viewModel::openPlaylistDetail,
                                            onPlayPlaylist = viewModel::playPlaylist,
                                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                            onMoveTrackInPlaylist = viewModel::moveTrackInPlaylist,
                                            onOpenAddSongsToPlaylist = { playlist -> playlistForAddSongsId = playlist.id },
                                            onRequestRenamePlaylist = { playlist -> playlistToRename = playlist },
                                            onDeletePlaylist = viewModel::deletePlaylist,
                                            onBackToPlayer = { viewModel.navigateTo(AppDestination.NOW_PLAYING) },
                                            onPlayPauseClick = handlePlayPauseWithNotificationPermission,
                                            onSkipForwardClick = viewModel::skipForward,
                                            onSkipBackwardClick = viewModel::skipBackward,
                                            onScrubFinish = viewModel::onScrubFinish,
                                            onToggleShuffle = viewModel::toggleShuffle,
                                            onCycleRepeat = viewModel::cycleRepeatMode,
                                            onOpenQueue = { showQueueSheet = true },
                                            showMiniPlayer = false,
                                            bottomOverlayPadding = sheetPadding.calculateBottomPadding()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val accentColor = Color(uiState.currentTrack?.accentColorHex ?: 0xFFF5A623L)

    if (showQueueSheet) {
        QueueBottomSheet(
            tracks = uiState.queueTracks,
            currentTrackId = uiState.currentTrack?.id,
            activePlaylistName = uiState.activePlaylistName,
            shuffleEnabled = uiState.shuffleEnabled,
            repeatMode = uiState.repeatMode,
            isPlaying = uiState.isPlaying,
            accentColor = accentColor,
            onSelectTrack = viewModel::selectTrackInActiveQueue,
            onImportAudio = launchAudioPicker,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showOptionsSheet) {
        AudioOptionsSheet(
            shuffleEnabled = uiState.shuffleEnabled,
            repeatMode = uiState.repeatMode,
            playbackSpeed = uiState.playbackSpeed,
            sleepTimerMinutesRemaining = uiState.sleepTimerMinutesRemaining,
            crossfadeDurationSec = uiState.crossfadeDurationSec,
            accentColor = accentColor,
            onSetShuffle = viewModel::setShuffle,
            onSetRepeatMode = viewModel::setRepeatMode,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onSelectSleepTimer = viewModel::setSleepTimer,
            onSelectCrossfadeSec = viewModel::setCrossfadeDurationSec,
            onOpenEqualizer = { viewModel.navigateTo(AppDestination.EQUALIZER) },
            onShareCurrentTrack = uiState.currentTrack?.let { track ->
                { ShareHelper.shareTrackAudio(context, track) }
            },
            onDismiss = { showOptionsSheet = false }
        )
    }

    trackForAddToPlaylist?.let { track ->
        AddToPlaylistSheet(
            track = track,
            playlists = uiState.playlists,
            accentColor = accentColor,
            onToggleTrackInPlaylist = viewModel::toggleTrackInPlaylist,
            onRequestCreatePlaylist = { requestedTrack ->
                preselectedTrackForNewPlaylist = requestedTrack.id
                showCreatePlaylistDialog = true
            },
            onDismiss = { trackForAddToPlaylist = null }
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            availableTracks = uiState.tracks,
            preselectedTrackId = preselectedTrackForNewPlaylist,
            accentColor = accentColor,
            onCreate = { name, selectedIds ->
                viewModel.createPlaylist(
                    name = name,
                    initialTrackIds = selectedIds,
                    openAfterCreate = preselectedTrackForNewPlaylist == null
                )
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    playlistForAddSongsId?.let { plId ->
        val playlist = uiState.playlists.firstOrNull { it.id == plId }
        if (playlist != null) {
            PickSongsForPlaylistSheet(
                playlist = playlist,
                allTracks = uiState.tracks,
                accentColor = accentColor,
                onAddTracks = viewModel::addTracksToPlaylist,
                onDismiss = { playlistForAddSongsId = null }
            )
        } else {
            playlistForAddSongsId = null
        }
    }

    playlistToRename?.let { playlist ->
        RenamePlaylistDialog(
            currentName = playlist.name,
            accentColor = accentColor,
            onRename = { newName ->
                viewModel.renamePlaylist(playlist.id, newName)
            },
            onDismiss = { playlistToRename = null }
        )
    }
}
