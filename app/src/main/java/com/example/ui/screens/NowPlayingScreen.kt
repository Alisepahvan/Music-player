package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.EqualizerState
import com.example.model.PlayerUiState
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.ui.components.AlbumArtworkCard
import com.example.ui.components.AudioSpectrumBar
import com.example.ui.util.formatDurationMs

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NowPlayingScreen(
    uiState: PlayerUiState,
    showLibraryButton: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipForwardClick: () -> Unit,
    onSkipBackwardClick: () -> Unit,
    onSeekForward10s: () -> Unit,
    onSeekBackward10s: () -> Unit,
    onScrubStart: () -> Unit,
    onScrubChange: (Long) -> Unit,
    onScrubFinish: (Long) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTrack = uiState.currentTrack
    val targetAccent = Color(currentTrack?.accentColorHex ?: 0xFFF5A623L)
    val targetSecondary = Color(currentTrack?.secondaryColorHex ?: 0xFF2EE6C5L)

    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 650),
        label = "accent_anim"
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 650),
        label = "secondary_anim"
    )

    val bgColor = MaterialTheme.colorScheme.background
    val isFavorite = currentTrack != null && currentTrack.id in uiState.favoriteIds

    val fallbackNextTrack = remember(uiState.queueTracks, uiState.currentIndex) {
        if (uiState.queueTracks.isEmpty()) null
        else uiState.queueTracks[(uiState.currentIndex + 1) % uiState.queueTracks.size]
    }
    val upNextSummary = uiState.nextTrackTitle
        ?: fallbackNextTrack?.let { "${it.title} · ${it.artist}" }
        ?: "Queue"

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValueMs by remember { mutableFloatStateOf(0f) }

    val durationMs = uiState.durationMs.coerceAtLeast(1L)
    val displayedPositionMs = if (isScrubbing) scrubValueMs.toLong() else uiState.positionMs.coerceIn(0L, durationMs)
    val progressFraction = (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.24f),
                            accentColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.42f, size.height * 0.28f),
                        radius = size.maxDimension * 0.62f
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = Offset(size.width * 0.42f, size.height * 0.28f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.68f),
                        radius = size.maxDimension * 0.48f
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.85f, size.height * 0.68f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (uiState.isLoadingTracks && currentTrack == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accentColor)
            }
            return@Box
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val isCompactHeight = maxHeight < 680.dp
            val artSize = when {
                maxHeight < 540.dp -> 156.dp
                maxHeight < 640.dp -> 210.dp
                maxHeight < 760.dp -> 264.dp
                else -> 312.dp
            }.coerceAtMost(maxWidth - 64.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (showLibraryButton) {
                        IconButton(
                            onClick = onOpenLibrary,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .testTag("open_library_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = stringResource(R.string.cd_open_library),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = uiState.activePlaylistName?.let { "PLAYLIST · ${it.uppercase()}" }
                                ?: stringResource(R.string.now_playing_eyebrow),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.0.sp),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("now_playing_context")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currentTrack?.album ?: "Sonora Studio",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenEqualizer,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .testTag("open_equalizer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.cd_open_equalizer),
                                tint = if (uiState.equalizerState.isEnabled && uiState.equalizerState.activeProfileId != "flat") {
                                    accentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        IconButton(
                            onClick = onOpenOptions,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .testTag("audio_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_audio_options),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 18.dp))

                // 2. Hero Album Art + Live Spectrum Strip
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AlbumArtworkCard(
                        track = currentTrack,
                        isPlaying = uiState.isPlaying,
                        accentColor = accentColor,
                        secondaryColor = secondaryColor,
                        modifier = Modifier.size(artSize)
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 20.dp))

                    AudioSpectrumBar(
                        isPlaying = uiState.isPlaying,
                        progressFraction = progressFraction,
                        accentColor = accentColor,
                        secondaryColor = secondaryColor,
                        seedKey = currentTrack?.id ?: "sonora",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 18.dp))

                // 3. Song Title, Artist Name, Playlist Add & Favorite Action
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack?.title ?: "No Track Selected",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                modifier = Modifier
                                    .basicMarquee()
                                    .testTag("track_title")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentTrack?.artist ?: "Unknown Artist",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("track_artist")
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = { currentTrack?.let(onAddToPlaylist) },
                            enabled = currentTrack != null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("add_to_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = stringResource(R.string.cd_add_to_playlist),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        val favScale by animateFloatAsState(
                            targetValue = if (isFavorite) 1.12f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "fav_scale"
                        )
                        IconButton(
                            onClick = { currentTrack?.let { onToggleFavorite(it.id) } },
                            modifier = Modifier
                                .size(48.dp)
                                .scale(favScale)
                                .testTag("favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Genre / Format + Playback Mode status pills
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val badgeLabel = buildString {
                            append((currentTrack?.genre ?: "AUDIO").uppercase())
                            append(" · ")
                            append(if (currentTrack?.isLocalImport == true) "LOCAL" else "STUDIO WAV")
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        if (uiState.shuffleEnabled) {
                            Surface(
                                onClick = onToggleShuffle,
                                color = accentColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("shuffle_status_badge")
                            ) {
                                Text(
                                    text = "SHUFFLE ON",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        val repeatBadgeLabel = when (uiState.repeatMode) {
                            RepeatModeState.OFF -> "REPEAT OFF"
                            RepeatModeState.ALL -> "REPEAT LIST"
                            RepeatModeState.ONE -> "REPEAT SONG"
                        }
                        val repeatActive = uiState.repeatMode != RepeatModeState.OFF
                        Surface(
                            onClick = onCycleRepeat,
                            color = if (repeatActive) secondaryColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("repeat_status_badge")
                        ) {
                            Text(
                                text = repeatBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (repeatActive) secondaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        if (kotlin.math.abs(uiState.playbackSpeed - 1.0f) > 0.05f) {
                            Surface(
                                color = accentColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${uiState.playbackSpeed}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        uiState.sleepTimerMinutesRemaining?.let { mins ->
                            Surface(
                                color = secondaryColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "SLEEP ${mins}M",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        val eqProfileName = if (!uiState.equalizerState.isEnabled) {
                            "EQ OFF"
                        } else {
                            val label = if (uiState.equalizerState.activeProfileId == "custom") {
                                "CUSTOM"
                            } else {
                                EqualizerState.PRESET_PROFILES
                                    .firstOrNull { it.id == uiState.equalizerState.activeProfileId }
                                    ?.name?.uppercase()
                                    ?: "FLAT"
                            }
                            "EQ · $label"
                        }
                        val eqActive = uiState.equalizerState.isEnabled &&
                            (uiState.equalizerState.activeProfileId != "flat" ||
                                uiState.equalizerState.bassBoostStrength > 0 ||
                                uiState.equalizerState.virtualizerStrength > 0)
                        Surface(
                            onClick = onOpenEqualizer,
                            color = if (eqActive) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("eq_status_badge")
                        ) {
                            Text(
                                text = eqProfileName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (eqActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        val crossfadeActive = uiState.crossfadeDurationSec > 0
                        val crossfadeBadgeText = when {
                            uiState.isCrossfading -> "CROSSFADING…"
                            crossfadeActive -> "CROSSFADE ${uiState.crossfadeDurationSec}S"
                            else -> "CROSSFADE OFF"
                        }
                        Surface(
                            onClick = onOpenOptions,
                            color = if (uiState.isCrossfading) {
                                accentColor.copy(alpha = 0.28f)
                            } else if (crossfadeActive) {
                                secondaryColor.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("crossfade_status_badge")
                        ) {
                            Text(
                                text = crossfadeBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    uiState.isCrossfading -> accentColor
                                    crossfadeActive -> secondaryColor
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4. Interactive Song Progress Bar & Timestamps
                    Slider(
                        value = displayedPositionMs.toFloat(),
                        onValueChange = { newPos ->
                            if (!isScrubbing) {
                                isScrubbing = true
                                onScrubStart()
                            }
                            scrubValueMs = newPos
                            onScrubChange(newPos.toLong())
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
                            .testTag("progress_slider")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(displayedPositionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("elapsed_time")
                        )
                        Text(
                            text = formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("total_duration")
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                    // 5. Primary Playback Controls: Shuffle | Skip Backward | Play/Pause | Skip Forward | Repeat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Shuffle Toggle
                        Box(contentAlignment = Alignment.BottomCenter) {
                            IconButton(
                                onClick = onToggleShuffle,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("shuffle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = stringResource(R.string.cd_shuffle),
                                    tint = if (uiState.shuffleEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (uiState.shuffleEnabled) {
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                )
                            }
                        }

                        // Skip Backward
                        IconButton(
                            onClick = onSkipBackwardClick,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .testTag("skip_backward_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_skip_backward),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        // Hero Play / Pause Button
                        PlayPauseHeroButton(
                            isPlaying = uiState.isPlaying,
                            accentColor = accentColor,
                            onClick = onPlayPauseClick
                        )

                        // Skip Forward
                        IconButton(
                            onClick = onSkipForwardClick,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .testTag("skip_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_skip_forward),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        // Repeat Mode Toggle (Off -> Repeat All -> Repeat One)
                        Box(contentAlignment = Alignment.BottomCenter) {
                            val repeatActive = uiState.repeatMode != RepeatModeState.OFF
                            IconButton(
                                onClick = onCycleRepeat,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("repeat_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.repeatMode == RepeatModeState.ONE) {
                                        Icons.Rounded.RepeatOne
                                    } else {
                                        Icons.Rounded.Repeat
                                    },
                                    contentDescription = stringResource(R.string.cd_repeat),
                                    tint = if (repeatActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (repeatActive) {
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 16.dp))

                    // 6. Quick Seek & Up Next Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onSeekBackward10s,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .testTag("seek_back_10_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = stringResource(R.string.cd_seek_backward),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(onClick = onOpenQueue)
                                .padding(horizontal = 14.dp)
                                .testTag("open_queue_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = stringResource(R.string.cd_open_queue),
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.shuffleEnabled) "UP NEXT · SHUFFLED" else "UP NEXT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = upNextSummary,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onSeekForward10s,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .testTag("seek_forward_10_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = stringResource(R.string.cd_seek_forward),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayPauseHeroButton(
    isPlaying: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "play_btn_scale"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = accentColor,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 14.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(76.dp)
            .scale(scale)
            .testTag("play_pause_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) {
                    stringResource(R.string.cd_pause)
                } else {
                    stringResource(R.string.cd_play)
                },
                modifier = Modifier.size(38.dp)
            )
        }
    }
}
