package com.example.util

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class AudioCutPreset(
    val bengaliName: String,
    val englishName: String,
    val thresholdDb: Float,
    val minGapMs: Int,
    val paddingMs: Int
) {
    YOUTUBE_BALANCED("ইউটিউব ব্যালান্সড", "Balanced", -34f, 350, 65),
    TIGHT_NARRATION("ফাস্ট ও টাইট", "Tight Breath Cut", -29f, 240, 45),
    GENTLE_STORY("ন্যাচারাল স্টোরি", "Gentle Pauses", -39f, 520, 90)
}

enum class AudioExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val subtitle: String
) {
    M4A_AAC("M4A (HQ)", "m4a", "audio/mp4", "ছোট সাইজ • সব ভিডিও এডিটরে চলে"),
    WAV_LOSSLESS("WAV (HD)", "wav", "audio/wav", "লসলেস কোয়ালিটি • মার্জ করার জন্য সেরা")
}

data class DecodedPcmAudio(
    val samples: ShortArray,
    val sampleRate: Int,
    val channelCount: Int,
    val durationMs: Long
)

data class SpeechSegment(
    val startSample: Int,
    val endSample: Int
)

data class WaveformBar(
    val amplitude: Float,
    val isKept: Boolean
)

data class GapAnalysisResult(
    val keptSegments: List<SpeechSegment>,
    val removedGapCount: Int,
    val originalDurationMs: Long,
    val cleanedDurationMs: Long,
    val savedDurationMs: Long,
    val waveformBars: List<WaveformBar>
)

/**
 * Offline studio-grade Audio Silence & Breath Gap Remover for YouTube narrations.
 * Supports fast native WAV decoding + universal MediaCodec decoding (MP3/M4A/AAC/OGG),
 * RMS dB envelope analysis with safety padding, click-free cosine crossfading,
 * and native hardware M4A (AAC 192kbps) + lossless WAV export.
 */
object AudioGapCutterEngine {

    private const val FRAME_MS = 10
    private const val CROSSFADE_MS = 14
    private const val WAVEFORM_BAR_COUNT = 96

    /**
     * Decodes a user-selected audio Uri into interleaved 16-bit PCM samples.
     * Uses direct lossless WAV parsing first (super fast for Google AI Studio .wav files),
     * falling back to Android MediaExtractor + MediaCodec for MP3/M4A/AAC/OGG/compressed WAV.
     */
    suspend fun decodeAudioUri(context: Context, uri: Uri): DecodedPcmAudio = withContext(Dispatchers.IO) {
        val wavResult = runCatching { tryDecodeUncompressedWav(context, uri) }.getOrNull()
        if (wavResult != null) return@withContext wavResult
        decodeViaMediaCodec(context, uri)
    }

