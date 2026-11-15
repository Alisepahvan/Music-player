package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.RepeatModeState
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.musicDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonora_music_prefs"
)

data class SavedPlayerPrefs(
    val favoriteIds: Set<String> = emptySet(),
    val importedUris: Set<String> = emptySet(),
    val lastTrackId: String? = null,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.ALL,
    val eqEnabled: Boolean = true,
    val eqProfileId: String = "flat",
    val eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val crossfadeDurationSec: Int = 4
)

class MusicPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorite_track_ids")
        val IMPORTED_URIS = stringSetPreferencesKey("imported_track_uris")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PROFILE_ID = stringPreferencesKey("eq_profile_id")
        val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels_mb")
        val EQ_BASS_BOOST = intPreferencesKey("eq_bass_boost")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer")
        val CROSSFADE_DURATION_SEC = intPreferencesKey("crossfade_duration_sec")
    }

    val prefsFlow: Flow<SavedPlayerPrefs> = context.musicDataStore.data.map { prefs ->
        val repeatStr = prefs[Keys.REPEAT_MODE] ?: RepeatModeState.ALL.name
        val repeatMode = runCatching { RepeatModeState.valueOf(repeatStr) }
            .getOrDefault(RepeatModeState.ALL)
        val bandLevels = prefs[Keys.EQ_BAND_LEVELS]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(0, 0, 0, 0, 0)

        SavedPlayerPrefs(
            favoriteIds = prefs[Keys.FAVORITES] ?: emptySet(),
            importedUris = prefs[Keys.IMPORTED_URIS] ?: emptySet(),
            lastTrackId = prefs[Keys.LAST_TRACK_ID],
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = repeatMode,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqProfileId = prefs[Keys.EQ_PROFILE_ID] ?: "flat",
            eqBandLevelsMb = bandLevels,
            bassBoostStrength = prefs[Keys.EQ_BASS_BOOST] ?: 0,
            virtualizerStrength = prefs[Keys.EQ_VIRTUALIZER] ?: 0,
            crossfadeDurationSec = (prefs[Keys.CROSSFADE_DURATION_SEC] ?: 4).coerceIn(0, 12)
        )
    }

    suspend fun getSavedPrefs(): SavedPlayerPrefs = prefsFlow.first()

    suspend fun toggleFavorite(trackId: String): Set<String> {
        var updated: Set<String> = emptySet()
        context.musicDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES] ?: emptySet()
            updated = if (trackId in current) current - trackId else current + trackId
            prefs[Keys.FAVORITES] = updated
        }
        return updated
    }

    suspend fun saveLastTrackId(trackId: String) {
        context.musicDataStore.edit { prefs ->
            prefs[Keys.LAST_TRACK_ID] = trackId
        }
    }

    suspend fun saveShuffleEnabled(enabled: Boolean) {
        context.musicDataStore.edit { prefs ->
            prefs[Keys.SHUFFLE_ENABLED] = enabled
        }
    }

    suspend fun saveRepeatMode(mode: RepeatModeState) {
        context.musicDataStore.edit { prefs ->
            prefs[Keys.REPEAT_MODE] = mode.name
        }
    }

    suspend fun saveEqualizerSettings(
        enabled: Boolean,
        profileId: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int
    ) {
        context.musicDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_PROFILE_ID] = profileId
            prefs[Keys.EQ_BAND_LEVELS] = bandLevelsMb.joinToString(",")
            prefs[Keys.EQ_BASS_BOOST] = bassBoostStrength
            prefs[Keys.EQ_VIRTUALIZER] = virtualizerStrength
        }
    }

    suspend fun saveCrossfadeDurationSec(seconds: Int) {
        context.musicDataStore.edit { prefs ->
            prefs[Keys.CROSSFADE_DURATION_SEC] = seconds.coerceIn(0, 12)
        }
    }

    suspend fun addImportedUris(uris: List<Uri>) {
        context.musicDataStore.edit { prefs ->
            val current = prefs[Keys.IMPORTED_URIS] ?: emptySet()
            prefs[Keys.IMPORTED_URIS] = current + uris.map { it.toString() }
        }
    }

    suspend fun removeImportedUri(uriString: String) {
        context.musicDataStore.edit { prefs ->
            val current = prefs[Keys.IMPORTED_URIS] ?: emptySet()
            prefs[Keys.IMPORTED_URIS] = current - uriString
        }
    }

    suspend fun loadLocalTrackFromUri(uriString: String): Track? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: queryDisplayName(uri)
                ?: "Local Audio Track"
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: "Unknown Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }
                ?: "Device Audio"
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() }
                ?: "Local Audio"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(1000L)
                ?: 0L
            val artBytes = retriever.embeddedPicture

            Track(
                id = "local_${uriString.hashCode()}",
                title = title,
                artist = artist,
                album = album,
                genre = genre,
                durationMs = durationMs,
                uriString = uriString,
                artworkBytes = artBytes,
                accentColorHex = 0xFFF5A623L,
                secondaryColorHex = 0xFF64B5F6L,
                isLocalImport = true
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            cursor.getString(idx)?.substringBeforeLast('.')
                        } else null
                    } else null
                }
        }.getOrNull()
    }
}
