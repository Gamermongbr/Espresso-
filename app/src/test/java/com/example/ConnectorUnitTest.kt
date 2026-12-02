package com.example

import com.example.data.connectors.JioSaavnCipher
import com.example.data.connectors.SpotifyLinkParser
import com.example.data.connectors.TrackMatcher
import com.example.data.repository.Mp3Transcoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.math.sin

class ConnectorUnitTest {

    @Test
    fun `track matcher prefers official studio track over remix`() {
        val studioScore = TrackMatcher.scoreCandidate(
            targetTitle = "Sailor Song",
            targetArtist = "Gigi Perez",
            targetDurationSec = 211,
            candTitle = "Gigi Perez - Sailor Song (Official Audio)",
            candArtist = "Gigi Perez",
            candDurationSec = 212
        )
        val remixScore = TrackMatcher.scoreCandidate(
            targetTitle = "Sailor Song",
            targetArtist = "Gigi Perez",
            targetDurationSec = 211,
            candTitle = "Gigi Perez - Sailor Song (Jyye Remix)",
            candArtist = "Jyye",
            candDurationSec = 153
        )
        assertTrue(
            "Studio score ($studioScore) should exceed remix score ($remixScore)",
            studioScore > remixScore + 30
        )
    }

    @Test
    fun `track matcher handles featured artists and punctuation`() {
        val score = TrackMatcher.scoreCandidate(
            targetTitle = "Blinding Lights",
            targetArtist = "The Weeknd",
            targetDurationSec = 200,
            candTitle = "The Weeknd - Blinding Lights (Official Music Video)",
            candArtist = "TheWeekndVEVO",
            candDurationSec = 203
        )
        assertTrue("Expected strong match score, got $score", score >= 70)
    }

    @Test
    fun `jiosaavn cipher decrypts DES URL and upgrades to 320 kbps HTTPS`() {
        val plainUrl = "http://aac.saavncdn.com/123/abcd1234_96.mp4"
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec("38346591".toByteArray(Charsets.US_ASCII), "DES"))
        val encryptedB64 = Base64.getEncoder().encodeToString(cipher.doFinal(plainUrl.toByteArray(Charsets.UTF_8)))

        val decrypted320 = JioSaavnCipher.decryptMediaUrl(encryptedB64, prefer320 = true)
        assertEquals("https://aac.saavncdn.com/123/abcd1234_320.mp4", decrypted320)

        val decrypted160 = JioSaavnCipher.decryptMediaUrl(encryptedB64, prefer320 = false)
        assertEquals("https://aac.saavncdn.com/123/abcd1234_160.mp4", decrypted160)
    }

    @Test
    fun `spotify link parser extracts playlist album and track IDs`() {
        assertEquals(
            "playlist" to "37i9dQZF1DXcBWIGoYBM5M",
            SpotifyLinkParser.extractEntity("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc")
        )
        assertEquals(
            "album" to "4yP0hdKOZPNshxUOjY0cZj",
            SpotifyLinkParser.extractEntity("https://open.spotify.com/intl-en/album/4yP0hdKOZPNshxUOjY0cZj")
        )
        assertEquals(
            "track" to "0VjIjW4GlUZAMYd2vXMi3b",
            SpotifyLinkParser.extractEntity("spotify:track:0VjIjW4GlUZAMYd2vXMi3b")
        )
    }

    @Test
    fun `pure lame session encodes 44_1kHz stereo PCM into valid 320 kbps MP3 frames`() {
        val sampleRate = 44100
        val channels = 2
        val totalSamples = sampleRate / 2 // 0.5 seconds
        val pcmBytes = ByteArray(totalSamples * channels * 2)
        for (i in 0 until totalSamples) {
            val sample = (sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
            val lo = (sample.toInt() and 0xFF).toByte()
            val hi = ((sample.toInt() shr 8) and 0xFF).toByte()
            val base = i * 4
            pcmBytes[base] = lo
            pcmBytes[base + 1] = hi
            pcmBytes[base + 2] = lo
            pcmBytes[base + 3] = hi
        }

        val out = ByteArrayOutputStream()
        val session = Mp3Transcoder.PureLameSession(sampleRate, channels, 320)
        session.encodePcm16(pcmBytes, pcmBytes.size, out)
        session.flushAndClose(out)

        val mp3 = out.toByteArray()
        assertTrue("Expected > 10KB MP3 output for 0.5s 320kbps, got ${mp3.size}", mp3.size > 10_000)

        // Locate MPEG1 Layer III frame sync header (0xFF 0xFB) and verify 320 kbps bitrate index (0xE)
        var found320kFrame = false
        for (i in 0 until mp3.size - 3) {
            val b0 = mp3[i].toInt() and 0xFF
            val b1 = mp3[i + 1].toInt() and 0xFF
            val b2 = mp3[i + 2].toInt() and 0xFF
            if (b0 == 0xFF && (b1 and 0xFA) == 0xFA && ((b2 ushr 4) and 0x0F) == 0x0E) {
                found320kFrame = true
                break
            }
        }
        assertNotNull(mp3)
        assertTrue("Expected valid MPEG-1 Layer III 320 kbps frame header", found320kFrame)
    }
}