    /**
     * Analyzes decoded PCM audio in 10ms RMS windows, preserves short natural pauses,
     * removes long silences & quiet breath gaps, and builds a live waveform preview map.
     */
    fun analyzeGaps(
        audio: DecodedPcmAudio,
        thresholdDb: Float,
        minGapMs: Int,
        paddingMs: Int
    ): GapAnalysisResult {
        val totalFrames = audio.samples.size / audio.channelCount
        if (totalFrames <= 0 || audio.sampleRate <= 0) {
            return GapAnalysisResult(emptyList(), 0, 0L, 0L, 0L, emptyList())
        }

        val framesPerWindow = max(1, (audio.sampleRate * FRAME_MS) / 1000)
        val windowCount = (totalFrames + framesPerWindow - 1) / framesPerWindow
        val windowRmsDb = FloatArray(windowCount)
        val windowPeak = FloatArray(windowCount)

        for (w in 0 until windowCount) {
            val startFrame = w * framesPerWindow
            val endFrame = min(totalFrames, startFrame + framesPerWindow)
            var sumSq = 0.0
            var peak = 0
            var sampleCount = 0
            for (f in startFrame until endFrame) {
                val baseIdx = f * audio.channelCount
                for (c in 0 until audio.channelCount) {
                    val s = audio.samples[baseIdx + c].toInt()
                    val absS = abs(s)
                    if (absS > peak) peak = absS
                    sumSq += s.toDouble() * s.toDouble()
                    sampleCount++
                }
            }
            val rms = if (sampleCount > 0) sqrt(sumSq / sampleCount) / 32768.0 else 0.0
            windowRmsDb[w] = if (rms > 1e-6) (20.0 * log10(rms)).toFloat() else -96f
            windowPeak[w] = (peak / 32768f).coerceIn(0f, 1f)
        }

        // Hysteresis speech detection: slightly easier to stay in speech than to trigger new speech,
        // preventing soft word endings from being clipped.
        val openThreshold = thresholdDb
        val holdThreshold = thresholdDb - 3.5f
        val isSpeechWindow = BooleanArray(windowCount)
        var inSpeech = false
        for (w in 0 until windowCount) {
            val db = windowRmsDb[w]
            inSpeech = if (inSpeech) db >= holdThreshold else db >= openThreshold
            isSpeechWindow[w] = inSpeech
        }

        // Ignore ultra-brief 1-2 window micro-clicks (<30ms) isolated inside silence (clicks/mouth pops)
        val minSpeechWindows = 3
        var idx = 0
        while (idx < windowCount) {
            if (isSpeechWindow[idx]) {
                val start = idx
                while (idx < windowCount && isSpeechWindow[idx]) idx++
                val len = idx - start
                if (len < minSpeechWindows) {
                    for (k in start until idx) isSpeechWindow[k] = false
                }
            } else {
                idx++
            }
        }

        // Keep natural short pauses (< minGapMs) intact so speech flow stays human & engaging
        val minGapWindows = max(1, minGapMs / FRAME_MS)
        idx = 0
        while (idx < windowCount) {
            if (!isSpeechWindow[idx]) {
                val start = idx
                while (idx < windowCount && !isSpeechWindow[idx]) idx++
                val len = idx - start
                val isEdgeSilence = (start == 0 || idx == windowCount)
                if (!isEdgeSilence && len < minGapWindows) {
                    for (k in start until idx) isSpeechWindow[k] = true
                }
            } else {
                idx++
            }
        }

        // Collect speech segments and apply smooth safety cushion padding before & after each segment
        val padWindows = max(1, paddingMs / FRAME_MS)
        val rawWindowSegments = mutableListOf<Pair<Int, Int>>()
        idx = 0
        while (idx < windowCount) {
            if (isSpeechWindow[idx]) {
                val start = max(0, idx - padWindows)
                while (idx < windowCount && isSpeechWindow[idx]) idx++
                val end = min(windowCount, idx + padWindows)
                if (rawWindowSegments.isNotEmpty() && start <= rawWindowSegments.last().second) {
                    val prev = rawWindowSegments.removeAt(rawWindowSegments.lastIndex)
                    rawWindowSegments.add(prev.first to max(prev.second, end))
                } else {
                    rawWindowSegments.add(start to end)
                }
            } else {
                idx++
            }
        }

        // Fallback if entire file was quieter than threshold: keep full audio rather than exporting 0s
        val finalWindowSegments = if (rawWindowSegments.isEmpty()) {
            listOf(0 to windowCount)
        } else {
            rawWindowSegments
        }

        val keptMask = BooleanArray(windowCount)
        val sampleSegments = finalWindowSegments.map { (ws, we) ->
            for (k in ws until we) keptMask[k] = true
            val startFrame = min(totalFrames, ws * framesPerWindow)
            val endFrame = min(totalFrames, we * framesPerWindow)
            SpeechSegment(
                startSample = startFrame * audio.channelCount,
                endSample = endFrame * audio.channelCount
            )
        }.filter { it.endSample > it.startSample }

        // Count removed gaps (including trimmed leading/trailing dead air + interior gaps)
        var removedGaps = 0
        var wIdx = 0
        while (wIdx < windowCount) {
            if (!keptMask[wIdx]) {
                removedGaps++
                while (wIdx < windowCount && !keptMask[wIdx]) wIdx++
            } else {
                wIdx++
            }
        }

        val crossfadeFrames = (audio.sampleRate * CROSSFADE_MS) / 1000
        var totalKeptFrames = 0L
        sampleSegments.forEachIndexed { i, seg ->
            val segFrames = (seg.endSample - seg.startSample) / audio.channelCount
            totalKeptFrames += segFrames
            if (i > 0) {
                totalKeptFrames -= min(crossfadeFrames, segFrames / 3)
            }
        }
        val cleanedDurationMs = max(0L, (totalKeptFrames * 1000L) / audio.sampleRate)
        val savedDurationMs = max(0L, audio.durationMs - cleanedDurationMs)

        // Downsample window peaks + kept flags into 96 visual waveform bars for Compose Canvas
        val bars = List(WAVEFORM_BAR_COUNT) { barIdx ->
            val wStart = (barIdx * windowCount) / WAVEFORM_BAR_COUNT
            val wEnd = max(wStart + 1, ((barIdx + 1) * windowCount) / WAVEFORM_BAR_COUNT)
            var maxAmp = 0f
            var keptCount = 0
            for (k in wStart until min(windowCount, wEnd)) {
                if (windowPeak[k] > maxAmp) maxAmp = windowPeak[k]
                if (keptMask[k]) keptCount++
            }
            val totalInBar = max(1, min(windowCount, wEnd) - wStart)
            WaveformBar(
                amplitude = maxAmp.coerceIn(0.06f, 1f),
                isKept = keptCount * 2 >= totalInBar
            )
        }

        return GapAnalysisResult(
            keptSegments = sampleSegments,
            removedGapCount = removedGaps,
            originalDurationMs = audio.durationMs,
            cleanedDurationMs = cleanedDurationMs,
            savedDurationMs = savedDurationMs,
            waveformBars = bars
        )
    }

