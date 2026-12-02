package com.example.data.connectors

import com.example.data.model.AudioQualityPreference
import com.example.data.model.ConnectorPreference
import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object JioSaavnCipher {
    private val DES_KEY = "38346591".toByteArray(Charsets.US_ASCII)

    fun decryptMediaUrl(encryptedBase64: String, prefer320: Boolean = true): String? {
        if (encryptedBase64.isBlank()) return null
        return runCatching {
            val decoded = Base64.getDecoder().decode(encryptedBase64.trim())
            val keySpec = SecretKeySpec(DES_KEY, "DES")
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val rawUrl = String(cipher.doFinal(decoded), Charsets.UTF_8).trim()
            if (!rawUrl.startsWith("http")) return null
            val httpsUrl = rawUrl.replaceFirst("http://", "https://")
            if (prefer320) {
                httpsUrl
                    .replace("_96.mp4", "_320.mp4")
                    .replace("_160.mp4", "_320.mp4")
            } else {
                httpsUrl
                    .replace("_96.mp4", "_160.mp4")
                    .replace("_320.mp4", "_160.mp4")
            }
        }.getOrNull()
    }

    fun cleanHtmlEntities(input: String): String {
        if (!input.contains('&')) return input.trim()
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}

class JioSaavnDirectConnector(
    private val httpClient: OkHttpClient
) : StreamConnector {

    override val id: ConnectorPreference = ConnectorPreference.SAAVN
    override val displayName: String = "JioSaavn 320k"

    private val apiEndpoint = "https://www.jiosaavn.com/api.php"

    override suspend fun resolveAudio(
        title: String,
        artist: String,
        durationSec: Int,
        quality: AudioQualityPreference
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        val cleanQuery = "${TrackMatcher.normalize(title)} ${TrackMatcher.normalize(artist)}".trim()
            .ifBlank { "$title $artist".trim() }

        val results = searchRawSongs(cleanQuery, limit = 8)
            ?: (if (artist.isNotBlank()) searchRawSongs(title, limit = 8) else null)
            ?: return@withContext null

        var bestItem: JSONObject? = null
        var bestScore = 30

        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val candTitle = JioSaavnCipher.cleanHtmlEntities(item.optString("title"))
            val moreInfo = item.optJSONObject("more_info")
            val candArtist = extractArtistString(item, moreInfo)
            val candDur = moreInfo?.optString("duration")?.toIntOrNull()
                ?: item.optInt("duration", 0)

            val score = TrackMatcher.scoreCandidate(
                targetTitle = title,
                targetArtist = artist,
                targetDurationSec = durationSec,
                candTitle = candTitle,
                candArtist = candArtist,
                candDurationSec = candDur
            )
            if (score > bestScore) {
                bestScore = score
                bestItem = item
            }
        }

        val song = bestItem ?: return@withContext null
        val moreInfo = song.optJSONObject("more_info") ?: return@withContext null
        val encrypted = moreInfo.optString("encrypted_media_url")
        val has320 = moreInfo.optString("320kbps").equals("true", ignoreCase = true)
        val want320 = quality != AudioQualityPreference.BALANCED

        val primaryUrl = JioSaavnCipher.decryptMediaUrl(encrypted, prefer320 = want320 && has320)
            ?: return@withContext null

        val verified = StreamProber.verifyPlayableUrl(httpClient, primaryUrl)
            ?: if (want320) {
                JioSaavnCipher.decryptMediaUrl(encrypted, prefer320 = false)
                    ?.let { StreamProber.verifyPlayableUrl(httpClient, it) }
            } else {
                null
            } ?: return@withContext null

        val actual320 = verified.contains("_320")
        ResolvedStream(
            audioUrl = verified,
            connectorName = displayName,
            qualityLabel = if (actual320) "320k AAC" else "160k AAC",
            mimeType = "audio/mp4",
            fileExtension = "m4a"
        )
    }

    suspend fun searchTracks(query: String, limit: Int = 25): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            val results = searchRawSongs(query, limit) ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    parseSongToTrack(obj)?.let(::add)
                }
            }
        }

    suspend fun fetchLaunchOverview(): Pair<List<NocturneTrack>, List<NocturnePlaylist>> =
        withContext(Dispatchers.IO) {
            val url = apiEndpoint.toHttpUrl().newBuilder()
                .addQueryParameter("__call", "webapi.getLaunchData")
                .addQueryParameter("_format", "json")
                .addQueryParameter("_marker", "0")
                .addQueryParameter("api_version", "4")
                .addQueryParameter("ctx", "web6dot0")
                .build()
                .toString()

            val body = executeGet(url) ?: return@withContext Pair(emptyList(), emptyList())
            val root = runCatching { JSONObject(body) }.getOrNull()
                ?: return@withContext Pair(emptyList(), emptyList())

            val tracks = mutableListOf<NocturneTrack>()
            val playlists = mutableListOf<NocturnePlaylist>()

            val trendingArr = root.optJSONArray("new_trending")
            if (trendingArr != null) {
                for (i in 0 until trendingArr.length()) {
                    val item = trendingArr.optJSONObject(i) ?: continue
                    when (item.optString("type")) {
                        "song" -> parseSongToTrack(item)?.let(tracks::add)
                        "playlist", "album" -> parsePlaylistItem(item)?.let(playlists::add)
                    }
                }
            }

            val topPlaylistsArr = root.optJSONArray("top_playlists")
            if (topPlaylistsArr != null) {
                for (i in 0 until topPlaylistsArr.length()) {
                    val item = topPlaylistsArr.optJSONObject(i) ?: continue
                    parsePlaylistItem(item)?.let(playlists::add)
                }
            }

            val chartsArr = root.optJSONArray("charts")
            if (chartsArr != null) {
                for (i in 0 until chartsArr.length()) {
                    val item = chartsArr.optJSONObject(i) ?: continue
                    parsePlaylistItem(item)?.let(playlists::add)
                }
            }

            Pair(tracks.distinctBy { it.id }, playlists.distinctBy { it.id })
        }

    suspend fun fetchPlaylistTracks(playlistId: String): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            val cleanId = playlistId.removePrefix("saavn_pl_")
            val url = apiEndpoint.toHttpUrl().newBuilder()
                .addQueryParameter("__call", "playlist.getDetails")
                .addQueryParameter("_format", "json")
                .addQueryParameter("_marker", "0")
                .addQueryParameter("api_version", "4")
                .addQueryParameter("ctx", "web6dot0")
                .addQueryParameter("listid", cleanId)
                .build()
                .toString()

            val body = executeGet(url) ?: return@withContext emptyList()
            val root = runCatching { JSONObject(body) }.getOrNull() ?: return@withContext emptyList()
            val list = root.optJSONArray("list") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until list.length()) {
                    val obj = list.optJSONObject(i) ?: continue
                    parseSongToTrack(obj)?.let(::add)
                }
            }
        }

    suspend fun pingLatencyMs(): Long? = withContext(Dispatchers.IO) {
        val url = apiEndpoint.toHttpUrl().newBuilder()
            .addQueryParameter("__call", "search.getResults")
            .addQueryParameter("_format", "json")
            .addQueryParameter("_marker", "0")
            .addQueryParameter("api_version", "4")
            .addQueryParameter("ctx", "web6dot0")
            .addQueryParameter("p", "1")
            .addQueryParameter("n", "1")
            .addQueryParameter("q", "weeknd")
            .build()
            .toString()
        val start = System.currentTimeMillis()
        val ok = executeGet(url) != null
        if (ok) (System.currentTimeMillis() - start).coerceAtLeast(1L) else null
    }

    private fun searchRawSongs(query: String, limit: Int): JSONArray? {
        val url = apiEndpoint.toHttpUrl().newBuilder()
            .addQueryParameter("__call", "search.getResults")
            .addQueryParameter("_format", "json")
            .addQueryParameter("_marker", "0")
            .addQueryParameter("api_version", "4")
            .addQueryParameter("ctx", "web6dot0")
            .addQueryParameter("p", "1")
            .addQueryParameter("n", limit.toString())
            .addQueryParameter("q", query.trim())
            .build()
            .toString()

        val body = executeGet(url) ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return root.optJSONArray("results")
    }

    private fun parseSongToTrack(obj: JSONObject): NocturneTrack? {
        val rawId = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val title = JioSaavnCipher.cleanHtmlEntities(obj.optString("title"))
        if (title.isBlank()) return null

        val moreInfo = obj.optJSONObject("more_info")
        val artist = extractArtistString(obj, moreInfo).ifBlank { "Artist" }
        val album = JioSaavnCipher.cleanHtmlEntities(moreInfo?.optString("album").orEmpty())
        val durationSec = moreInfo?.optString("duration")?.toIntOrNull()
            ?: obj.optInt("duration", 0)
        val artwork = obj.optString("image")
            .replace("150x150", "500x500")
            .replace("50x50", "500x500")
            .takeIf { it.startsWith("http") }

        val encrypted = moreInfo?.optString("encrypted_media_url").orEmpty()
        val has320 = moreInfo?.optString("320kbps").equals("true", ignoreCase = true)
        val directUrl = JioSaavnCipher.decryptMediaUrl(encrypted, prefer320 = has320)
        val trackId = "js_$rawId"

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
                isVideo = false,
                directFallbackUrl = directUrl
            ),
            durationSec = durationSec,
            genre = moreInfo?.optString("language")?.replaceFirstChar { it.uppercase() } ?: "Music",
            sourceLabel = "JioSaavn 320k"
        )
    }

    private fun parsePlaylistItem(obj: JSONObject): NocturnePlaylist? {
        val rawId = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val type = obj.optString("type")
        if (type != "playlist" && !obj.has("listname")) return null
        val name = JioSaavnCipher.cleanHtmlEntities(
            obj.optString("title").ifBlank { obj.optString("listname") }
        )
        if (name.isBlank()) return null
        val art = obj.optString("image")
            .replace("150x150", "500x500")
            .replace("50x50", "500x500")
            .takeIf { it.startsWith("http") }
        val count = obj.optJSONObject("more_info")?.optString("song_count")?.toIntOrNull()
            ?: obj.optInt("count", 0)
        return NocturnePlaylist(
            id = "saavn_pl_$rawId",
            name = name,
            creator = JioSaavnCipher.cleanHtmlEntities(
                obj.optString("subtitle").ifBlank { "Curated" }
            ),
            artworkUrl = art,
            trackCount = count
        )
    }

    private fun extractArtistString(item: JSONObject, moreInfo: JSONObject?): String {
        val artistMap = moreInfo?.optJSONObject("artistMap")
        val primary = artistMap?.optJSONArray("primary_artists")
        if (primary != null && primary.length() > 0) {
            val names = (0 until primary.length()).mapNotNull { i ->
                primary.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }
            }
            if (names.isNotEmpty()) {
                return JioSaavnCipher.cleanHtmlEntities(names.joinToString(", "))
            }
        }
        val artistsArr = artistMap?.optJSONArray("artists")
        if (artistsArr != null && artistsArr.length() > 0) {
            val names = (0 until minOf(artistsArr.length(), 3)).mapNotNull { i ->
                artistsArr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }
            }
            if (names.isNotEmpty()) {
                return JioSaavnCipher.cleanHtmlEntities(names.joinToString(", "))
            }
        }
        val subtitle = JioSaavnCipher.cleanHtmlEntities(item.optString("subtitle"))
        return subtitle.substringBefore(" - ").ifBlank { subtitle }
    }

    private fun executeGet(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Referer", "https://www.jiosaavn.com/")
                .header("User-Agent", StreamProber.MOBILE_UA)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }
}
