package com.example.data.connectors

import android.net.Uri
import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

object NocturneStreamUri {
    data class Payload(
        val id: String,
        val title: String,
        val artist: String,
        val durationSec: Int,
        val isVideo: Boolean,
        val directFallbackUrl: String?,
        val ytUrl: String? = null
    )

    fun build(
        id: String,
        title: String,
        artist: String,
        durationSec: Int,
        isVideo: Boolean = false,
        directFallbackUrl: String? = null,
        ytUrl: String? = null
    ): String {
        val builder = Uri.Builder()
            .scheme("nocturne")
            .authority("track")
            .appendQueryParameter("id", id)
            .appendQueryParameter("title", title)
            .appendQueryParameter("artist", artist)
            .appendQueryParameter("dur", durationSec.toString())
            .appendQueryParameter("video", if (isVideo) "1" else "0")
        if (!directFallbackUrl.isNullOrBlank()) {
            builder.appendQueryParameter("direct", directFallbackUrl)
        }
        if (!ytUrl.isNullOrBlank()) {
            builder.appendQueryParameter("yt", ytUrl)
        }
        return builder.build().toString()
    }

    fun parse(uri: Uri): Payload? {
        if (uri.scheme != "nocturne") return null
        val id = uri.getQueryParameter("id") ?: return null
        val title = uri.getQueryParameter("title") ?: return null
        val artist = uri.getQueryParameter("artist").orEmpty()
        val dur = uri.getQueryParameter("dur")?.toIntOrNull() ?: 0
        val isVideo = uri.getQueryParameter("video") == "1"
        val direct = uri.getQueryParameter("direct")?.takeIf { it.isNotBlank() }
        val yt = uri.getQueryParameter("yt")?.takeIf { it.isNotBlank() }
        return Payload(
            id = id,
            title = title,
            artist = artist,
            durationSec = dur,
            isVideo = isVideo,
            directFallbackUrl = direct,
            ytUrl = yt
        )
    }
}

