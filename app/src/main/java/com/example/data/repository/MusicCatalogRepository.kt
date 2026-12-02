package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.connectors.CatalogMetadataConnector
import com.example.data.connectors.NocturneStreamUri
import com.example.data.connectors.StreamConnectorOrchestrator
import com.example.data.local.CachedTrackEntity
import com.example.data.local.NocturneDao
import com.example.data.local.RecentTrackEntity
import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import com.example.data.remote.ArchiveVideoClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MusicCatalogRepository(
    private val context: Context,
    private val dao: NocturneDao,
    private val orchestrator: StreamConnectorOrchestrator = StreamConnectorOrchestrator.getInstance(context)
) {
    private val catalogConnector = CatalogMetadataConnector(orchestrator.httpClient, orchestrator.jioSaavnDirect)
    private val archiveVideoClient = ArchiveVideoClient(orchestrator.httpClient)

    val recentTracksFlow: Flow<List<NocturneTrack>> = dao.observeRecentTracks().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun recordTrackPlayed(track: NocturneTrack) {
        withContext(Dispatchers.IO) {
            dao.upsertRecentTrack(RecentTrackEntity.fromDomain(track, System.currentTimeMillis()))
        }
    }

    suspend fun clearListeningHistory() {
        withContext(Dispatchers.IO) {
            dao.clearHistory()
        }
    }

    suspend fun getCachedTracks(category: String): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            dao.getCachedByCategory(category).map { it.toDomain() }
        }

    suspend fun fetchTrendingTracks(
        region: String = "us",
        genre: String? = null
    ): Result<List<NocturneTrack>> =
        withContext(Dispatchers.IO) {
            val cacheCategory = "charts_${region}_${genre ?: "All"}"
            runCatching {
                val tracks = catalogConnector.getTopTracks(region = region, genre = genre, limit = 25)
                if (tracks.isNotEmpty()) {
                    dao.clearCategoryCache(cacheCategory)
                    dao.insertCachedTracks(
                        tracks.mapIndexed { index, track ->
                            CachedTrackEntity.fromDomain(track, cacheCategory, index)
                        }
                    )
                }
                tracks
            }.recoverCatching { err ->
                val cached = dao.getCachedByCategory(cacheCategory).map { it.toDomain() }
                if (cached.isNotEmpty()) cached else throw err
            }
        }

    suspend fun fetchTrendingPlaylists(region: String = "us"): Result<List<NocturnePlaylist>> =
        withContext(Dispatchers.IO) {
            runCatching { catalogConnector.getTopCollections(region = region, limit = 14) }
        }

    suspend fun fetchPlaylistTracks(playlistId: String): Result<List<NocturneTrack>> =
        withContext(Dispatchers.IO) {
            runCatching { catalogConnector.getCollectionTracks(playlistId) }
        }

    suspend fun searchAudioTracks(query: String, region: String = "us"): Result<List<NocturneTrack>> =
        withContext(Dispatchers.IO) {
            runCatching { catalogConnector.searchTracks(query = query, limit = 25, country = region) }
        }

    suspend fun fetchMusicVideos(
        query: String? = null,
        region: String = "us"
    ): Result<List<NocturneTrack>> =
        withContext(Dispatchers.IO) {
            val cacheCategory = if (query.isNullOrBlank()) "videos_featured_$region" else "videos_search"
            runCatching {
                coroutineScope {
                    val ytDeferred = async {
                        runCatching {
                            orchestrator.youTubeNewPipe.searchMusicVideos(query.orEmpty(), limit = 14)
                        }.getOrDefault(emptyList())
                    }
                    val officialDeferred = async {
                        runCatching {
                            catalogConnector.fetchOfficialMusicVideos(query = query, limit = 10, country = region)
                        }.getOrDefault(emptyList())
                    }
                    val archiveDeferred = async {
                        runCatching {
                            archiveVideoClient.fetchMusicVideos(query = query, rows = 6)
                        }.getOrDefault(emptyList())
                    }

                    val ytVideos = ytDeferred.await()
                    val official = officialDeferred.await()
                    val archive = archiveDeferred.await().map { v ->
                        v.copy(
                            streamUrl = NocturneStreamUri.build(
                                id = v.id,
                                title = v.title,
                                artist = v.artist,
                                durationSec = v.durationSec,
                                isVideo = true,
                                directFallbackUrl = v.streamUrl
                            ),
                            videoStreamUrl = NocturneStreamUri.build(
                                id = v.id,
                                title = v.title,
                                artist = v.artist,
                                durationSec = v.durationSec,
                                isVideo = true,
                                directFallbackUrl = v.videoStreamUrl ?: v.streamUrl
                            )
                        )
                    }
                    val combined = (ytVideos + official + archive).distinctBy { it.id }
                    if (query.isNullOrBlank() && combined.isNotEmpty()) {
                        dao.clearCategoryCache(cacheCategory)
                        dao.insertCachedTracks(
                            combined.mapIndexed { index, track ->
                                CachedTrackEntity.fromDomain(track, cacheCategory, index)
                            }
                        )
                    }
                    combined
                }
            }.recoverCatching { err ->
                if (query.isNullOrBlank()) {
                    val cached = dao.getCachedByCategory(cacheCategory).map { it.toDomain() }
                    if (cached.isNotEmpty()) return@recoverCatching cached
                }
                throw err
            }
        }

    suspend fun resolveLocalMediaUris(uris: List<Uri>): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            uris.mapNotNull { uri ->
                runCatching {
                    val resolver = context.contentResolver
                    val mime = resolver.getType(uri).orEmpty()
                    val isVideo = mime.startsWith("video/")
                    var fileName = "Device Media"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (idx >= 0) {
                                    fileName = cursor.getString(idx) ?: fileName
                                }
                            }
                        }

                    var title = fileName.substringBeforeLast('.')
                    var artist = "Local Library"
                    var durationSec = 0

                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                            ?.takeIf { it.isNotBlank() }?.let { title = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                            ?.takeIf { it.isNotBlank() }?.let { artist = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull()?.let { durationSec = (it / 1000L).toInt() }
                    } finally {
                        runCatching { retriever.release() }
                    }

                    NocturneTrack(
                        id = "local_${uri.toString().hashCode()}",
                        title = title,
                        artist = artist,
                        artworkUrl = null,
                        streamUrl = uri.toString(),
                        videoStreamUrl = if (isVideo) uri.toString() else null,
                        durationSec = durationSec,
                        genre = if (isVideo) "Local Video" else "Local Audio",
                        sourceLabel = "Device Storage",
                        isVideo = isVideo
                    )
                }.getOrNull()
            }
        }
}
