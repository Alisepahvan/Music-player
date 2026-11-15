package com.example.data

import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.model.Playlist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class PlaylistRepository(private val dao: PlaylistDao) {

    val playlistsFlow: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks()
    ) { playlists, tracks ->
        val groupedTracks = tracks.groupBy { it.playlistId }
        playlists.map { entity ->
            val orderedIds = groupedTracks[entity.id]
                .orEmpty()
                .sortedBy { it.position }
                .map { it.trackId }
            Playlist(
                id = entity.id,
                name = entity.name,
                trackIds = orderedIds,
                createdAtMs = entity.createdAtMs
            )
        }
    }

    suspend fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()): String {
        val trimmed = name.trim().ifEmpty { "Untitled Mix" }
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        dao.insertPlaylist(
            PlaylistEntity(
                id = id,
                name = trimmed,
                createdAtMs = now
            )
        )
        val distinctIds = initialTrackIds.distinct()
        if (distinctIds.isNotEmpty()) {
            dao.upsertPlaylistTracks(
                distinctIds.mapIndexed { index, trackId ->
                    PlaylistTrackEntity(
                        playlistId = id,
                        trackId = trackId,
                        position = index
                    )
                }
            )
        }
        return id
    }

    suspend fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val existing = dao.getTracksForPlaylist(playlistId)
        if (existing.any { it.trackId == trackId }) return
        val nextPos = dao.getNextPosition(playlistId)
        dao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = trackId,
                position = nextPos
            )
        )
    }

    suspend fun addTracksToPlaylist(playlistId: String, trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        val existing = dao.getTracksForPlaylist(playlistId).map { it.trackId }.toSet()
        var nextPos = dao.getNextPosition(playlistId)
        val additions = trackIds.distinct()
            .filter { it !in existing }
            .map { trackId ->
                PlaylistTrackEntity(
                    playlistId = playlistId,
                    trackId = trackId,
                    position = nextPos++
                )
            }
        if (additions.isNotEmpty()) {
            dao.upsertPlaylistTracks(additions)
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
        val remaining = dao.getTracksForPlaylist(playlistId)
            .sortedBy { it.position }
            .map { it.trackId }
        dao.replacePlaylistOrder(playlistId, remaining)
    }

    suspend fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        val ordered = dao.getTracksForPlaylist(playlistId)
            .sortedBy { it.position }
            .map { it.trackId }
            .toMutableList()
        if (fromIndex !in ordered.indices || toIndex !in ordered.indices || fromIndex == toIndex) {
            return
        }
        val item = ordered.removeAt(fromIndex)
        ordered.add(toIndex, item)
        dao.replacePlaylistOrder(playlistId, ordered)
    }
}