    /**
     * Stitches kept speech segments into a single click-free 16-bit PCM array using smooth
     * raised-cosine crossfading at every splice boundary and gentle 8ms fade-in/out on ends.
     */
    fun stitchKeptSegments(
        audio: DecodedPcmAudio,
        segments: List<SpeechSegment>
    ): ShortArray {
        if (segments.isEmpty()) return ShortArray(0)
        val channels = audio.channelCount
        val crossfadeFrames = max(1, (audio.sampleRate * CROSSFADE_MS) / 1000)

        var totalSamples = 0
        val effectiveOverlaps = IntArray(segments.size)
        segments.forEachIndexed { idx, seg ->
            val segSamples = seg.endSample - seg.startSample
            if (idx == 0) {
                totalSamples += segSamples
            } else {
                val prevFrames = (segments[idx - 1].endSample - segments[idx - 1].startSample) / channels
                val currFrames = segSamples / channels
                val overlapFrames = min(crossfadeFrames, min(prevFrames / 3, currFrames / 3))
                effectiveOverlaps[idx] = overlapFrames
                totalSamples += segSamples - (overlapFrames * channels)
            }
        }

        val out = ShortArray(max(0, totalSamples))
        var writePos = 0

        segments.forEachIndexed { idx, seg ->
            val segLen = seg.endSample - seg.startSample
            if (idx == 0) {
                System.arraycopy(audio.samples, seg.startSample, out, 0, segLen)
                writePos = segLen
            } else {
                val overlapFrames = effectiveOverlaps[idx]
                val overlapSamples = overlapFrames * channels
                val overlapStartOut = writePos - overlapSamples

                // Smooth raised-cosine crossfade across overlap boundary
                for (f in 0 until overlapFrames) {
                    val t = (f + 0.5) / overlapFrames.toDouble()
                    val fadeIn = (0.5 - 0.5 * cos(PI * t)).toFloat()
                    val fadeOut = 1f - fadeIn
                    for (c in 0 until channels) {
                        val outIdx = overlapStartOut + f * channels + c
                        val inIdx = seg.startSample + f * channels + c
                        val mixed = (out[outIdx] * fadeOut + audio.samples[inIdx] * fadeIn)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        out[outIdx] = mixed.toShort()
                    }
                }

                val remaining = segLen - overlapSamples
                if (remaining > 0) {
                    System.arraycopy(
                        audio.samples,
                        seg.startSample + overlapSamples,
                        out,
                        writePos,
                        remaining
                    )
                    writePos += remaining
                }
            }
        }

        // Subtle 8ms edge fade-in / fade-out so file start & finish never pop
        val edgeFrames = min((audio.sampleRate * 8) / 1000, (out.size / channels) / 4)
        for (f in 0 until edgeFrames) {
            val gain = f.toFloat() / max(1, edgeFrames).toFloat()
            val endFrame = (out.size / channels) - 1 - f
            for (c in 0 until channels) {
                val iStart = f * channels + c
                out[iStart] = (out[iStart] * gain).toInt().toShort()
                val iEnd = endFrame * channels + c
                out[iEnd] = (out[iEnd] * gain).toInt().toShort()
            }
        }

        return out
    }

