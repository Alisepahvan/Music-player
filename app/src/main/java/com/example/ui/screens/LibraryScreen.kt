package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LibraryFilter
import com.example.model.LibraryTab
import com.example.model.PlayerUiState
import com.example.model.Playlist
import com.example.model.Track
import com.example.ui.components.PersistentMiniPlayerScaffold
import com.example.ui.components.TrackThumbnail
import com.example.ui.util.formatDurationMs

@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    isTwoPane: Boolean,
    onSelectTrack: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    onTabChange: (LibraryTab) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onImportAudio: () -> Unit,
    onRemoveLocalTrack: (Track) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onOpenPlaylistDetail: (String?) -> Unit,
    onPlayPlaylist: (playlistId: String, startTrackId: String?, shuffle: Boolean) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, trackId: String) -> Unit,
    onMoveTrackInPlaylist: (playlistId: String, fromIndex: Int, toIndex: Int) -> Unit,
    onOpenAddSongsToPlaylist: (Playlist) -> Unit,
    onRequestRenamePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onBackToPlayer: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSkipForwardClick: () -> Unit,
    onSkipBackwardClick: () -> Unit = {},
    onScrubFinish: (Long) -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    showMiniPlayer: Boolean = true,
    bottomOverlayPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val selectedPlaylist = remember(uiState.playlists, uiState.selectedPlaylistId) {
        uiState.selectedPlaylistId?.let { id -> uiState.playlists.firstOrNull { it.id == id } }
    }

    if (selectedPlaylist != null) {
        BackHandler {
            onOpenPlaylistDetail(null)
        }
    } else if (!isTwoPane) {
        BackHandler(onBack = onBackToPlayer)
    }

    val activeAccent = Color(uiState.currentTrack?.accentColorHex ?: 0xFFF5A623L)

    PersistentMiniPlayerScaffold(
        uiState = uiState,
        showMiniPlayer = showMiniPlayer && !isTwoPane,
        onPlayPauseClick = onPlayPauseClick,
        onSkipForwardClick = onSkipForwardClick,
        onSkipBackwardClick = onSkipBackwardClick,
        onScrubFinish = onScrubFinish,
        onToggleFavorite = onToggleFavorite,
        onToggleShuffle = onToggleShuffle,
        onCycleRepeat = onCycleRepeat,
        onOpenQueue = onOpenQueue,
        onOpenFullPlayer = onBackToPlayer,
        modifier = modifier
    ) { sheetPadding ->
        val effectiveBottomPadding = maxOf(sheetPadding.calculateBottomPadding(), bottomOverlayPadding)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .then(
                    if (effectiveBottomPadding > 0.dp) {
                        Modifier.padding(bottom = effectiveBottomPadding)
                    } else {
                        Modifier.navigationBarsPadding()
                    }
                )
        ) {
        if (selectedPlaylist != null) {
            PlaylistDetailContent(
                playlist = selectedPlaylist,
                allTracks = uiState.tracks,
                currentTrackId = uiState.currentTrack?.id,
                activePlaylistId = uiState.activePlaylistId,
                isPlaying = uiState.isPlaying,
                accentColor = activeAccent,
                onBack = { onOpenPlaylistDetail(null) },
                onPlayInOrder = { startId ->
                    onPlayPlaylist(selectedPlaylist.id, startId, false)
                    if (!isTwoPane) onBackToPlayer()
                },
                onShufflePlay = {
                    onPlayPlaylist(selectedPlaylist.id, null, true)
                    if (!isTwoPane) onBackToPlayer()
                },
                onAddSongs = { onOpenAddSongsToPlaylist(selectedPlaylist) },
                onRename = { onRequestRenamePlaylist(selectedPlaylist) },
                onDelete = { onDeletePlaylist(selectedPlaylist.id) },
                onRemoveTrack = { trackId ->
                    onRemoveTrackFromPlaylist(selectedPlaylist.id, trackId)
                },
                onMoveTrack = { fromIdx, toIdx ->
                    onMoveTrackInPlaylist(selectedPlaylist.id, fromIdx, toIdx)
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            // Library Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isTwoPane) {
                        IconButton(
                            onClick = onBackToPlayer,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .testTag("back_to_player_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back_to_player),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                    }
                    Column {
                        Text(
                            text = if (uiState.libraryTab == LibraryTab.PLAYLISTS) {
                                stringResource(R.string.playlists_title)
                            } else {
                                stringResource(R.string.library_title)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.libraryTab == LibraryTab.PLAYLISTS) {
                                "${uiState.playlists.size} ${if (uiState.playlists.size == 1) "playlist" else "playlists"}"
                            } else {
                                "${uiState.tracks.size} tracks ready"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (uiState.libraryTab == LibraryTab.PLAYLISTS) {
                    FilledTonalButton(
                        onClick = onOpenCreatePlaylist,
                        modifier = Modifier.testTag("create_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.create_playlist))
                    }
                } else {
                    FilledTonalButton(
                        onClick = onImportAudio,
                        modifier = Modifier.testTag("library_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.import_audio))
                    }
                }
            }

            // Segmented Switch: Tracks | Playlists
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                SegmentedButton(
                    selected = uiState.libraryTab == LibraryTab.TRACKS,
                    onClick = { onTabChange(LibraryTab.TRACKS) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = activeAccent,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("tab_tracks")
                ) {
                    Text("Tracks (${uiState.tracks.size})")
                }
                SegmentedButton(
                    selected = uiState.libraryTab == LibraryTab.PLAYLISTS,
                    onClick = { onTabChange(LibraryTab.PLAYLISTS) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = activeAccent,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("tab_playlists")
                ) {
                    Text("Playlists (${uiState.playlists.size})")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LibrarySearchBar(
                query = uiState.searchQuery,
                accentColor = activeAccent,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            when (uiState.libraryTab) {
                LibraryTab.TRACKS -> {
                    TracksTabContent(
                        uiState = uiState,
                        isTwoPane = isTwoPane,
                        activeAccent = activeAccent,
                        onFilterChange = onFilterChange,
                        onClearSearch = { onSearchQueryChange("") },
                        onSelectTrack = { trackId ->
                            onSelectTrack(trackId)
                            if (!isTwoPane) onBackToPlayer()
                        },
                        onToggleFavorite = onToggleFavorite,
                        onAddTrackToPlaylist = onAddTrackToPlaylist,
                        onRemoveLocalTrack = onRemoveLocalTrack,
                        modifier = Modifier.weight(1f)
                    )
                }

                LibraryTab.PLAYLISTS -> {
                    PlaylistsTabContent(
                        playlists = uiState.playlists,
                        allTracks = uiState.tracks,
                        searchQuery = uiState.searchQuery,
                        activePlaylistId = uiState.activePlaylistId,
                        accentColor = activeAccent,
                        onOpenPlaylist = { playlistId -> onOpenPlaylistDetail(playlistId) },
                        onPlayPlaylist = { playlistId ->
                            onPlayPlaylist(playlistId, null, false)
                            if (!isTwoPane) onBackToPlayer()
                        },
                        onDeletePlaylist = onDeletePlaylist,
                        onCreatePlaylist = onOpenCreatePlaylist,
                        onClearSearch = { onSearchQueryChange("") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun LibrarySearchBar(
    query: String,
    accentColor: Color,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.testTag("library_search_bar"),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = {
            Text(
                text = stringResource(R.string.search_library_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (query.isNotEmpty()) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("library_search_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            cursorColor = accentColor,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun TracksTabContent(
    uiState: PlayerUiState,
    isTwoPane: Boolean,
    activeAccent: Color,
    onFilterChange: (LibraryFilter) -> Unit,
    onClearSearch: () -> Unit,
    onSelectTrack: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    onRemoveLocalTrack: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val trimmedQuery = remember(uiState.searchQuery) { uiState.searchQuery.trim() }
    val filteredTracks = remember(
        uiState.tracks,
        uiState.favoriteIds,
        uiState.libraryFilter,
        trimmedQuery
    ) {
        val byCategory = when (uiState.libraryFilter) {
            LibraryFilter.ALL -> uiState.tracks
            LibraryFilter.FAVORITES -> uiState.tracks.filter { it.id in uiState.favoriteIds }
            LibraryFilter.LOCAL -> uiState.tracks.filter { it.isLocalImport }
        }
        if (trimmedQuery.isEmpty()) {
            byCategory
        } else {
            byCategory.filter { track ->
                track.matchesSearchQuery(trimmedQuery)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryFilterChip(
                label = "All",
                selected = uiState.libraryFilter == LibraryFilter.ALL,
                accentColor = activeAccent,
                onClick = { onFilterChange(LibraryFilter.ALL) }
            )
            LibraryFilterChip(
                label = "Favorites",
                selected = uiState.libraryFilter == LibraryFilter.FAVORITES,
                accentColor = activeAccent,
                onClick = { onFilterChange(LibraryFilter.FAVORITES) }
            )
            LibraryFilterChip(
                label = "Local Files",
                selected = uiState.libraryFilter == LibraryFilter.LOCAL,
                accentColor = activeAccent,
                onClick = { onFilterChange(LibraryFilter.LOCAL) }
            )
            if (trimmedQuery.isNotEmpty()) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${filteredTracks.size} ${if (filteredTracks.size == 1) "match" else "matches"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = activeAccent,
                    modifier = Modifier.testTag("search_results_count")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (trimmedQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No matches for \"$trimmedQuery\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("library_search_empty_state")
                        )
                        Text(
                            text = "Try searching another song title, artist, or album.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onClearSearch,
                            modifier = Modifier.testTag("clear_search_empty_button")
                        ) {
                            Text("Clear Search")
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = when (uiState.libraryFilter) {
                                LibraryFilter.FAVORITES -> "No favorites yet"
                                LibraryFilter.LOCAL -> "No imported local tracks"
                                LibraryFilter.ALL -> "Your library is empty"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (uiState.libraryFilter) {
                                LibraryFilter.FAVORITES -> "Tap the heart on any song to bookmark it here."
                                LibraryFilter.LOCAL -> "Tap Import Audio above to add MP3, WAV, FLAC, or M4A files from your device."
                                LibraryFilter.ALL -> "Import audio files from your device to begin listening."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTracks, key = { it.id }) { track ->
                    val isCurrent = track.id == uiState.currentTrack?.id
                    val isFav = track.id in uiState.favoriteIds
                    val trackAccent = Color(track.accentColorHex)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isCurrent) {
                                    trackAccent.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) trackAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.05f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectTrack(track.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("library_track_${track.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackThumbnail(track = track, sizeDp = 54)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) trackAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${track.artist} · ${track.album} · ${formatDurationMs(track.durationMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isCurrent && uiState.isPlaying) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = "Playing",
                                tint = trackAccent,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { onAddTrackToPlaylist(track) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("track_add_to_playlist_${track.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = stringResource(R.string.cd_add_to_playlist),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = { onToggleFavorite(track.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (track.isLocalImport) {
                            IconButton(
                                onClick = { onRemoveLocalTrack(track) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove imported track",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTabContent(
    playlists: List<Playlist>,
    allTracks: List<Track>,
    searchQuery: String,
    activePlaylistId: String?,
    accentColor: Color,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }
    val trimmedQuery = remember(searchQuery) { searchQuery.trim() }
    val filteredPlaylists = remember(playlists, trackMap, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            playlists
        } else {
            playlists.filter { playlist ->
                playlist.name.contains(trimmedQuery, ignoreCase = true) ||
                    playlist.trackIds.any { id ->
                        trackMap[id]?.matchesSearchQuery(trimmedQuery) == true
                    }
            }
        }
    }

    if (playlists.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.8f),
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = "Create Your First Playlist",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Organize songs in custom order, play them sequentially, or shuffle the whole mix.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onCreatePlaylist,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("empty_create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Playlist")
                }
            }
        }
    } else if (filteredPlaylists.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SearchOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "No playlists match \"$trimmedQuery\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("library_search_empty_state")
                )
                Text(
                    text = "Try searching another playlist, song, artist, or album.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onClearSearch,
                    modifier = Modifier.testTag("clear_search_empty_button")
                ) {
                    Text("Clear Search")
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredPlaylists, key = { it.id }) { playlist ->
                val resolvedTracks = playlist.trackIds.mapNotNull { trackMap[it] }
                val totalDuration = resolvedTracks.sumOf { it.durationMs }
                val leadTrack = resolvedTracks.firstOrNull()
                val isActive = playlist.id == activePlaylistId

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isActive) accentColor.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isActive) accentColor.copy(alpha = 0.45f)
                            else Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { onOpenPlaylist(playlist.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("playlist_card_${playlist.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadTrack != null) {
                        TrackThumbnail(track = leadTrack, sizeDp = 56)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = accentColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${resolvedTracks.size} ${if (resolvedTracks.size == 1) "song" else "songs"} · ${formatDurationMs(totalDuration)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (resolvedTracks.isNotEmpty()) {
                        IconButton(
                            onClick = { onPlayPlaylist(playlist.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quick_play_playlist_${playlist.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play ${playlist.name} in order",
                                tint = accentColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onDeletePlaylist(playlist.id) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_playlist_${playlist.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${playlist.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    playlist: Playlist,
    allTracks: List<Track>,
    currentTrackId: String?,
    activePlaylistId: String?,
    isPlaying: Boolean,
    accentColor: Color,
    onBack: () -> Unit,
    onPlayInOrder: (startTrackId: String?) -> Unit,
    onShufflePlay: () -> Unit,
    onAddSongs: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRemoveTrack: (String) -> Unit,
    onMoveTrack: (fromIndex: Int, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }
    val orderedTracks = remember(playlist.trackIds, trackMap) {
        playlist.trackIds.mapNotNull { trackMap[it] }
    }
    val totalDuration = orderedTracks.sumOf { it.durationMs }

    Column(modifier = modifier.fillMaxWidth()) {
        // Detail Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .testTag("playlist_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to playlists",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("playlist_detail_title")
                    )
                    Text(
                        text = "${orderedTracks.size} ${if (orderedTracks.size == 1) "song" else "songs"} · ${formatDurationMs(totalDuration)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onRename,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("rename_playlist_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Rename playlist",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_playlist_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete playlist",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Action Controls: Play in Order | Shuffle Play | Add Songs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onPlayInOrder(null) },
                enabled = orderedTracks.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("play_playlist_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.play_in_order), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            FilledTonalButton(
                onClick = onShufflePlay,
                enabled = orderedTracks.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("shuffle_playlist_button")
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.shuffle_play), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onAddSongs,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("playlist_add_songs_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.add_songs))
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (orderedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Playlist is empty",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap Add Songs above to build your custom track order.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(orderedTracks, key = { _, track -> track.id }) { index, track ->
                    val isCurrent = playlist.id == activePlaylistId && track.id == currentTrackId

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isCurrent) accentColor.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) accentColor.copy(alpha = 0.45f)
                                else Color.White.copy(alpha = 0.05f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onPlayInOrder(track.id) }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("playlist_song_${track.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isCurrent) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(24.dp)
                        )

                        TrackThumbnail(track = track, sizeDp = 48)
                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) accentColor else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} · ${formatDurationMs(track.durationMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isCurrent && isPlaying) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = "Playing",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (index > 0) {
                            IconButton(
                                onClick = { onMoveTrack(index, index - 1) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Move up",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (index < orderedTracks.lastIndex) {
                            IconButton(
                                onClick = { onMoveTrack(index, index + 1) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Move down",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { onRemoveTrack(track.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("remove_from_playlist_${track.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${track.title} from playlist",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accentColor,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}

private fun Track.matchesSearchQuery(query: String): Boolean {
    return title.contains(query, ignoreCase = true) ||
        artist.contains(query, ignoreCase = true) ||
        album.contains(query, ignoreCase = true)
}
