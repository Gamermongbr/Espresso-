package com.example.data.connectors

import com.example.data.model.AudioQualityPreference
import com.example.data.model.ConnectorPreference
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.Normalizer
import kotlin.math.abs

data class ResolvedStream(
    val audioUrl: String,
    val videoUrl: String? = null,
    val connectorName: String,
    val qualityLabel: String,
    val mimeType: String = "audio/mp4",
    val fileExtension: String = "m4a"
)

data class ConnectorHealth(
    val preference: ConnectorPreference,
    val name: String,
    val isHealthy: Boolean,
    val latencyMs: Long,
    val statusText: String,
    val qualityBadge: String
)

interface StreamConnector {
    val id: ConnectorPreference
    val displayName: String

    suspend fun resolveAudio(
        title: String,
        artist: String,
        durationSec: Int,
        quality: AudioQualityPreference
    ): ResolvedStream?

    suspend fun resolveVideo(
        title: String,
        artist: String,
        durationSec: Int
    ): ResolvedStream? = null
}

object TrackMatcher {

    private val junkBracketPattern = Regex(
        "\\((feat|ft|official|lyric|audio|video|hd|hq|explicit|clean|remaster)[^)]*\\)",
        RegexOption.IGNORE_CASE
    )
    private val squareBracketPattern = Regex("\\[[^]]*\\]")
    private val nonWordPattern = Regex("[^a-z0-9\\s]")
    private val remixKeywords = listOf(
        "remix", "nightcore", "sped up", "slowed", "reverb",
        "8d", "karaoke", "cover", "tribute", "instrumental", "live"
    )

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return decomposed
            .replace(junkBracketPattern, " ")
            .replace(squareBracketPattern, " ")
            .lowercase()
            .replace("&", " ")
            .replace("feat.", " ")
            .replace("ft.", " ")
            .replace(nonWordPattern, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun scoreCandidate(
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int,
        candTitle: String,
        candArtist: String,
        candDurationSec: Int
    ): Int {
        val normTargetTitle = normalize(targetTitle)
        val normTargetArtist = normalize(targetArtist)
        val normCandTitle = normalize(candTitle)
        val normCandArtist = normalize(candArtist)
        val rawCandLower = "$candTitle $candArtist".lowercase()
        val rawTargetLower = "$targetTitle $targetArtist".lowercase()

        if (normTargetTitle.isBlank() || normCandTitle.isBlank()) return -100

        var score = 0

        val targetTitleTokens = normTargetTitle.split(" ").filter { it.length > 1 }.toSet()
        val candTitleTokens = normCandTitle.split(" ").filter { it.length > 1 }.toSet()
        if (normCandTitle == normTargetTitle) {
            score += 55
        } else if (normCandTitle.contains(normTargetTitle) || normTargetTitle.contains(normCandTitle)) {
            score += 40
        } else if (targetTitleTokens.isNotEmpty()) {
            val overlap = targetTitleTokens.count { candTitleTokens.contains(it) }
            val ratio = overlap.toFloat() / targetTitleTokens.size.toFloat()
            if (ratio >= 0.6f) {
                score += (ratio * 35).toInt()
            } else {
                score -= 35
            }
        }

        val primaryArtistTokens = normTargetArtist.split(" ").filter { it.length > 1 }.toSet()
        val combinedCand = "$normCandArtist $normCandTitle"
        if (normTargetArtist.isNotBlank() &&
            (normCandArtist.contains(normTargetArtist) || normTargetArtist.contains(normCandArtist))
        ) {
            score += 40
        } else if (primaryArtistTokens.isNotEmpty()) {
            val artistHits = primaryArtistTokens.count { combinedCand.contains(it) }
            val ratio = artistHits.toFloat() / primaryArtistTokens.size.toFloat()
            if (ratio >= 0.5f) {
                score += (ratio * 32).toInt()
            } else {
                score -= 30
            }
        }

        if (targetDurationSec > 20 && candDurationSec > 20) {
            val diff = abs(targetDurationSec - candDurationSec)
            score += when {
                diff <= 4 -> 22
                diff <= 12 -> 12
                diff <= 25 -> 0
                diff <= 60 -> -18
                else -> -40
            }
        }

        for (kw in remixKeywords) {
            if (rawCandLower.contains(kw) && !rawTargetLower.contains(kw)) {
                score -= 28
            }
        }

        return score
    }
}

object StreamProber {
    const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    fun verifyPlayableUrl(client: OkHttpClient, url: String): String? {
        if (!url.startsWith("http")) return null
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-1")
                .header("User-Agent", MOBILE_UA)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val codeOk = resp.code in 200..299
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val isWebPage = contentType.contains("text/html") ||
                    contentType.contains("application/json") ||
                    contentType.contains("text/plain")
                if (codeOk && !isWebPage) {
                    resp.request.url.toString()
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