    /**
     * Writes 16-bit PCM ShortArray to a standard RIFF WAV file (lossless, instant).
     */
    suspend fun writeWavFile(
        samples: ShortArray,
        sampleRate: Int,
        channelCount: Int,
        outputFile: File
    ): File = withContext(Dispatchers.IO) {
        val dataBytes = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(channelCount.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channelCount * 2) // ByteRate
            putShort((channelCount * 2).toShort()) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }

        FileOutputStream(outputFile).use { fos ->
            fos.write(header.array())
            val chunkSamples = 8192
            val byteBuf = ByteArray(chunkSamples * 2)
            var offset = 0
            while (offset < samples.size) {
                val count = min(chunkSamples, samples.size - offset)
                var bi = 0
                for (i in 0 until count) {
                    val v = samples[offset + i].toInt()
                    byteBuf[bi++] = (v and 0xFF).toByte()
                    byteBuf[bi++] = ((v ushr 8) and 0xFF).toByte()
                }
                fos.write(byteBuf, 0, count * 2)
                offset += count
            }
            fos.flush()
        }
        outputFile
    }

    /**
     * Encodes 16-bit PCM ShortArray into studio-quality 192kbps AAC inside an M4A container
     * using Android's native hardware MediaCodec + MediaMuxer (fast, compact, zero native bloat).
     */
    suspend fun writeM4aAacFile(
        samples: ShortArray,
        sampleRate: Int,
        channelCount: Int,
        outputFile: File
    ): File = withContext(Dispatchers.IO) {
        if (outputFile.exists()) outputFile.delete()

        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate,
            channelCount
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32 * 1024)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var trackIndex = -1

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var sampleOffset = 0
            var totalFramesFed = 0L
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        if (sampleOffset >= samples.size) {
                            encoder.queueInputBuffer(
                                inIdx, 0, 0,
                                (totalFramesFed * 1_000_000L) / sampleRate,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val maxShorts = min(inBuf.remaining() / 2, samples.size - sampleOffset)
                            val alignedShorts = (maxShorts / channelCount) * channelCount
                            val ptsUs = (totalFramesFed * 1_000_000L) / sampleRate
                            inBuf.order(ByteOrder.LITTLE_ENDIAN)
                            for (i in 0 until alignedShorts) {
                                inBuf.putShort(samples[sampleOffset + i])
                            }
                            encoder.queueInputBuffer(inIdx, 0, alignedShorts * 2, ptsUs, 0)
                            sampleOffset += alignedShorts
                            totalFramesFed += (alignedShorts / channelCount)
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }

                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            muxerStarted
                        ) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
        outputFile
    }

    // -----------------------------------------------------------------------------------------
    // DIRECT FAST WAV DECODER (16-bit / 24-bit / 32-bit PCM & Float WAV from Google AI Studio)
    // -----------------------------------------------------------------------------------------
    private fun tryDecodeUncompressedWav(context: Context, uri: Uri): DecodedPcmAudio? {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedInputStream(input).readBytes()
        } ?: return null

        if (raw.size < 44) return null
        val riff = String(raw, 0, 4, Charsets.US_ASCII)
        val wave = String(raw, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") return null

        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var audioFormat = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= raw.size) {
            val chunkId = String(raw, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4)
            val chunkDataStart = pos + 8
            if (chunkSize < 0 || chunkDataStart + chunkSize > raw.size) {
                // Handle streaming/truncated WAV where header data size is oversized
                if (chunkId == "data" && chunkDataStart < raw.size) {
                    dataOffset = chunkDataStart
                    dataSize = raw.size - chunkDataStart
                }
                break
            }
            when (chunkId) {
                "fmt " -> if (chunkSize >= 16) {
                    audioFormat = buf.getShort(chunkDataStart).toInt() and 0xFFFF
                    channels = buf.getShort(chunkDataStart + 2).toInt() and 0xFFFF
                    sampleRate = buf.getInt(chunkDataStart + 4)
                    bitsPerSample = buf.getShort(chunkDataStart + 14).toInt() and 0xFFFF
                }

                "data" -> {
                    dataOffset = chunkDataStart
                    dataSize = chunkSize
                    break
                }
            }
            pos = chunkDataStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || channels !in 1..2 || sampleRate <= 0) return null
        if (audioFormat != 1 && audioFormat != 3) return null // PCM or IEEE float only

        val samples: ShortArray = when {
            audioFormat == 1 && bitsPerSample == 16 -> {
                val count = dataSize / 2
                val arr = ShortArray(count)
                var p = dataOffset
                for (i in 0 until count) {
                    val lo = raw[p].toInt() and 0xFF
                    val hi = raw[p + 1].toInt()
                    arr[i] = ((hi shl 8) or lo).toShort()
                    p += 2
                }
                arr
            }

            audioFormat == 1 && bitsPerSample == 24 -> {
                val count = dataSize / 3
                val arr = ShortArray(count)
                var p = dataOffset
                for (i in 0 until count) {
                    val b1 = raw[p + 1].toInt() and 0xFF
                    val b2 = raw[p + 2].toInt()
                    arr[i] = ((b2 shl 8) or b1).toShort()
                    p += 3
                }
                arr
            }

            audioFormat == 3 && bitsPerSample == 32 -> {
                val count = dataSize / 4
                val arr = ShortArray(count)
                for (i in 0 until count) {
                    val f = buf.getFloat(dataOffset + i * 4).coerceIn(-1f, 1f)
                    arr[i] = (f * 32767f).toInt().toShort()
                }
                arr
            }

            else -> return null
        }

        val frameCount = samples.size / channels
        val durationMs = (frameCount * 1000L) / sampleRate
        return DecodedPcmAudio(samples, sampleRate, channels, durationMs)
    }

    // -----------------------------------------------------------------------------------------
    // UNIVERSAL MEDIACODEC DECODER (MP3 / M4A / AAC / OGG / OPUS)
    // -----------------------------------------------------------------------------------------
    private fun decodeViaMediaCodec(context: Context, uri: Uri): DecodedPcmAudio {
        val extractor = MediaExtractor()
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("অডিও ফাইলটি পড়া যায়নি।")

        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(pfd.fileDescriptor)
            var audioTrack = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || trackFormat == null) {
                throw IllegalStateException("ফাইলে কোনো অডিও ট্র্যাক পাওয়া যায়নি।")
            }

            extractor.selectTrack(audioTrack)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            val pcmOut = ByteArrayOutputStream(256 * 1024)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }

                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(chunk)
                            pcmOut.write(chunk)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val rawBytes = pcmOut.toByteArray()
            val sampleCount = rawBytes.size / 2
            val shorts = ShortArray(sampleCount)
            var p = 0
            for (i in 0 until sampleCount) {
                val lo = rawBytes[p].toInt() and 0xFF
                val hi = rawBytes[p + 1].toInt()
                shorts[i] = ((hi shl 8) or lo).toShort()
                p += 2
            }

            val totalFrames = shorts.size / max(1, channelCount)
            val durationMs = (totalFrames * 1000L) / max(1, sampleRate)
            return DecodedPcmAudio(shorts, sampleRate, max(1, channelCount), durationMs)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
            runCatching { pfd.close() }
        }
    }
}
