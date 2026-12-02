package com.example.data.repository

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Decodes AAC/M4A/Opus/FLAC streams via Android MediaCodec and encodes genuine
 * CBR MP3 (up to 320 kbps) with ID3v2.3 metadata using pure-Java LAME (jump3r).
 */
object Mp3Transcoder {

    internal class PureLameSession(
        sampleRate: Int,
        channels: Int,
        bitrateKbps: Int
    ) {
        private val lame = Lame()
        private val ga = GainAnalysis()
        private val bs = BitStream()
        private val p = Presets()
        private val qupvt = QuantizePVT()
        private val qu = Quantize()
        private val vbr = VBRTag()
        private val ver = Version()
        private val id3 = ID3Tag()
        private val rv = Reservoir()
        private val tak = Takehiro()
        private val mpg = MPGLib()
        private val intf = Interface()
        private val common = Common()
        private val gfp: LameGlobalFlags

        val channelsCount: Int = channels.coerceIn(1, 2)

        init {
            lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
            bs.setModules(ga, mpg, ver, vbr)
            id3.setModules(bs, ver)
            p.setModules(lame)
            qu.setModules(bs, rv, qupvt, tak)
            qupvt.setModules(tak, rv, lame.enc.psy)
            rv.setModules(bs)
            tak.setModules(qupvt)
            vbr.setModules(lame, bs, ver)
            mpg.setModules(intf, common)
            intf.setModules(vbr, common)

            gfp = lame.lame_init()
            gfp.num_channels = channelsCount
            gfp.in_samplerate = sampleRate
            gfp.out_samplerate = sampleRate
            gfp.mode = if (channelsCount == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
            gfp.VBR = VbrMode.vbr_off
            gfp.brate = bitrateKbps
            gfp.quality = 2
            gfp.write_id3tag_automatic = false
            val rc = lame.lame_init_params(gfp)
            if (rc < 0) {
                error("LAME init failed with code $rc")
            }
        }

        fun encodePcm16(
            pcmBytes: ByteArray,
            lengthBytes: Int,
            outStream: OutputStream
        ) {
            val totalShorts = lengthBytes / 2
            val samplesPerChannel = totalShorts / channelsCount
            if (samplesPerChannel <= 0) return

            val left = IntArray(samplesPerChannel)
            val right = IntArray(samplesPerChannel)

            var idx = 0
            if (channelsCount == 1) {
                for (i in 0 until samplesPerChannel) {
                    val lo = pcmBytes[idx].toInt() and 0xFF
                    val hi = pcmBytes[idx + 1].toInt()
                    val sample = (hi shl 8) or lo
                    val scaled = sample shl 16
                    left[i] = scaled
                    right[i] = scaled
                    idx += 2
                }
            } else {
                for (i in 0 until samplesPerChannel) {
                    val lLo = pcmBytes[idx].toInt() and 0xFF
                    val lHi = pcmBytes[idx + 1].toInt()
                    val rLo = pcmBytes[idx + 2].toInt() and 0xFF
                    val rHi = pcmBytes[idx + 3].toInt()
                    left[i] = ((lHi shl 8) or lLo) shl 16
                    right[i] = ((rHi shl 8) or rLo) shl 16
                    idx += 4
                }
            }

            val mp3BufSize = max(7200, (samplesPerChannel * 5) / 4 + 7200)
            val mp3Buf = ByteArray(mp3BufSize)
            val encoded = lame.lame_encode_buffer_int(
                gfp,
                left,
                right,
                samplesPerChannel,
                mp3Buf,
                0,
                mp3Buf.size
            )
            if (encoded > 0) {
                outStream.write(mp3Buf, 0, encoded)
            }
        }

        fun flushAndClose(outStream: OutputStream) {
            val mp3Buf = ByteArray(16384)
            val flushed = lame.lame_encode_flush(gfp, mp3Buf, 0, mp3Buf.size)
            if (flushed > 0) {
                outStream.write(mp3Buf, 0, flushed)
            }
            lame.lame_close(gfp)
        }
    }

    fun transcodeToMp3(
        inputFile: File,
        outputMp3File: File,
        bitrateKbps: Int = 320,
        title: String,
        artist: String,
        album: String,
        onProgress: (Int) -> Unit = {}
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var session: PureLameSession? = null

        BufferedOutputStream(FileOutputStream(outputMp3File), 32 * 1024).use { rawOut ->
            writeId3v23Header(rawOut, title = title, artist = artist, album = album)

            try {
                extractor.setDataSource(inputFile.absolutePath)
                var audioTrackIndex = -1
                var inputFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        inputFormat = fmt
                        break
                    }
                }
                if (audioTrackIndex < 0 || inputFormat == null) {
                    error("No audio track found in source media")
                }

                extractor.selectTrack(audioTrackIndex)
                val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
                val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    inputFormat.getLong(MediaFormat.KEY_DURATION)
                } else 0L

                var sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else 44100
                var channels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else 2

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(inputFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var lastPct = 0

                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            if (session == null) {
                                session = PureLameSession(sampleRate, channels, bitrateKbps)
                            }
                        }

                        outIdx >= 0 -> {
                            if (session == null) {
                                session = PureLameSession(sampleRate, channels, bitrateKbps)
                            }
                            if (bufferInfo.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIdx)!!
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)
                                val pcm = ByteArray(bufferInfo.size)
                                outBuf.get(pcm)
                                session.encodePcm16(pcm, pcm.size, rawOut)
                            }
                            codec.releaseOutputBuffer(outIdx, false)

                            if (durationUs > 0L && bufferInfo.presentationTimeUs > 0L) {
                                val pct = ((bufferInfo.presentationTimeUs * 100L) / durationUs)
                                    .toInt()
                                    .coerceIn(0, 99)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }

                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }

                session?.flushAndClose(rawOut)
                rawOut.flush()
                onProgress(100)
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }
    }

    private fun writeId3v23Header(
        out: OutputStream,
        title: String,
        artist: String,
        album: String
    ) {
        val frames = ByteArrayOutputStream()
        writeTextFrame(frames, "TIT2", title)
        writeTextFrame(frames, "TPE1", artist)
        if (album.isNotBlank()) {
            writeTextFrame(frames, "TALB", album)
        }
        writeTextFrame(frames, "TCON", "Music")

        val frameBytes = frames.toByteArray()
        val tagSize = frameBytes.size
        // ID3v2.3 header (10 bytes) with synchsafe size
        val header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            3, 0, // v2.3.0
            0,    // flags
            ((tagSize shr 21) and 0x7F).toByte(),
            ((tagSize shr 14) and 0x7F).toByte(),
            ((tagSize shr 7) and 0x7F).toByte(),
            (tagSize and 0x7F).toByte()
        )
        out.write(header)
        out.write(frameBytes)
    }

    private fun writeTextFrame(out: ByteArrayOutputStream, frameId: String, value: String) {
        if (value.isBlank()) return
        // Encoding 0x01 = UTF-16 with BOM (universally supported by ID3v2.3 readers)
        val utf16 = value.toByteArray(Charsets.UTF_16)
        val payloadSize = 1 + utf16.size
        out.write(frameId.toByteArray(Charsets.US_ASCII))
        out.write((payloadSize shr 24) and 0xFF)
        out.write((payloadSize shr 16) and 0xFF)
        out.write((payloadSize shr 8) and 0xFF)
        out.write(payloadSize and 0xFF)
        out.write(0)
        out.write(0)
        out.write(0x01)
        out.write(utf16)
    }
}
