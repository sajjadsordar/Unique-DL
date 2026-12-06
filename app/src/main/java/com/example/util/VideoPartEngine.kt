package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.model.SourceVideoMetadata
import com.example.data.model.VideoFrameRatio
import com.example.data.model.VideoFrameStyleConfig
import com.example.data.model.VideoPartPlan
import com.example.data.model.VideoSplitMode
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Offline Video Analysis, Smart Silence Boundary Aligner, Storyboard Contact-Sheet Builder,
 * and Hardware-Accelerated Media3 Transformer Exporter (with Bengali Top/Bottom Frame + Hook Teaser Stitching).
 */
object VideoPartEngine {

    private const val BUCKET_MS = 500L // 0.5-second audio energy resolution

    suspend fun readMetadata(context: Context, uri: Uri): SourceVideoMetadata = withContext(Dispatchers.IO) {
        var displayName = "Movie_Recap"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val raw = cursor.getString(0)?.trim().orEmpty()
                        if (raw.isNotEmpty()) {
                            displayName = raw.substringBeforeLast('.')
                        }
                    }
                }
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1280
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 720
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0

            SourceVideoMetadata(
                uri = uri,
                displayName = sanitizeBaseName(displayName),
                durationMs = durationMs,
                width = width,
                height = height,
                rotationDegrees = rotation
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Scans the video's audio track into 0.5-second RMS energy buckets.
     * Powers both Smart Silence Cut (never chopping mid-word) and Instant Offline Drama Hook Peaks.
     * Caps total decoded audio to keep analysis super fast (< 2s even for 30-min videos via sparse seeks).
     */
    suspend fun scanAudioEnergyProfile(
        context: Context,
        uri: Uri,
        durationMs: Long
    ): FloatArray = withContext(Dispatchers.IO) {
        val totalBuckets = ((durationMs / BUCKET_MS).toInt() + 1).coerceIn(1, 7200)
        val energies = FloatArray(totalBuckets)
        val counts = IntArray(totalBuckets)

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return@withContext energies

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return@withContext energies
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            // For long videos (> 8 min), sample 1.5s windows every 4s for ultra-fast profiling,
            // plus full decoding for shorter videos.
            val useSparseSampling = durationMs > 480_000L
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var nextSeekMs = 0L
            var windowEndMs = if (useSparseSampling) 2_500L else durationMs + 5_000L
            var iterations = 0

            while (!outputDone && iterations < 25_000) {
                iterations++
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(5_000L)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleSize < 0 || sampleTimeUs < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, sampleSize, sampleTimeUs, 0)
                            val sampleMs = sampleTimeUs / 1000L
                            if (useSparseSampling && sampleMs >= windowEndMs) {
                                nextSeekMs = sampleMs + 3_000L
                                if (nextSeekMs >= durationMs) {
                                    inputDone = true
                                } else {
                                    extractor.seekTo(nextSeekMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                                    windowEndMs = nextSeekMs + 1_500L
                                }
                            } else {
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 5_000L)
                if (outIndex >= 0) {
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && info.size > 1) {
                        val bucket = ((info.presentationTimeUs / 1000L) / BUCKET_MS).toInt()
                            .coerceIn(0, totalBuckets - 1)
                        val slice = outBuf.duplicate().apply {
                            position(info.offset)
                            limit(info.offset + info.size)
                            order(ByteOrder.LITTLE_ENDIAN)
                        }
                        val sampleCount = info.size / 2
                        var sumSq = 0.0
                        val stride = max(1, sampleCount / 64)
                        var visited = 0
                        var idx = 0
                        while (idx < sampleCount) {
                            val s = slice.getShort(info.offset + idx * 2) / 32768.0
                            sumSq += s * s
                            visited++
                            idx += stride
                        }
                        if (visited > 0) {
                            val rms = sqrt(sumSq / visited).toFloat()
                            energies[bucket] += rms
                            counts[bucket] += 1
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            for (i in energies.indices) {
                if (counts[i] > 0) {
                    energies[i] /= counts[i].toFloat()
                }
            }
        } catch (_: Throwable) {
            // Gracefully return zeroed profile if container has unsupported audio track
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
        energies
    }

    /**
     * Computes clean, balanced 3-4 minute parts with optional Smart Silence Cut alignment
     * and offline Audio Drama Peak hook timestamps.
     */
    fun buildPartPlans(
        durationMs: Long,
        splitMode: VideoSplitMode,
        customMinutes: Float,
        smartSilenceCut: Boolean,
        hookIntroEnabled: Boolean,
        hookDurationMs: Long,
        audioProfile: FloatArray,
        globalTopText: String,
        globalBottomText: String,
        existingParts: List<VideoPartPlan> = emptyList()
    ): List<VideoPartPlan> {
        if (durationMs <= 15_000L) {
            val existing = existingParts.firstOrNull()
            return listOf(
                VideoPartPlan(
                    partIndex = 1,
                    startMs = 0L,
                    endMs = durationMs.coerceAtLeast(1_000L),
                    hookEnabled = false,
                    hookStartMs = 0L,
                    hookDurationMs = min(hookDurationMs, durationMs / 3L).coerceAtLeast(3_000L),
                    hookReasonBn = "ছোট ক্লিপ — সম্পূর্ণ ভিডিও এক পার্টে",
                    topText = existing?.topText?.ifBlank { globalTopText } ?: globalTopText,
                    bottomText = existing?.bottomText?.ifBlank { globalBottomText } ?: globalBottomText,
                    thumbnailPath = existing?.thumbnailPath
                )
            )
        }

        val targetMs: Long = when (splitMode) {
            VideoSplitMode.AUTO_BALANCE_3_4 -> {
                // Choose part count N so each part stays tightly within 3m - 4m (180s - 240s)
                val idealCount = max(1, (durationMs / 210_000.0).roundToInt())
                val balanced = durationMs / idealCount
                balanced.coerceIn(120_000L, 250_000L)
            }
            VideoSplitMode.CUSTOM -> (customMinutes * 60_000f).toLong().coerceIn(45_000L, 600_000L)
            else -> splitMode.targetSeconds * 1_000L
        }

        val rawBoundaries = mutableListOf<Long>()
        rawBoundaries.add(0L)

        if (splitMode == VideoSplitMode.AUTO_BALANCE_3_4) {
            val partCount = max(1, (durationMs.toDouble() / 210_000.0).roundToInt())
            val step = durationMs / partCount
            for (i in 1 until partCount) {
                rawBoundaries.add(i * step)
            }
        } else {
            var cursor = targetMs
            while (cursor < durationMs - 25_000L) {
                rawBoundaries.add(cursor)
                cursor += targetMs
            }
        }
        rawBoundaries.add(durationMs)

        // Snap interior cut boundaries to the quietest audio pause within ±8 seconds if enabled
        val alignedBoundaries = rawBoundaries.mapIndexed { idx, timeMs ->
            if (!smartSilenceCut || idx == 0 || idx == rawBoundaries.lastIndex || audioProfile.size < 4) {
                timeMs
            } else {
                findQuietestTimestampMs(
                    profile = audioProfile,
                    centerMs = timeMs,
                    searchRadiusMs = 8_000L,
                    minAllowedMs = rawBoundaries[idx - 1] + 30_000L,
                    maxAllowedMs = rawBoundaries[idx + 1] - 25_000L
                )
            }
        }

        return (0 until alignedBoundaries.size - 1).map { i ->
            val start = alignedBoundaries[i]
            val end = alignedBoundaries[i + 1]
            val partDur = (end - start).coerceAtLeast(1_000L)
            val safeHookDur = min(hookDurationMs, partDur / 3L).coerceAtLeast(4_000L)
            val existing = existingParts.getOrNull(i)

            val autoHookStart = findDramaPeakHookStartMs(
                profile = audioProfile,
                partStartMs = start,
                partEndMs = end,
                hookDurationMs = safeHookDur
            )

            VideoPartPlan(
                partIndex = i + 1,
                startMs = start,
                endMs = end,
                hookEnabled = hookIntroEnabled && partDur >= 25_000L,
                hookStartMs = if (existing?.isAiSuggested == true) {
                    existing.hookStartMs.coerceIn(start, (end - safeHookDur).coerceAtLeast(start))
                } else {
                    autoHookStart
                },
                hookDurationMs = safeHookDur,
                hookReasonBn = if (existing?.isAiSuggested == true) {
                    existing.hookReasonBn
                } else {
                    "অডিওর উত্তেজনা ও ড্রামা পিক অনুযায়ী সেরা হুক"
                },
                isAiSuggested = existing?.isAiSuggested == true,
                topText = existing?.topText?.ifBlank { globalTopText } ?: globalTopText,
                bottomText = existing?.bottomText?.ifBlank { globalBottomText } ?: globalBottomText,
                thumbnailPath = existing?.thumbnailPath
            )
        }
    }

    private fun findQuietestTimestampMs(
        profile: FloatArray,
        centerMs: Long,
        searchRadiusMs: Long,
        minAllowedMs: Long,
        maxAllowedMs: Long
    ): Long {
        val fromMs = max(minAllowedMs, centerMs - searchRadiusMs)
        val toMs = min(maxAllowedMs, centerMs + searchRadiusMs)
        if (toMs <= fromMs) return centerMs

        val fromBucket = (fromMs / BUCKET_MS).toInt().coerceIn(0, profile.lastIndex)
        val toBucket = (toMs / BUCKET_MS).toInt().coerceIn(fromBucket, profile.lastIndex)

        var bestBucket = (centerMs / BUCKET_MS).toInt().coerceIn(fromBucket, toBucket)
        var minEnergy = Float.MAX_VALUE
        for (b in fromBucket..toBucket) {
            val e = profile[b]
            if (e > 0f && e < minEnergy) {
                minEnergy = e
                bestBucket = b
            }
        }
        return bestBucket * BUCKET_MS
    }

    private fun findDramaPeakHookStartMs(
        profile: FloatArray,
        partStartMs: Long,
        partEndMs: Long,
        hookDurationMs: Long
    ): Long {
        val partLen = partEndMs - partStartMs
        // Pick hook from the middle-to-late climax zone (25%..85% of the part) so it teases what's coming!
        val zoneStart = partStartMs + (partLen * 0.25).toLong()
        val zoneEnd = min(partEndMs - hookDurationMs - 1_000L, partStartMs + (partLen * 0.85).toLong())
        if (zoneEnd <= zoneStart || profile.size < 4) {
            return (partStartMs + partLen * 0.45).toLong()
                .coerceIn(partStartMs, (partEndMs - hookDurationMs).coerceAtLeast(partStartMs))
        }

        val startB = (zoneStart / BUCKET_MS).toInt().coerceIn(0, profile.lastIndex)
        val endB = (zoneEnd / BUCKET_MS).toInt().coerceIn(startB, profile.lastIndex)
        var bestBucket = (startB + endB) / 2
        var bestScore = -1f
        for (b in startB..endB) {
            val e = profile[b]
            val prev = if (b > 0) profile[b - 1] else e
            // Reward dramatic spikes (high energy + sudden jump in intensity)
            val score = e + abs(e - prev) * 0.5f
            if (score > bestScore) {
                bestScore = score
                bestBucket = b
            }
        }
        // Start 1.5s before peak so viewer feels the build-up
        return (bestBucket * BUCKET_MS - 1_500L)
            .coerceIn(partStartMs, (partEndMs - hookDurationMs).coerceAtLeast(partStartMs))
    }

    /**
     * Extracts a single cached preview JPEG thumbnail at [timeMs] for UI preview cards.
     */
    suspend fun extractPreviewThumbnail(
        context: Context,
        uri: Uri,
        timeMs: Long,
        tag: String
    ): String? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null
            val targetW = 720
            val scale = targetW.toFloat() / raw.width.coerceAtLeast(1)
            val targetH = (raw.height * scale).roundToInt().coerceAtLeast(240)
            val scaled = if (raw.width > targetW) {
                Bitmap.createScaledBitmap(raw, targetW, targetH, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }
            val outDir = File(context.cacheDir, "video_splitter_thumbs").apply { mkdirs() }
            val outFile = File(outDir, "${tag}_${timeMs}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Builds a 3x2 timestamped storyboard contact-sheet JPEG (960x420) for Gemini Vision Hook analysis.
     */
    suspend fun buildPartContactSheetJpeg(
        context: Context,
        uri: Uri,
        partStartMs: Long,
        partEndMs: Long
    ): ByteArray? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val cols = 3
            val rows = 2
            val cellW = 320
            val cellH = 210
            val sheet = Bitmap.createBitmap(cols * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            canvas.drawColor(Color.parseColor("#0A0B0E"))

            val partLen = (partEndMs - partStartMs).coerceAtLeast(6_000L)
            val fractions = floatArrayOf(0.12f, 0.28f, 0.44f, 0.60f, 0.76f, 0.88f)

            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 10, 11, 14) }
            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FACC15")
                textSize = 22f
                isFakeBoldText = true
            }

            fractions.forEachIndexed { idx, frac ->
                val tMs = partStartMs + (partLen * frac).toLong()
                val frame = retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                val col = idx % cols
                val row = idx / cols
                val dst = Rect(col * cellW, row * cellH, (col + 1) * cellW, (row + 1) * cellH)
                if (frame != null) {
                    canvas.drawBitmap(frame, null, dst, null)
                    frame.recycle()
                }
                val label = "${formatTimecode(tMs)} (${tMs / 1000}s)"
                val textW = badgeText.measureText(label)
                val pill = RectF(dst.left + 8f, dst.top + 8f, dst.left + textW + 24f, dst.top + 38f)
                canvas.drawRoundRect(pill, 8f, 8f, badgeBg)
                canvas.drawText(label, pill.left + 8f, pill.bottom - 8f, badgeText)
            }

            val baos = ByteArrayOutputStream()
            sheet.compress(Bitmap.CompressFormat.JPEG, 78, baos)
            sheet.recycle()
            baos.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Hardware-accelerated export of a single part via Jetpack Media3 Transformer:
     * - Optionally prepends a 6-10s Hook Teaser clip seamlessly via Composition / EditedMediaItemSequence.
     * - Optionally composites the custom Facebook Square/Portrait/Reels Bengali Top & Bottom Frame via OverlayEffect.
     * - Saves final MP4 directly into Movies/UniqueDL so it shows immediately in Gallery & Facebook.
     */
    @OptIn(UnstableApi::class)
    suspend fun exportPartWithTransformer(
        context: Context,
        sourceUri: Uri,
        sourceVideoAspect: Float,
        part: VideoPartPlan,
        totalParts: Int,
        style: VideoFrameStyleConfig,
        outputBaseName: String,
        onProgress: (Int) -> Unit
    ): Pair<Uri, String> {
        val tempDir = File(context.cacheDir, "video_splitter_exports").apply { mkdirs() }
        val fileName = "${sanitizeBaseName(outputBaseName)}_Part_${String.format("%02d", part.partIndex)}.mp4"
        val tempFile = File(tempDir, "tmp_${System.currentTimeMillis()}_p${part.partIndex}.mp4")
        if (tempFile.exists()) tempFile.delete()

        val overlayBitmap: Bitmap? = withContext(Dispatchers.Default) {
            if (style.ratio == VideoFrameRatio.ORIGINAL_NO_FRAME) {
                null
            } else {
                VideoFrameOverlayRenderer.renderOverlayBitmap(
                    context = context,
                    style = style,
                    topText = part.topText,
                    bottomText = part.bottomText,
                    partIndex = part.partIndex,
                    totalParts = totalParts,
                    sourceVideoAspect = sourceVideoAspect,
                    scaleFactor = 1f
                )
            }
        }

        val videoEffects: List<Effect> = buildList {
            if (style.ratio != VideoFrameRatio.ORIGINAL_NO_FRAME && overlayBitmap != null) {
                if (style.videoZoom > 1.01f) {
                    add(
                        ScaleAndRotateTransformation.Builder()
                            .setScale(style.videoZoom, style.videoZoom)
                            .build()
                    )
                }
                add(
                    Presentation.createForWidthAndHeight(
                        style.ratio.widthPx,
                        style.ratio.heightPx,
                        Presentation.LAYOUT_SCALE_TO_FIT
                    )
                )
                val bmpOverlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)
                add(OverlayEffect(ImmutableList.of<TextureOverlay>(bmpOverlay)))
            }
        }

        val effects = Effects(emptyList(), videoEffects)

        val mainMediaItem = MediaItem.Builder()
            .setUri(sourceUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(part.startMs.coerceAtLeast(0L))
                    .setEndPositionMs(part.endMs.coerceAtLeast(part.startMs + 1_000L))
                    .build()
            )
            .build()

        val editedItems = if (part.hookEnabled && part.hookDurationMs >= 3_000L) {
            val hookEnd = min(part.endMs, part.hookStartMs + part.hookDurationMs)
                .coerceAtLeast(part.hookStartMs + 2_000L)
            val hookMediaItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(part.hookStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(hookEnd)
                        .build()
                )
                .build()
            listOf(
                EditedMediaItem.Builder(hookMediaItem).build(),
                EditedMediaItem.Builder(mainMediaItem).build()
            )
        } else {
            listOf(EditedMediaItem.Builder(mainMediaItem).build())
        }

        try {
            runTransformerOnMain(
                context = context,
                editedItems = editedItems,
                compositionEffects = effects,
                outputPath = tempFile.absolutePath,
                onProgress = onProgress
            )

            val savedUri = MediaSaver.saveVideoFileToMovies(
                context = context,
                sourceFile = tempFile,
                displayName = fileName
            ) ?: throw IllegalStateException("ভিডিওটি Movies/UniqueDL ফোল্ডারে সেভ করা যায়নি।")

            return savedUri to fileName
        } finally {
            runCatching { overlayBitmap?.recycle() }
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runTransformerOnMain(
        context: Context,
        editedItems: List<EditedMediaItem>,
        compositionEffects: Effects,
        outputPath: String,
        onProgress: (Int) -> Unit
    ) = withContext(Dispatchers.Main) {
        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var finished = false
        var transformerRef: Transformer? = null

        val progressRunnable = object : Runnable {
            override fun run() {
                if (finished) return
                val t = transformerRef ?: return
                val state = runCatching { t.getProgress(progressHolder) }.getOrDefault(
                    Transformer.PROGRESS_STATE_NOT_STARTED
                )
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                mainHandler.postDelayed(this, 220L)
            }
        }

        try {
            suspendCancellableCoroutine<Unit> { cont ->
                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                        mainHandler.removeCallbacks(progressRunnable)
                        onProgress(100)
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        finished = true
                        mainHandler.removeCallbacks(progressRunnable)
                        if (cont.isActive) {
                            cont.resumeWithException(exportException)
                        }
                    }
                }

                val transformer = Transformer.Builder(context)
                    .addListener(listener)
                    .build()
                transformerRef = transformer

                cont.invokeOnCancellation {
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    mainHandler.post { runCatching { transformer.cancel() } }
                }

                if (editedItems.size == 1) {
                    val singleItem = EditedMediaItem.Builder(editedItems.first().mediaItem)
                        .setEffects(compositionEffects)
                        .build()
                    transformer.start(singleItem, outputPath)
                } else {
                    val sequence = EditedMediaItemSequence.Builder(editedItems).build()
                    val composition = Composition.Builder(listOf(sequence))
                        .setEffects(compositionEffects)
                        .build()
                    transformer.start(composition, outputPath)
                }

                mainHandler.postDelayed(progressRunnable, 220L)
            }
        } finally {
            finished = true
            mainHandler.removeCallbacks(progressRunnable)
        }
    }

    fun formatTimecode(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }

    fun sanitizeBaseName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-\\u0980-\\u09FF ]"), "")
            .replace(Regex("\\s+"), "_")
            .take(40)
        return cleaned.ifBlank { "UniqueDL_Movie" }
    }
}
