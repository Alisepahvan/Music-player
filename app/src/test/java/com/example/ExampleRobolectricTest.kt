package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioEffectsController
import com.example.audio.SynthWaveGenerator
import com.example.data.PlaylistRepository
import com.example.data.local.SonoraDatabase
import com.example.model.EqualizerState
import com.example.model.LibraryTab
import com.example.model.PlayerUiState
import com.example.model.Playlist
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.player.CrossfadeEngine
import com.example.ui.components.AudioOptionsSheet
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SonoraTheme
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Sonora", appName)
    }

    @Test
    fun `formatDurationMs formats seconds and hours cleanly`() {
        assertEquals("00:00", formatDurationMs(0L))
        assertEquals("00:42", formatDurationMs(42_000L))
        assertEquals("03:05", formatDurationMs(185_000L))
        assertEquals("1:01:05", formatDurationMs(3_665_000L))
    }

    @Test
    fun `synth generator creates playable wav tracks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracks = SynthWaveGenerator.ensureBuiltInTracks(context)
        assertEquals(4, tracks.size)
        assertEquals("Midnight Echo", tracks.first().title)
        assertTrue(tracks.all { it.durationMs > 0L })
    }

    @Test
    fun `playlist repository creates ordered playlists adds removes and reorders songs`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = PlaylistRepository(db.playlistDao())
            val playlistId = repo.createPlaylist("Late Night Mix", listOf("t1", "t2"))
            repo.addTrackToPlaylist(playlistId, "t3")

            var playlists = repo.playlistsFlow.first()
            assertEquals(1, playlists.size)
            assertEquals("Late Night Mix", playlists.first().name)
            assertEquals(listOf("t1", "t2", "t3"), playlists.first().trackIds)

            repo.moveTrack(playlistId, fromIndex = 2, toIndex = 0)
            playlists = repo.playlistsFlow.first()
            assertEquals(listOf("t3", "t1", "t2"), playlists.first().trackIds)

            repo.removeTrackFromPlaylist(playlistId, "t1")
            playlists = repo.playlistsFlow.first()
            assertEquals(listOf("t3", "t2"), playlists.first().trackIds)

            repo.deletePlaylist(playlistId)
            playlists = repo.playlistsFlow.first()
            assertTrue(playlists.isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `audio effects controller applies profiles custom bands and resets flat`() {
        AudioEffectsController.resetToFlat()
        assertEquals("flat", AudioEffectsController.state.value.activeProfileId)
        assertTrue(AudioEffectsController.state.value.bands.all { it.levelMb == 0 })

        AudioEffectsController.applyProfile("bass_boost")
        val bassState = AudioEffectsController.state.value
        assertEquals("bass_boost", bassState.activeProfileId)
        assertEquals(900, bassState.bands[0].levelMb)
        assertEquals(760, bassState.bassBoostStrength)

        AudioEffectsController.setBandLevel(2, 650)
        val customState = AudioEffectsController.state.value
        assertEquals("custom", customState.activeProfileId)
        assertEquals(650, customState.bands[2].levelMb)

        AudioEffectsController.setEnabled(false)
        assertFalse(AudioEffectsController.state.value.isEnabled)

        AudioEffectsController.resetToFlat()
        val resetState = AudioEffectsController.state.value
        assertTrue(resetState.isEnabled)
        assertEquals("flat", resetState.activeProfileId)
        assertEquals(0, resetState.bassBoostStrength)
    }

    @Test
    fun `now playing screen displays album art title artist progress transport shuffle and repeat`() {
        val sampleTrack = Track(
            id = "track_1",
            title = "Midnight Echo",
            artist = "Kaelen Voss",
            album = "Rain Over Shibuya",
            genre = "Nocturnal Lo-Fi",
            durationMs = 42_000L,
            uriString = "file:///tmp/test.wav",
            artworkResId = R.drawable.img_album_midnight_echo_1794770089431
        )
        val uiState = PlayerUiState(
            tracks = listOf(sampleTrack),
            queueTracks = listOf(sampleTrack),
            activePlaylistId = "pl_1",
            activePlaylistName = "Night Drive",
            currentTrack = sampleTrack,
            currentIndex = 0,
            isPlaying = false,
            positionMs = 12_000L,
            durationMs = 42_000L,
            shuffleEnabled = true,
            repeatMode = RepeatModeState.ONE,
            isLoadingTracks = false
        )

        var playPauseClicks = 0
        var skipForwardClicks = 0
        var skipBackwardClicks = 0
        var shuffleClicks = 0
        var repeatClicks = 0
        var eqClicks = 0

        composeTestRule.setContent {
            SonoraTheme {
                NowPlayingScreen(
                    uiState = uiState,
                    showLibraryButton = true,
                    onPlayPauseClick = { playPauseClicks++ },
                    onSkipForwardClick = { skipForwardClicks++ },
                    onSkipBackwardClick = { skipBackwardClicks++ },
                    onSeekForward10s = {},
                    onSeekBackward10s = {},
                    onScrubStart = {},
                    onScrubChange = {},
                    onScrubFinish = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onToggleShuffle = { shuffleClicks++ },
                    onCycleRepeat = { repeatClicks++ },
                    onOpenLibrary = {},
                    onOpenQueue = {},
                    onOpenEqualizer = { eqClicks++ },
                    onOpenOptions = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("now_playing_context").assertTextEquals("PLAYLIST · NIGHT DRIVE")
        composeTestRule.onNodeWithTag("album_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithTag("track_title").assertTextEquals("Midnight Echo")
        composeTestRule.onNodeWithTag("track_artist").assertTextEquals("Kaelen Voss")
        composeTestRule.onNodeWithTag("elapsed_time").assertTextEquals("00:12")
        composeTestRule.onNodeWithTag("total_duration").assertTextEquals("00:42")
        composeTestRule.onNodeWithTag("progress_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shuffle_status_badge").assertTextEquals("SHUFFLE ON")
        composeTestRule.onNodeWithTag("repeat_status_badge").assertTextEquals("REPEAT SONG")
        composeTestRule.onNodeWithTag("crossfade_status_badge").assertTextEquals("CROSSFADE 4S")

        composeTestRule.onNodeWithTag("play_pause_button").performClick()
        composeTestRule.onNodeWithTag("skip_forward_button").performClick()
        composeTestRule.onNodeWithTag("skip_backward_button").performClick()
        composeTestRule.onNodeWithTag("shuffle_button").performClick()
        composeTestRule.onNodeWithTag("repeat_button").performClick()
        composeTestRule.onNodeWithTag("open_equalizer_button").performClick()

        assertEquals(1, playPauseClicks)
        assertEquals(1, skipForwardClicks)
        assertEquals(1, skipBackwardClicks)
        assertEquals(1, shuffleClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, eqClicks)
    }

    @Test
    fun `equalizer screen displays curve presets 5 bands and handles profile selection`() {
        val sampleTrack = Track(
            id = "track_1",
            title = "Midnight Echo",
            artist = "Kaelen Voss",
            album = "Rain Over Shibuya",
            genre = "Nocturnal Lo-Fi",
            durationMs = 42_000L,
            uriString = "file:///tmp/test.wav"
        )
        val eqState = EqualizerState(
            isEnabled = true,
            activeProfileId = "warm_vinyl",
            bands = EqualizerState.defaultBands(listOf(450, 280, -120, 180, 320)),
            bassBoostStrength = 350,
            virtualizerStrength = 180
        )
        val uiState = PlayerUiState(
            tracks = listOf(sampleTrack),
            queueTracks = listOf(sampleTrack),
            currentTrack = sampleTrack,
            equalizerState = eqState,
            isLoadingTracks = false
        )

        var selectedProfile: String? = null
        var resetClicked = false
        var toggledEnabled: Boolean? = null

        composeTestRule.setContent {
            SonoraTheme {
                EqualizerScreen(
                    uiState = uiState,
                    showBackButton = true,
                    onBack = {},
                    onToggleEnabled = { toggledEnabled = it },
                    onBandLevelChange = { _, _ -> },
                    onSelectProfile = { selectedProfile = it },
                    onBassBoostChange = {},
                    onVirtualizerChange = {},
                    onReset = { resetClicked = true },
                    onPlayPauseClick = {},
                    onSkipForwardClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("eq_screen_title").assertTextEquals("Audio Equalizer")
        composeTestRule.onNodeWithTag("eq_active_profile_label").assertTextEquals("Profile · Warm Vinyl")
        composeTestRule.onNodeWithTag("eq_curve_canvas").assertIsDisplayed()

        for (i in 0 until 5) {
            composeTestRule.onNodeWithTag("eq_band_slider_$i").assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("eq_bass_boost_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_virtualizer_slider").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("eq_preset_bass_boost").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("eq_reset_button").performClick()
        composeTestRule.onNodeWithTag("eq_enabled_switch").performClick()

        assertEquals("bass_boost", selectedProfile)
        assertTrue(resetClicked)
        assertEquals(false, toggledEnabled)
    }

    @Test
    fun `playlist detail allows playing in order shuffling and removing songs`() {
        val t1 = Track(
            id = "t1",
            title = "Midnight Echo",
            artist = "Kaelen Voss",
            album = "Rain Over Shibuya",
            genre = "Lo-Fi",
            durationMs = 42_000L,
            uriString = "file:///tmp/t1.wav"
        )
        val t2 = Track(
            id = "t2",
            title = "Solar Drift",
            artist = "Aria Solis",
            album = "Horizon Eclipse",
            genre = "Ambient",
            durationMs = 44_000L,
            uriString = "file:///tmp/t2.wav"
        )
        val playlist = Playlist(id = "pl_1", name = "Focus Flow", trackIds = listOf("t1", "t2"))
        val uiState = PlayerUiState(
            tracks = listOf(t1, t2),
            queueTracks = listOf(t1, t2),
            playlists = listOf(playlist),
            selectedPlaylistId = "pl_1",
            libraryTab = LibraryTab.PLAYLISTS,
            currentTrack = t1,
            isLoadingTracks = false
        )

        var playedInOrder = false
        var playedShuffled = false
        var removedTrackId: String? = null

        composeTestRule.setContent {
            SonoraTheme {
                LibraryScreen(
                    uiState = uiState,
                    isTwoPane = false,
                    onSelectTrack = {},
                    onToggleFavorite = {},
                    onAddTrackToPlaylist = {},
                    onTabChange = {},
                    onFilterChange = {},
                    onSearchQueryChange = {},
                    onImportAudio = {},
                    onRemoveLocalTrack = {},
                    onOpenCreatePlaylist = {},
                    onOpenPlaylistDetail = {},
                    onPlayPlaylist = { _, _, shuffle ->
                        if (shuffle) playedShuffled = true else playedInOrder = true
                    },
                    onRemoveTrackFromPlaylist = { _, trackId -> removedTrackId = trackId },
                    onMoveTrackInPlaylist = { _, _, _ -> },
                    onOpenAddSongsToPlaylist = {},
                    onRequestRenamePlaylist = {},
                    onDeletePlaylist = {},
                    onBackToPlayer = {},
                    onPlayPauseClick = {},
                    onSkipForwardClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("playlist_detail_title").assertTextEquals("Focus Flow")
        composeTestRule.onNodeWithTag("playlist_song_t1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlist_song_t2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("play_playlist_button").performClick()
        composeTestRule.onNodeWithTag("shuffle_playlist_button").performClick()
        composeTestRule.onNodeWithTag("remove_from_playlist_t2").performClick()

        assertTrue(playedInOrder)
        assertTrue(playedShuffled)
        assertEquals("t2", removedTrackId)
    }

    @Test
    fun `library search bar filters songs artists and albums in real time`() {
        val t1 = Track(
            id = "t1",
            title = "Midnight Echo",
            artist = "Kaelen Voss",
            album = "Rain Over Shibuya",
            genre = "Lo-Fi",
            durationMs = 42_000L,
            uriString = "file:///tmp/t1.wav"
        )
        val t2 = Track(
            id = "t2",
            title = "Solar Drift",
            artist = "Aria Solis",
            album = "Horizon Eclipse",
            genre = "Ambient",
            durationMs = 44_000L,
            uriString = "file:///tmp/t2.wav"
        )
        val t3 = Track(
            id = "t3",
            title = "Velvet Static",
            artist = "Nox Collective",
            album = "After Hours Tape",
            genre = "Electronic",
            durationMs = 38_000L,
            uriString = "file:///tmp/t3.wav"
        )

        composeTestRule.setContent {
            var searchQuery by remember { mutableStateOf("") }
            val uiState = PlayerUiState(
                tracks = listOf(t1, t2, t3),
                queueTracks = listOf(t1, t2, t3),
                currentTrack = t1,
                libraryTab = LibraryTab.TRACKS,
                searchQuery = searchQuery,
                isLoadingTracks = false
            )
            SonoraTheme {
                LibraryScreen(
                    uiState = uiState,
                    isTwoPane = false,
                    onSelectTrack = {},
                    onToggleFavorite = {},
                    onAddTrackToPlaylist = {},
                    onTabChange = {},
                    onFilterChange = {},
                    onSearchQueryChange = { searchQuery = it },
                    onImportAudio = {},
                    onRemoveLocalTrack = {},
                    onOpenCreatePlaylist = {},
                    onOpenPlaylistDetail = {},
                    onPlayPlaylist = { _, _, _ -> },
                    onRemoveTrackFromPlaylist = { _, _ -> },
                    onMoveTrackInPlaylist = { _, _, _ -> },
                    onOpenAddSongsToPlaylist = {},
                    onRequestRenamePlaylist = {},
                    onDeletePlaylist = {},
                    onBackToPlayer = {},
                    onPlayPauseClick = {},
                    onSkipForwardClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        // Initially all tracks visible
        composeTestRule.onNodeWithTag("library_search_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t3").assertIsDisplayed()

        // Filter by song title
        composeTestRule.onNodeWithTag("library_search_bar").performTextInput("midnight")
        composeTestRule.onNodeWithTag("library_track_t1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t2").assertDoesNotExist()
        composeTestRule.onNodeWithTag("library_track_t3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("search_results_count").assertTextEquals("1 match")

        // Filter by artist name
        composeTestRule.onNodeWithTag("library_search_bar").performTextReplacement("Aria")
        composeTestRule.onNodeWithTag("library_track_t2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("library_track_t3").assertDoesNotExist()

        // Filter by album name
        composeTestRule.onNodeWithTag("library_search_bar").performTextReplacement("After Hours")
        composeTestRule.onNodeWithTag("library_track_t3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("library_track_t2").assertDoesNotExist()

        // Non-matching query displays empty state, and Clear Search restores list
        composeTestRule.onNodeWithTag("library_search_bar").performTextReplacement("Nonexistent")
        composeTestRule.onNodeWithTag("library_search_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clear_search_empty_button").performClick()

        composeTestRule.onNodeWithTag("library_track_t1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t3").assertIsDisplayed()

        // Trailing clear icon clears active query
        composeTestRule.onNodeWithTag("library_search_bar").performTextInput("Solar")
        composeTestRule.onNodeWithTag("library_track_t1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("library_search_clear_button").performClick()
        composeTestRule.onNodeWithTag("library_track_t1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_track_t3").assertIsDisplayed()
    }

    @Test
    fun `crossfade engine computes equal power curve clamps short tracks and checks triggers`() {
        CrossfadeEngine.setDurationSec(20)
        assertEquals(12, CrossfadeEngine.state.value.durationSec)

        CrossfadeEngine.setDurationSec(-3)
        assertEquals(0, CrossfadeEngine.state.value.durationSec)
        assertEquals(0L, CrossfadeEngine.effectiveCrossfadeMs(40_000L, 0))

        // Short tracks (<4s) skip crossfade; 15s track with 8s request caps at 5s (1/3)
        assertEquals(0L, CrossfadeEngine.effectiveCrossfadeMs(3_000L, 6))
        assertEquals(5_000L, CrossfadeEngine.effectiveCrossfadeMs(15_000L, 8))
        assertEquals(6_000L, CrossfadeEngine.effectiveCrossfadeMs(42_000L, 6))

        // Equal-power curve preserves energy (out^2 + in^2 ~= 1)
        val (outStart, inStart) = CrossfadeEngine.computeEqualPowerVolumes(0f)
        assertEquals(1f, outStart, 0.001f)
        assertEquals(0f, inStart, 0.001f)

        val (outMid, inMid) = CrossfadeEngine.computeEqualPowerVolumes(0.5f)
        assertEquals(1f, outMid * outMid + inMid * inMid, 0.01f)

        val (outEnd, inEnd) = CrossfadeEngine.computeEqualPowerVolumes(1f)
        assertEquals(0f, outEnd, 0.001f)
        assertEquals(1f, inEnd, 0.001f)

        // Prebuffer and trigger threshold windows
        assertFalse(CrossfadeEngine.shouldPrebufferNextTrack(positionMs = 10_000L, durationMs = 40_000L, crossfadeMs = 4_000L))
        assertTrue(CrossfadeEngine.shouldPrebufferNextTrack(positionMs = 34_000L, durationMs = 40_000L, crossfadeMs = 4_000L))
        assertFalse(CrossfadeEngine.shouldTriggerCrossfade(positionMs = 34_000L, durationMs = 40_000L, crossfadeMs = 4_000L))
        assertTrue(CrossfadeEngine.shouldTriggerCrossfade(positionMs = 36_500L, durationMs = 40_000L, crossfadeMs = 4_000L))

        CrossfadeEngine.setDurationSec(4)
    }

    @Test
    fun `audio options sheet allows selecting crossfade durations and toggling off`() {
        var selectedCrossfade = 4

        composeTestRule.setContent {
            var currentCrossfade by remember { mutableStateOf(4) }
            SonoraTheme {
                AudioOptionsSheet(
                    shuffleEnabled = false,
                    repeatMode = RepeatModeState.ALL,
                    playbackSpeed = 1.0f,
                    sleepTimerMinutesRemaining = null,
                    crossfadeDurationSec = currentCrossfade,
                    accentColor = androidx.compose.ui.graphics.Color(0xFFF5A623L),
                    onSetShuffle = {},
                    onSetRepeatMode = {},
                    onSelectSpeed = {},
                    onSelectSleepTimer = {},
                    onSelectCrossfadeSec = { sec ->
                        currentCrossfade = sec
                        selectedCrossfade = sec
                    },
                    onOpenEqualizer = {},
                    onShareCurrentTrack = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("options_crossfade_value").performScrollTo().assertTextEquals("4s blend")
        composeTestRule.onNodeWithTag("options_crossfade_slider").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("options_crossfade_6").performScrollTo().performClick()
        assertEquals(6, selectedCrossfade)
        composeTestRule.onNodeWithTag("options_crossfade_value").assertTextEquals("6s blend")

        composeTestRule.onNodeWithTag("options_crossfade_off").performScrollTo().performClick()
        assertEquals(0, selectedCrossfade)
        composeTestRule.onNodeWithTag("options_crossfade_value").assertTextEquals("Off")
    }

    @Test
    fun `persistent bottom sheet mini player stays visible in library and expands quick controls`() {
        val t1 = Track(
            id = "t1",
            title = "Midnight Echo",
            artist = "Kaelen Voss",
            album = "Rain Over Shibuya",
            genre = "Lo-Fi",
            durationMs = 42_000L,
            uriString = "file:///tmp/t1.wav"
        )
        val t2 = Track(
            id = "t2",
            title = "Solar Drift",
            artist = "Aria Solis",
            album = "Horizon Eclipse",
            genre = "Ambient",
            durationMs = 44_000L,
            uriString = "file:///tmp/t2.wav"
        )

        var playPauseClicks = 0
        var skipNextClicks = 0
        var skipPrevClicks = 0
        var favoriteToggles = 0
        var shuffleClicks = 0
        var repeatClicks = 0
        var fullPlayerClicks = 0

        composeTestRule.setContent {
            var tab by remember { mutableStateOf(LibraryTab.TRACKS) }
            val uiState = PlayerUiState(
                tracks = listOf(t1, t2),
                queueTracks = listOf(t1, t2),
                currentTrack = t1,
                currentIndex = 0,
                isPlaying = true,
                positionMs = 15_000L,
                durationMs = 42_000L,
                libraryTab = tab,
                isLoadingTracks = false
            )
            SonoraTheme {
                LibraryScreen(
                    uiState = uiState,
                    isTwoPane = false,
                    onSelectTrack = {},
                    onToggleFavorite = { favoriteToggles++ },
                    onAddTrackToPlaylist = {},
                    onTabChange = { tab = it },
                    onFilterChange = {},
                    onSearchQueryChange = {},
                    onImportAudio = {},
                    onRemoveLocalTrack = {},
                    onOpenCreatePlaylist = {},
                    onOpenPlaylistDetail = {},
                    onPlayPlaylist = { _, _, _ -> },
                    onRemoveTrackFromPlaylist = { _, _ -> },
                    onMoveTrackInPlaylist = { _, _, _ -> },
                    onOpenAddSongsToPlaylist = {},
                    onRequestRenamePlaylist = {},
                    onDeletePlaylist = {},
                    onBackToPlayer = { fullPlayerClicks++ },
                    onPlayPauseClick = { playPauseClicks++ },
                    onSkipForwardClick = { skipNextClicks++ },
                    onSkipBackwardClick = { skipPrevClicks++ },
                    onToggleShuffle = { shuffleClicks++ },
                    onCycleRepeat = { repeatClicks++ }
                )
            }
        }

        composeTestRule.waitForIdle()

        // Mini-player bottom sheet is persistently visible in Tracks tab
        composeTestRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_player_title", useUnmergedTree = true).assertTextEquals("Midnight Echo")
        composeTestRule.onNodeWithTag("mini_player_play_pause").performClick()
        composeTestRule.onNodeWithTag("mini_player_skip_next").performClick()
        composeTestRule.onNodeWithTag("mini_player_skip_prev").performClick()

        // Navigate to Playlists tab — mini-player remains visible
        composeTestRule.onNodeWithTag("tab_playlists").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()

        // Expand persistent bottom sheet for quick controls
        composeTestRule.onNodeWithTag("mini_player_expand_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mini_sheet_expanded_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_sheet_progress_slider").assertIsDisplayed()

        composeTestRule.onNodeWithTag("mini_sheet_favorite").performClick()
        composeTestRule.onNodeWithTag("mini_sheet_shuffle").performClick()
        composeTestRule.onNodeWithTag("mini_sheet_repeat").performClick()
        composeTestRule.onNodeWithTag("mini_sheet_open_full_player").performClick()

        assertEquals(1, playPauseClicks)
        assertEquals(1, skipNextClicks)
        assertEquals(1, skipPrevClicks)
        assertEquals(1, favoriteToggles)
        assertEquals(1, shuffleClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, fullPlayerClicks)
    }
}