class CatalogMetadataConnector(
    private val httpClient: OkHttpClient,
    private val jioSaavn: JioSaavnDirectConnector = JioSaavnDirectConnector(httpClient)
) {
    private val appleGenreCodes = mapOf(
        "Pop" to "34",
        "Hip-Hop/Rap" to "18",
        "Electronic" to "17",
        "R&B/Soul" to "15",
        "Rock" to "21",
        "Alternative" to "20",
        "Jazz" to "11"
    )

    private val deezerGenreIds = mapOf(
        "Pop" to "132",
        "Hip-Hop/Rap" to "116",
        "Electronic" to "106",
        "R&B/Soul" to "165",
        "Rock" to "152",
        "Alternative" to "85",
        "Jazz" to "129"
    )

    suspend fun getTopTracks(
        region: String = "us",
        genre: String? = null,
        limit: Int = 25
    ): List<NocturneTrack> = withContext(Dispatchers.IO) {
        val normalizedGenre = genre?.takeIf { it != "All" }

        if (normalizedGenre == "Lo-Fi") {
            return@withContext searchTracks("lofi chill beats", limit = limit, country = region)
        }

        if (normalizedGenre != null) {
            return@withContext coroutineScope {
                val deezerDeferred = async {
                    val gId = deezerGenreIds[normalizedGenre]
                    if (gId != null) fetchDeezerGenreCharts(gId, limit) else emptyList()
                }
                val itunesDeferred = async {
                    val code = appleGenreCodes[normalizedGenre]
                    if (code != null) fetchLegacyItunesRssSongs(region, code, limit) else emptyList()
                }
                val dz = deezerDeferred.await()
                val it = itunesDeferred.await()
                val merged = mergeUniqueTracks(dz, it).take(limit)
                if (merged.isNotEmpty()) merged else searchTracks(normalizedGenre, limit, region)
            }
        }

        coroutineScope {
            val espressoDeferred = async {
                runCatching {
                    searchDeezerTracks("Sabrina Carpenter Espresso", limit = 1)
                        .ifEmpty { jioSaavn.searchTracks("Sabrina Carpenter Espresso", limit = 1) }
                }.getOrDefault(emptyList())
            }
            val deezerDeferred = async { fetchDeezerChartTracks(40) }
            val appleDeferred = async {
                fetchAppleRssV2Songs(region, 25).ifEmpty {
                    fetchLegacyItunesRssSongs(region, null, 25)
                }
            }
            val saavnDeferred = async {
                runCatching { jioSaavn.fetchLaunchOverview().first }.getOrDefault(emptyList())
            }

            val espresso = espressoDeferred.await().map { it.copy(title = "Espresso", sourceLabel = "Featured") }
            val dz = deezerDeferred.await().filterNot { isSeasonalNoise(it.title) }
            val apple = appleDeferred.await().filterNot { isSeasonalNoise(it.title) }
            val saavn = saavnDeferred.await().filterNot { isSeasonalNoise(it.title) }

            val combined = if (region.equals("in", ignoreCase = true)) {
                mergeUniqueTracks(espresso, saavn, dz, apple).take(30)
            } else {
                val primary = mergeUniqueTracks(espresso, dz, apple)
                if (primary.isNotEmpty()) {
                    mergeUniqueTracks(primary, saavn.take(8)).take(30)
                } else {
                    saavn.take(30)
                }
            }
            combined
        }
    }

    private fun isSeasonalNoise(title: String): Boolean {
        val low = title.lowercase()
        return low.contains("christmas") ||
            low.contains("jingle bell") ||
            low.contains("santa claus") ||
            low.contains("mistletoe") ||
            low.contains("xmas")
    }

    suspend fun getTopCollections(
        region: String = "us",
        limit: Int = 14
    ): List<NocturnePlaylist> = withContext(Dispatchers.IO) {
        coroutineScope {
            val deezerDeferred = async { fetchDeezerChartPlaylists(limit + 6) }
            val saavnDeferred = async {
                runCatching { jioSaavn.fetchLaunchOverview().second }.getOrDefault(emptyList())
            }
            val appleDeferred = async { fetchAppleRssV2Albums(region) }

            val dz = deezerDeferred.await().filterNot { isSeasonalNoise(it.name) }
            val saavn = saavnDeferred.await().filterNot { isSeasonalNoise(it.name) }
            val apple = appleDeferred.await().filterNot { isSeasonalNoise(it.name) }

            val ordered = if (region.equals("in", ignoreCase = true)) {
                saavn + dz + apple
            } else {
                dz + apple + saavn
            }
            ordered.distinctBy { it.id }.take(limit)
        }
    }

    suspend fun getCollectionTracks(collectionId: String): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            when {
                collectionId.startsWith("saavn_pl_") -> {
                    jioSaavn.fetchPlaylistTracks(collectionId)
                }

                collectionId.startsWith("deezer_pl_") -> {
                    fetchDeezerPlaylistTracks(collectionId.removePrefix("deezer_pl_"))
                }

                else -> {
                    val rawId = collectionId.removePrefix("album_")
                    val url = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                        .addQueryParameter("id", rawId)
                        .addQueryParameter("entity", "song")
                        .build()
                        .toString()

                    val body = executeGet(url) ?: return@withContext emptyList()
                    val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
                    buildList {
                        for (i in 0 until results.length()) {
                            val obj = results.optJSONObject(i) ?: continue
                            if (obj.optString("wrapperType") != "track") continue
                            parseItunesSearchTrack(obj)?.let(::add)
                        }
                    }
                }
            }
        }

    suspend fun searchTracks(
        query: String,
        limit: Int = 25,
        country: String = "us"
    ): List<NocturneTrack> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        coroutineScope {
            val saavnDeferred = async {
                runCatching { jioSaavn.searchTracks(query, limit = 14) }.getOrDefault(emptyList())
            }
            val deezerDeferred = async {
                runCatching { searchDeezerTracks(query, limit = 16) }.getOrDefault(emptyList())
            }
            val saavnTracks = saavnDeferred.await()
            val deezerTracks = deezerDeferred.await()

            val merged = if (country.equals("in", ignoreCase = true)) {
                mergeUniqueTracks(saavnTracks, deezerTracks)
            } else {
                mergeUniqueTracks(deezerTracks, saavnTracks)
            }
            if (merged.isNotEmpty()) {
                return@coroutineScope merged.take(limit)
            }

            // Fallback to iTunes Search API if both above failed
            searchItunesFallback(query, limit, country)
        }
    }

    suspend fun fetchOfficialMusicVideos(
        query: String? = null,
        limit: Int = 14,
        country: String = "us"
    ): List<NocturneTrack> = withContext(Dispatchers.IO) {
        val effectiveQuery = if (query.isNullOrBlank()) "official music video" else query.trim()
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", effectiveQuery)
            .addQueryParameter("country", country)
            .addQueryParameter("media", "musicVideo")
            .addQueryParameter("entity", "musicVideo")
            .addQueryParameter("limit", limit.toString())
            .build()
            .toString()

        val body = executeGet(url) ?: return@withContext emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val idNum = obj.optLong("trackId", 0L)
                val title = obj.optString("trackName").trim()
                val artist = obj.optString("artistName").trim()
                if (idNum == 0L || title.isBlank() || artist.isBlank()) continue
                val durationSec = (obj.optLong("trackTimeMillis", 0L) / 1000L).toInt()
                    .takeIf { it > 0 } ?: 210
                val artwork = upgradeAppleArtwork(obj.optString("artworkUrl100"))
                val genre = obj.optString("primaryGenreName").ifBlank { "Music Video" }
                val trackId = "mv_$idNum"
                val streamUri = NocturneStreamUri.build(
                    id = trackId,
                    title = title,
                    artist = artist,
                    durationSec = durationSec,
                    isVideo = true
                )
                add(
                    NocturneTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        album = obj.optString("collectionName"),
                        artworkUrl = artwork,
                        streamUrl = streamUri,
                        videoStreamUrl = streamUri,
                        durationSec = durationSec,
                        genre = genre,
                        sourceLabel = "Music Videos",
                        isVideo = true
                    )
                )
            }
        }
    }

    private fun fetchDeezerChartTracks(limit: Int): List<NocturneTrack> {
        val body = executeGet("https://api.deezer.com/chart/0/tracks?limit=$limit") ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        return parseDeezerTrackArray(data, sourceLabel = "Top Charts")
    }

    private fun fetchDeezerGenreCharts(genreId: String, limit: Int): List<NocturneTrack> {
        val body = executeGet("https://api.deezer.com/chart/$genreId/tracks?limit=$limit") ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        return parseDeezerTrackArray(data, sourceLabel = "Genre Chart")
    }

    private fun fetchDeezerChartPlaylists(limit: Int): List<NocturnePlaylist> {
        val body = executeGet("https://api.deezer.com/chart/0/playlists?limit=$limit") ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L).takeIf { it > 0L } ?: continue
                val title = obj.optString("title").trim()
                if (title.isBlank()) continue
                val creator = obj.optJSONObject("user")?.optString("name")?.ifBlank { "Curated" } ?: "Curated"
                val art = obj.optString("picture_xl")
                    .ifBlank { obj.optString("picture_big") }
                    .ifBlank { obj.optString("picture_medium") }
                    .takeIf { it.startsWith("http") }
                val count = obj.optInt("nb_tracks", 0)
                add(
                    NocturnePlaylist(
                        id = "deezer_pl_$id",
                        name = title,
                        creator = creator,
                        artworkUrl = art,
                        trackCount = count
                    )
                )
            }
        }
    }

    private fun fetchDeezerPlaylistTracks(playlistId: String): List<NocturneTrack> {
        val body = executeGet("https://api.deezer.com/playlist/$playlistId/tracks?limit=50") ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        return parseDeezerTrackArray(data, sourceLabel = "Playlist")
    }

    private fun searchDeezerTracks(query: String, limit: Int): List<NocturneTrack> {
        val url = "https://api.deezer.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query.trim())
            .addQueryParameter("limit", limit.toString())
            .build()
            .toString()
        val body = executeGet(url) ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        return parseDeezerTrackArray(data, sourceLabel = "Catalog")
    }

    private fun parseDeezerTrackArray(arr: org.json.JSONArray, sourceLabel: String): List<NocturneTrack> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val idNum = obj.optLong("id", 0L)
                val title = obj.optString("title").trim()
                val artist = obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
                if (idNum == 0L || title.isBlank() || artist.isBlank()) continue
                val durationSec = obj.optInt("duration", 0).coerceAtLeast(0)
                val albumObj = obj.optJSONObject("album")
                val album = albumObj?.optString("title").orEmpty()
                val art = albumObj?.optString("cover_xl")
                    ?.ifBlank { albumObj.optString("cover_big") }
                    ?.ifBlank { albumObj.optString("cover_medium") }
                    ?.takeIf { it.startsWith("http") }
                val trackId = "dz_$idNum"
                add(
                    NocturneTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        album = album,
                        artworkUrl = art,
                        streamUrl = NocturneStreamUri.build(
                            id = trackId,
                            title = title,
                            artist = artist,
                            durationSec = durationSec,
                            isVideo = false
                        ),
                        durationSec = durationSec,
                        genre = "Music",
                        sourceLabel = sourceLabel
                    )
                )
            }
        }
    }

    private fun searchItunesFallback(query: String, limit: Int, country: String): List<NocturneTrack> {
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", query.trim())
            .addQueryParameter("country", country)
            .addQueryParameter("media", "music")
            .addQueryParameter("entity", "song")
            .addQueryParameter("limit", limit.toString())
            .build()
            .toString()
        val body = executeGet(url) ?: return emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                parseItunesSearchTrack(obj)?.let(::add)
            }
        }
    }

    private fun fetchAppleRssV2Songs(region: String, limit: Int): List<NocturneTrack> {
        val validLimit = when {
            limit <= 10 -> 10
            limit <= 25 -> 25
            else -> 50
        }
        val urls = listOf(
            "https://rss.marketingtools.apple.com/api/v2/$region/music/most-played/$validLimit/songs.json",
            "https://rss.applemarketingtools.com/api/v2/$region/music/most-played/$validLimit/songs.json"
        )
        for (url in urls) {
            val body = executeGet(url) ?: continue
            val results = JSONObject(body).optJSONObject("feed")?.optJSONArray("results") ?: continue
            val parsed = buildList {
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val rawId = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("name").trim()
                    val artist = obj.optString("artistName").trim()
                    if (title.isBlank() || artist.isBlank()) continue
                    val artwork = upgradeAppleArtwork(obj.optString("artworkUrl100"))
                    val genre = obj.optJSONArray("genres")
                        ?.optJSONObject(0)
                        ?.optString("name")
                        ?.takeIf { it.isNotBlank() && !it.equals("Music", true) }
                        ?: "Chart"
                    val trackId = "cat_$rawId"
                    add(
                        NocturneTrack(
                            id = trackId,
                            title = title,
                            artist = artist,
                            artworkUrl = artwork,
                            streamUrl = NocturneStreamUri.build(
                                id = trackId,
                                title = title,
                                artist = artist,
                                durationSec = 0,
                                isVideo = false
                            ),
                            durationSec = 0,
                            genre = genre,
                            sourceLabel = "Top Charts"
                        )
                    )
                }
            }
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun fetchAppleRssV2Albums(region: String): List<NocturnePlaylist> {
        val urls = listOf(
            "https://rss.marketingtools.apple.com/api/v2/$region/music/most-played/25/albums.json",
            "https://rss.applemarketingtools.com/api/v2/$region/music/most-played/25/albums.json"
        )
        for (url in urls) {
            val body = executeGet(url) ?: continue
            val results = JSONObject(body).optJSONObject("feed")?.optJSONArray("results") ?: continue
            val albums = buildList {
                for (i in 0 until minOf(results.length(), 12)) {
                    val obj = results.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val artist = obj.optString("artistName").ifBlank { "Artist" }
                    val art = upgradeAppleArtwork(obj.optString("artworkUrl100"))
                    add(
                        NocturnePlaylist(
                            id = "album_$id",
                            name = name,
                            creator = artist,
                            artworkUrl = art,
                            trackCount = 0
                        )
                    )
                }
            }
            if (albums.isNotEmpty()) return albums
        }
        return emptyList()
    }

    private fun fetchLegacyItunesRssSongs(
        region: String,
        genreCode: String?,
        limit: Int
    ): List<NocturneTrack> {
        val genrePart = if (genreCode != null) "/genre=$genreCode" else ""
        val url = "https://itunes.apple.com/$region/rss/topsongs/limit=$limit$genrePart/json"
        val body = executeGet(url) ?: return emptyList()
        val entries = JSONObject(body).optJSONObject("feed")?.optJSONArray("entry") ?: return emptyList()
        return buildList {
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val title = entry.optJSONObject("im:name")?.optString("label")?.trim().orEmpty()
                val artist = entry.optJSONObject("im:artist")?.optString("label")?.trim().orEmpty()
                val rawId = entry.optJSONObject("id")?.optJSONObject("attributes")?.optString("im:id").orEmpty()
                if (title.isBlank() || artist.isBlank() || rawId.isBlank()) continue

                val images = entry.optJSONArray("im:image")
                val rawArt = if (images != null && images.length() > 0) {
                    images.optJSONObject(images.length() - 1)?.optString("label").orEmpty()
                } else ""
                val artwork = upgradeAppleArtwork(rawArt)
                val genre = entry.optJSONObject("category")
                    ?.optJSONObject("attributes")
                    ?.optString("label")
                    ?.takeIf { it.isNotBlank() } ?: "Chart"
                val album = entry.optJSONObject("im:collection")
                    ?.optJSONObject("im:name")
                    ?.optString("label")
                    .orEmpty()
                val trackId = "cat_$rawId"
                add(
                    NocturneTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        album = album,
                        artworkUrl = artwork,
                        streamUrl = NocturneStreamUri.build(
                            id = trackId,
                            title = title,
                            artist = artist,
                            durationSec = 0,
                            isVideo = false
                        ),
                        durationSec = 0,
                        genre = genre,
                        sourceLabel = "Top Charts"
                    )
                )
            }
        }
    }

    private fun mergeUniqueTracks(vararg lists: List<NocturneTrack>): List<NocturneTrack> {
        val seen = HashSet<String>()
        val result = ArrayList<NocturneTrack>()
        for (list in lists) {
            for (track in list) {
                val sig = "${TrackMatcher.normalize(track.title)}|${TrackMatcher.normalize(track.artist).substringBefore(' ')}"
                if (seen.add(sig)) {
                    result.add(track)
                }
            }
        }
        return result
    }

    private fun parseItunesSearchTrack(obj: JSONObject): NocturneTrack? {
        val idNum = obj.optLong("trackId", 0L)
        val title = obj.optString("trackName").trim()
        val artist = obj.optString("artistName").trim()
        if (idNum == 0L || title.isBlank() || artist.isBlank()) return null

        val durationSec = (obj.optLong("trackTimeMillis", 0L) / 1000L).toInt().coerceAtLeast(0)
        val artwork = upgradeAppleArtwork(obj.optString("artworkUrl100"))
        val genre = obj.optString("primaryGenreName").ifBlank { "Music" }
        val album = obj.optString("collectionName")
        val trackId = "cat_$idNum"

        return NocturneTrack(
            id = trackId,
            title = title,
            artist = artist,
            album = album,
            artworkUrl = artwork,
            streamUrl = NocturneStreamUri.build(
                id = trackId,
                title = title,
                artist = artist,
                durationSec = durationSec,
                isVideo = false
            ),
            durationSec = durationSec,
            genre = genre,
            sourceLabel = "Catalog"
        )
    }

    private fun upgradeAppleArtwork(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw
            .replace("100x100bb", "600x600bb")
            .replace("170x170bb", "600x600bb")
            .replace("60x60bb", "600x600bb")
            .replace("55x55bb", "600x600bb")
    }

    private fun executeGet(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", StreamProber.MOBILE_UA)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }
}
