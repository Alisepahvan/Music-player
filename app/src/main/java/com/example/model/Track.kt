package com.example.model

import androidx.annotation.DrawableRes

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

enum class AppDestination {
    NOW_PLAYING,
    LIBRARY,
    EQUALIZER
}

enum class LibraryTab {
    TRACKS,
    PLAYLISTS
}

enum class LibraryFilter {
    ALL,
    FAVORITES,
    LOCAL
}

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val createdAtMs: Long = 0L
)

data class EqualizerBand(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int
)

data class EqualizerProfile(
    val id: String,
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int
)

data class EqualizerState(
    val isEnabled: Boolean = true,
    val activeProfileId: String = "flat",
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBand> = defaultBands(),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val hardwareAttached: Boolean = false
) {
    companion object {
        val DEFAULT_FREQUENCIES_HZ = listOf(60, 230, 910, 3600, 14000)

        fun defaultBands(levelsMb: List<Int> = List(5) { 0 }): List<EqualizerBand> {
            return DEFAULT_FREQUENCIES_HZ.mapIndexed { idx, freq ->
                EqualizerBand(
                    index = idx,
                    centerFreqHz = freq,
                    levelMb = levelsMb.getOrElse(idx) { 0 }
                )
            }
        }

        val PRESET_PROFILES = listOf(
            EqualizerProfile(
                id = "flat",
                name = "Flat",
                bandLevelsMb = listOf(0, 0, 0, 0, 0),
                bassBoostStrength = 0,
                virtualizerStrength = 0
            ),
            EqualizerProfile(
                id = "warm_vinyl",
                name = "Warm Vinyl",
                bandLevelsMb = listOf(450, 280, -120, 180, 320),
                bassBoostStrength = 350,
                virtualizerStrength = 180
            ),
            EqualizerProfile(
                id = "bass_boost",
                name = "Bass Boost",
                bandLevelsMb = listOf(900, 580, 120, -60, 120),
                bassBoostStrength = 760,
                virtualizerStrength = 200
            ),
            EqualizerProfile(
                id = "vocal_clarity",
                name = "Vocal Clarity",
                bandLevelsMb = listOf(-220, 120, 580, 680, 320),
                bassBoostStrength = 100,
                virtualizerStrength = 260
            ),
            EqualizerProfile(
                id = "electronic",
                name = "Electronic",
                bandLevelsMb = listOf(680, 320, -160, 420, 720),
                bassBoostStrength = 620,
                virtualizerStrength = 480
            ),
            EqualizerProfile(
                id = "late_night",
                name = "Late Night",
                bandLevelsMb = listOf(-320, 160, 360, 260, -240),
                bassBoostStrength = 200,
                virtualizerStrength = 120
            )
        )
    }
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val uriString: String,
    @param:DrawableRes val artworkResId: Int? = null,
    val artworkBytes: ByteArray? = null,
    val accentColorHex: Long = 0xFFF5A623L,
    val secondaryColorHex: Long = 0xFF2EE6C5L,
    val isLocalImport: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Track) return false
        return id == other.id &&
            title == other.title &&
            artist == other.artist &&
            album == other.album &&
            durationMs == other.durationMs &&
            uriString == other.uriString &&
            artworkResId == other.artworkResId &&
            isLocalImport == other.isLocalImport
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + uriString.hashCode()
        return result
    }
}

data class PlayerUiState(
    val tracks: List<Track> = emptyList(),
    val queueTracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val activePlaylistId: String? = null,
    val activePlaylistName: String? = null,
    val selectedPlaylistId: String? = null,
    val currentTrack: Track? = null,
    val currentIndex: Int = 0,
    val nextTrackTitle: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.ALL,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutesRemaining: Int? = null,
    val crossfadeDurationSec: Int = 4,
    val isCrossfading: Boolean = false,
    val favoriteIds: Set<String> = emptySet(),
    val equalizerState: EqualizerState = EqualizerState(),
    val isLoadingTracks: Boolean = true,
    val currentDestination: AppDestination = AppDestination.NOW_PLAYING,
    val libraryTab: LibraryTab = LibraryTab.TRACKS,
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val searchQuery: String = "",
    val errorMessage: String? = null
)
