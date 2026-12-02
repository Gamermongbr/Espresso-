package com.example.data.connectors

import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class SpotifyProfile(
    val id: String,
    val displayName: String,
    val imageUrl: String?,
    val product: String
)

data class SpotifyTokenResult(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long
)

data class SpotifyAccountOverview(
    val profile: SpotifyProfile?,
    val topTracks: List<NocturneTrack>,
    val likedTracks: List<NocturneTrack>,
    val recentlyPlayed: List<NocturneTrack>,
    val playlists: List<NocturnePlaylist>
)

data class SpotifyCollectionResult(
    val playlist: NocturnePlaylist,
    val tracks: List<NocturneTrack>
)

object SpotifyPkceHelper {
    const val REDIRECT_URI = "nocturne://spotify-callback"
    private const val SCOPES =
        "user-read-private user-read-email user-library-read playlist-read-private playlist-read-collaborative user-top-read user-read-recently-played"

    fun generateVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun buildAuthorizeUrl(clientId: String, codeChallenge: String): String {
        return "https://accounts.spotify.com/authorize".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId.trim())
            .addQueryParameter("response_type", "code")
            .addQueryParameter("redirect_uri", REDIRECT_URI)
            .addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("code_challenge", codeChallenge)
            .addQueryParameter("scope", SCOPES)
            .build()
            .toString()
    }
}

object SpotifyLinkParser {
    private val urlRegex = Regex(
        "(?:open\\.spotify\\.com/(?:intl-[a-z]+/)?(playlist|album|track)/|spotify:(playlist|album|track):)([A-Za-z0-9]+)"
    )

    fun extractEntity(input: String): Pair<String, String>? {
        val trimmed = input.trim()
        val match = urlRegex.find(trimmed) ?: return null
        val type = match.groupValues[1].ifBlank { match.groupValues[2] }
        val id = match.groupValues[3]
        if (type.isBlank() || id.isBlank()) return null
        return type to id
    }

    fun parseEmbedHtml(html: String, type: String, id: String): SpotifyCollectionResult? {
        val marker = "<script id=\"__NEXT_DATA__\" type=\"application/json\">"
        val startIdx = html.indexOf(marker)
        if (startIdx < 0) return null
        val jsonStart = startIdx + marker.length
        val jsonEnd = html.indexOf("</script>", jsonStart)
        if (jsonEnd <= jsonStart) return null
        val jsonText = html.substring(jsonStart, jsonEnd)
        return parseEmbedNextDataJson(jsonText, type, id)
    }

    fun parseEmbedNextDataJson(jsonText: String, type: String, id: String): SpotifyCollectionResult? {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val entity = root
            .optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity")
            ?: return null

        val name = entity.optString("name")
            .ifBlank { entity.optString("title") }
            .ifBlank { "Spotify ${type.replaceFirstChar { it.uppercase() }}" }
        val creator = entity.optString("subtitle").ifBlank { "Spotify" }

        val sources = entity.optJSONObject("coverArt")?.optJSONArray("sources")
        var coverUrl: String? = null
        if (sources != null && sources.length() > 0) {
            coverUrl = (0 until sources.length())
                .mapNotNull { sources.optJSONObject(it) }
                .maxByOrNull { it.optInt("width", 0) }
                ?.optString("url")
                ?.takeIf { it.startsWith("http") }
        }

        val tracks = mutableListOf<NocturneTrack>()
        val trackList = entity.optJSONArray("trackList")
        if (trackList != null && trackList.length() > 0) {
            for (i in 0 until trackList.length()) {
                val item = trackList.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val artist = item.optString("subtitle")
                    .replace("\u00A0", " ")
                    .trim()
                    .ifBlank { creator }
                if (title.isBlank()) continue
                val durSec = (item.optLong("duration", 0L) / 1000L).toInt().coerceAtLeast(0)
                val uri = item.optString("uri").ifBlank { "sp_${id}_$i" }
                val uid = uri.substringAfterLast(':')
                val trackId = "sp_$uid"
                tracks.add(
                    NocturneTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        album = name,
                        artworkUrl = coverUrl,
                        streamUrl = NocturneStreamUri.build(
                            id = trackId,
                            title = title,
                            artist = artist,
                            durationSec = durSec,
                            isVideo = false
                        ),
                        durationSec = durSec,
                        genre = "Spotify",
                        sourceLabel = "Spotify -> Stream"
                    )
                )
            }
        } else if (type == "track") {
            val title = entity.optString("name").ifBlank { entity.optString("title") }.trim()
            val artistsArr = entity.optJSONArray("artists")
            val artist = if (artistsArr != null && artistsArr.length() > 0) {
                (0 until artistsArr.length())
                    .mapNotNull { artistsArr.optJSONObject(it)?.optString("name") }
                    .joinToString(", ")
            } else creator
            val durSec = (entity.optLong("duration", 0L) / 1000L).toInt().coerceAtLeast(0)
            if (title.isNotBlank()) {
                val trackId = "sp_$id"
                tracks.add(
                    NocturneTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        album = name,
                        artworkUrl = coverUrl,
                        streamUrl = NocturneStreamUri.build(
                            id = trackId,
                            title = title,
                            artist = artist,
                            durationSec = durSec,
                            isVideo = false
                        ),
                        durationSec = durSec,
                        genre = "Spotify",
                        sourceLabel = "Spotify -> Stream"
                    )
                )
            }
        }

        if (tracks.isEmpty()) return null
        return SpotifyCollectionResult(
            playlist = NocturnePlaylist(
                id = "spotify_${type}_$id",
                name = name,
                creator = creator,
                artworkUrl = coverUrl,
                trackCount = tracks.size,
                description = "Spotify $type"
            ),
            tracks = tracks
        )
    }
}

