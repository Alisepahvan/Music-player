package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlayerUiState
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersistentMiniPlayerScaffold(
    uiState: PlayerUiState,
    showMiniPlayer: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipForwardClick: () -> Unit,
    onSkipBackwardClick: () -> Unit,
    onScrubFinish: (Long) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit
) {
    val currentTrack = uiState.currentTrack
    if (!showMiniPlayer || currentTrack == null) {
        Box(modifier = modifier) {
            content(PaddingValues(0.dp))
        }
        return
    }

    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val peekHeight = 104.dp + navBottomPadding

    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val coroutineScope = rememberCoroutineScope()
    val isExpanded = sheetState.targetValue == SheetValue.Expanded ||
        sheetState.currentValue == SheetValue.Expanded

    if (isExpanded) {
        BackHandler {
            coroutineScope.launch { sheetState.partialExpand() }
        }
    }

    val targetAccent = Color(currentTrack.accentColorHex)
    val targetSecondary = Color(currentTrack.secondaryColorHex)
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 450),
        label = "mini_accent"
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 450),
        label = "mini_secondary"
    )

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        modifier = modifier,
        sheetPeekHeight = peekHeight,
        containerColor = MaterialTheme.colorScheme.background,
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetContentColor = MaterialTheme.colorScheme.onSurface,
        sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        sheetShadowElevation = 16.dp,
        sheetTonalElevation = 8.dp,
        sheetDragHandle = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        coroutineScope.launch {
                            if (isExpanded) sheetState.partialExpand() else sheetState.expand()
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val durationMs = uiState.durationMs.coerceAtLeast(1L)
                val progressFraction = (uiState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

                // Top linear playback progress strip spanning the persistent sheet
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .height(3.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accentColor, secondaryColor)
                                )
                            )
                            .testTag("mini_player_progress_bar")
                    )
                }

                Spacer(modifier = Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        .testTag("mini_player_drag_handle")
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        sheetContent = {
            PersistentMiniPlayerSheetContent(
                uiState = uiState,
                currentTrack = currentTrack,
                isExpanded = isExpanded,
                accentColor = accentColor,
                secondaryColor = secondaryColor,
                onToggleExpand = {
                    coroutineScope.launch {
                        if (isExpanded) sheetState.partialExpand() else sheetState.expand()
                    }
                },
                onPlayPauseClick = onPlayPauseClick,
                onSkipForwardClick = onSkipForwardClick,
                onSkipBackwardClick = onSkipBackwardClick,
                onScrubFinish = onScrubFinish,
                onToggleFavorite = onToggleFavorite,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onOpenQueue = onOpenQueue,
                onOpenFullPlayer = onOpenFullPlayer
            )
        },
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersistentMiniPlayerSheetContent(
    uiState: PlayerUiState,
    currentTrack: Track,
    isExpanded: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    onToggleExpand: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSkipForwardClick: () -> Unit,
    onSkipBackwardClick: () -> Unit,
    onScrubFinish: (Long) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenFullPlayer: () -> Unit
) {
    val durationMs = uiState.durationMs.coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValueMs by remember { mutableFloatStateOf(0f) }
    val displayedPositionMs = if (isScrubbing) {
        scrubValueMs.toLong()
    } else {
        uiState.positionMs.coerceIn(0L, durationMs)
    }
    val isFavorite = currentTrack.id in uiState.favoriteIds

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
            .testTag("mini_player_bar")
    ) {
        // Persistent Peek Row (always visible at the bottom of Library & Equalizer)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenFullPlayer)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .testTag("mini_player_track_info"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackThumbnail(track = currentTrack, sizeDp = 46)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentTrack.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .basicMarquee()
                            .testTag("mini_player_title")
                    )
                    val subtitle = buildString {
                        append(currentTrack.artist)
                        uiState.activePlaylistName?.let { append(" · $it") }
                        append(" · ")
                        append(formatDurationMs(displayedPositionMs))
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("mini_player_subtitle")
                    )
                }
            }

            IconButton(
                onClick = onSkipBackwardClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_player_skip_prev")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_skip_backward),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            FilledTonalIconButton(
                onClick = onPlayPauseClick,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_player_play_pause")
            ) {
                Icon(
                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (uiState.isPlaying) {
                        stringResource(R.string.cd_pause)
                    } else {
                        stringResource(R.string.cd_play)
                    },
                    modifier = Modifier.size(26.dp)
                )
            }

            IconButton(
                onClick = onSkipForwardClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_player_skip_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.cd_skip_forward),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_player_expand_toggle")
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = if (isExpanded) {
                        stringResource(R.string.cd_collapse_mini_player)
                    } else {
                        stringResource(R.string.cd_expand_mini_player)
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Expanded Quick-Control Drawer inside the Persistent Bottom Sheet
        if (isExpanded) {
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .testTag("mini_sheet_expanded_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackThumbnail(track = currentTrack, sizeDp = 56)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack.album,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onToggleFavorite(currentTrack.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_sheet_favorite")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Interactive seek slider inside expanded bottom sheet
                    Slider(
                        value = displayedPositionMs.toFloat(),
                        onValueChange = { pos ->
                            isScrubbing = true
                            scrubValueMs = pos
                        },
                        onValueChangeFinished = {
                            val finalPos = scrubValueMs.toLong().coerceIn(0L, durationMs)
                            isScrubbing = false
                            onScrubFinish(finalPos)
                        },
                        valueRange = 0f..durationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mini_sheet_progress_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(displayedPositionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Secondary Playback Modes & Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_sheet_shuffle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.cd_shuffle),
                                tint = if (uiState.shuffleEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val repeatActive = uiState.repeatMode != RepeatModeState.OFF
                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_sheet_repeat")
                        ) {
                            Icon(
                                imageVector = if (uiState.repeatMode == RepeatModeState.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = stringResource(R.string.cd_repeat),
                                tint = if (repeatActive) secondaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = onOpenQueue,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_sheet_open_queue")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = stringResource(R.string.cd_open_queue),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                onToggleExpand()
                                onOpenFullPlayer()
                            },
                            modifier = Modifier.testTag("mini_sheet_open_full_player")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.open_full_player))
                        }
                    }
                }
            }
        }
    }
}