class SpotifyConnector(
    private val httpClient: OkHttpClient
) {
    suspend fun exchangeCode(
        clientId: String,
        code: String,
        codeVerifier: String
    ): Result<SpotifyTokenResult> = withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("grant_type", "authorization_code")
                .add("code", code.trim())
                .add("redirect_uri", SpotifyPkceHelper.REDIRECT_URI)
                .add("code_verifier", codeVerifier)
                .build()

            val req = Request.Builder()
                .url("https://accounts.spotify.com/api/token")
                .post(body)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(text).optString("error_description") }.getOrNull()
                    error(err?.takeIf { it.isNotBlank() } ?: "Spotify auth failed (${resp.code})")
                }
                val json = JSONObject(text)
                val access = json.getString("access_token")
                val refresh = json.optString("refresh_token")
                val expiresIn = json.optLong("expires_in", 3600L)
                SpotifyTokenResult(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtMs = System.currentTimeMillis() + (expiresIn - 60L).coerceAtLeast(60L) * 1000L
                )
            }
        }
    }

    suspend fun refreshToken(
        clientId: String,
        refreshToken: String
    ): Result<SpotifyTokenResult> = withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .build()

            val req = Request.Builder()
                .url("https://accounts.spotify.com/api/token")
                .post(body)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Refresh failed (${resp.code})")
                val json = JSONObject(text)
                SpotifyTokenResult(
                    accessToken = json.getString("access_token"),
                    refreshToken = json.optString("refresh_token").ifBlank { refreshToken },
                    expiresAtMs = System.currentTimeMillis() +
                        (json.optLong("expires_in", 3600L) - 60L).coerceAtLeast(60L) * 1000L
                )
            }
        }
    }

    suspend fun fetchUserProfile(accessToken: String): SpotifyProfile? =
        withContext(Dispatchers.IO) {
            val body = getAuthorized("https://api.spotify.com/v1/me", accessToken) ?: return@withContext null
            val json = runCatching { JSONObject(body) }.getOrNull() ?: return@withContext null
            val images = json.optJSONArray("images")
            val imageUrl = images?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
            SpotifyProfile(
                id = json.optString("id"),
                displayName = json.optString("display_name").ifBlank { "Spotify Listener" },
                imageUrl = imageUrl,
                product = json.optString("product").replaceFirstChar { it.uppercase() }
            )
        }

    suspend fun fetchAccountOverview(accessToken: String): SpotifyAccountOverview =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val profileDeferred = async { fetchUserProfile(accessToken) }
                val playlistsDeferred = async { fetchUserPlaylists(accessToken) }
                val likedDeferred = async { fetchLikedSongs(accessToken) }
                val topDeferred = async { fetchTopTracks(accessToken) }
                val recentDeferred = async { fetchRecentlyPlayed(accessToken) }

                SpotifyAccountOverview(
                    profile = profileDeferred.await(),
                    topTracks = topDeferred.await(),
                    likedTracks = likedDeferred.await(),
                    recentlyPlayed = recentDeferred.await(),
                    playlists = playlistsDeferred.await()
                )
            }
        }

    suspend fun fetchAuthenticatedCollectionTracks(
        accessToken: String,
        playlistOrAlbumId: String
    ): List<NocturneTrack> = withContext(Dispatchers.IO) {
        val rawId = playlistOrAlbumId
            .removePrefix("spotify_playlist_")
            .removePrefix("spotify_album_")
            .removePrefix("sp_pl_")
        val isAlbum = playlistOrAlbumId.startsWith("spotify_album_")
        val url = if (isAlbum) {
            "https://api.spotify.com/v1/albums/$rawId/tracks?limit=50"
        } else {
            "https://api.spotify.com/v1/playlists/$rawId/tracks?limit=50"
        }
        val body = getAuthorized(url, accessToken) ?: return@withContext emptyList()
        val items = runCatching { JSONObject(body).optJSONArray("items") }.getOrNull()
            ?: return@withContext emptyList()
        buildList {
            for (i in 0 until items.length()) {
                val entry = items.optJSONObject(i) ?: continue
                val trackObj = if (isAlbum) entry else entry.optJSONObject("track") ?: continue
                parseSpotifyTrackObject(trackObj)?.let(::add)
            }
        }
    }

    suspend fun fetchPublicCollection(linkOrId: String): Result<SpotifyCollectionResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (type, id) = SpotifyLinkParser.extractEntity(linkOrId)
                    ?: error("Paste a valid Spotify playlist, album, or track URL")
                val embedUrl = "https://open.spotify.com/embed/$type/$id"
                val req = Request.Builder()
                    .url(embedUrl)
                    .header("User-Agent", StreamProber.MOBILE_UA)
                    .build()
                val html = httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Could not load Spotify link (HTTP ${resp.code})")
                    resp.body?.string().orEmpty()
                }
                SpotifyLinkParser.parseEmbedHtml(html, type, id)
                    ?: error("This Spotify playlist may be empty or private. Connect your Spotify account to load private playlists.")
            }
        }

    private fun fetchUserPlaylists(accessToken: String): List<NocturnePlaylist> {
        val body = getAuthorized("https://api.spotify.com/v1/me/playlists?limit=30", accessToken)
            ?: return emptyList()
        val items = runCatching { JSONObject(body).optJSONArray("items") }.getOrNull()
            ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").trim().ifBlank { continue }
                val owner = obj.optJSONObject("owner")?.optString("display_name").orEmpty().ifBlank { "Spotify" }
                val art = obj.optJSONArray("images")?.optJSONObject(0)?.optString("url")
                    ?.takeIf { it.startsWith("http") }
                val total = obj.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                add(
                    NocturnePlaylist(
                        id = "spotify_playlist_$id",
                        name = name,
                        creator = owner,
                        artworkUrl = art,
                        trackCount = total
                    )
                )
            }
        }
    }

    private fun fetchLikedSongs(accessToken: String): List<NocturneTrack> {
        val body = getAuthorized("https://api.spotify.com/v1/me/tracks?limit=30", accessToken)
            ?: return emptyList()
        val items = runCatching { JSONObject(body).optJSONArray("items") }.getOrNull()
            ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val trackObj = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                parseSpotifyTrackObject(trackObj)?.let(::add)
            }
        }
    }

    private fun fetchTopTracks(accessToken: String): List<NocturneTrack> {
        val body = getAuthorized(
            "https://api.spotify.com/v1/me/top/tracks?limit=25&time_range=short_term",
            accessToken
        ) ?: return emptyList()
        val items = runCatching { JSONObject(body).optJSONArray("items") }.getOrNull()
            ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val trackObj = items.optJSONObject(i) ?: continue
                parseSpotifyTrackObject(trackObj)?.let(::add)
            }
        }
    }

    private fun fetchRecentlyPlayed(accessToken: String): List<NocturneTrack> {
        val body = getAuthorized(
            "https://api.spotify.com/v1/me/player/recently-played?limit=20",
            accessToken
        ) ?: return emptyList()
        val items = runCatching { JSONObject(body).optJSONArray("items") }.getOrNull()
            ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val trackObj = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                parseSpotifyTrackObject(trackObj)?.let(::add)
            }
        }.distinctBy { it.id }
    }

    private fun parseSpotifyTrackObject(obj: JSONObject): NocturneTrack? {
        val rawId = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("name").trim()
        if (title.isBlank()) return null

        val artistsArr: JSONArray? = obj.optJSONArray("artists")
        val artist = if (artistsArr != null && artistsArr.length() > 0) {
            (0 until artistsArr.length())
                .mapNotNull { artistsArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
                .joinToString(", ")
                .ifBlank { "Artist" }
        } else "Artist"

        val albumObj = obj.optJSONObject("album")
        val albumName = albumObj?.optString("name").orEmpty()
        val art = albumObj?.optJSONArray("images")?.optJSONObject(0)?.optString("url")
            ?.takeIf { it.startsWith("http") }
        val durationSec = (obj.optLong("duration_ms", 0L) / 1000L).toInt().coerceAtLeast(0)
        val trackId = "sp_$rawId"

        return NocturneTrack(
            id = trackId,
            title = title,
            artist = artist,
            album = albumName,
            artworkUrl = art,
            streamUrl = NocturneStreamUri.build(
                id = trackId,
                title = title,
                artist = artist,
                durationSec = durationSec,
                isVideo = false
            ),
            durationSec = durationSec,
            genre = "Spotify",
            sourceLabel = "Spotify -> Stream"
        )
    }

    private fun getAuthorized(url: String, accessToken: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }
}
