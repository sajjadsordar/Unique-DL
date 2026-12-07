package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BannerBgStyle
import com.example.data.model.CustomFontItem
import com.example.data.model.FrameDividerStyle
import com.example.data.model.PartExportState
import com.example.data.model.SourceVideoMetadata
import com.example.data.model.VideoFramePreset
import com.example.data.model.VideoFrameRatio
import com.example.data.model.VideoFrameStyleConfig
import com.example.data.model.VideoPartPlan
import com.example.data.model.VideoSplitMode
import com.example.data.model.WatermarkCorner
import com.example.data.network.GeminiDirectClient
import com.example.util.NewsCardFontStyle
import com.example.util.VideoFrameOverlayRenderer
import com.example.util.VideoPartEngine
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VideoSplitterUiState(
    val sourceVideo: SourceVideoMetadata? = null,
    val isAnalyzingVideo: Boolean = false,
    val analysisStatusText: String = "",
    val splitMode: VideoSplitMode = VideoSplitMode.AUTO_BALANCE_3_4,
    val customMinutes: Float = 3.5f,
    val smartSilenceCut: Boolean = true,
    val globalHookIntroEnabled: Boolean = true,
    val hookDurationSec: Int = 8,
    val frameStyle: VideoFrameStyleConfig = VideoFrameStyleConfig(),
    val customFonts: List<CustomFontItem> = emptyList(),
    val globalTopText: String = "রহস্যময় এই গল্পের শুরুটা দেখুন—",
    val globalBottomText: String = "শেষ পর্যন্ত দেখলে চমকে যাবেন!",
    val syncTextAcrossAllParts: Boolean = false,
    val outputBaseName: String = "Movie_Recap",
    val parts: List<VideoPartPlan> = emptyList(),
    val selectedPartIndex: Int = 0,
    val previewOverlayBitmap: Bitmap? = null,
    val isPreviewPlaying: Boolean = false,
    val previewPlayHookOnly: Boolean = false,
    val isAiAnalyzingHooks: Boolean = false,
    val aiStatusText: String? = null,
    val isBatchExporting: Boolean = false,
    val batchExportSummary: String? = null,
    val statusBanner: String? = null,
    val errorMessage: String? = null
) {
    val activePart: VideoPartPlan?
        get() = parts.getOrNull(selectedPartIndex) ?: parts.firstOrNull()

    val effectiveSourceAspect: Float
        get() = sourceVideo?.let {
            VideoFrameOverlayRenderer.computeEffectiveAspect(it.width, it.height, it.rotationDegrees)
        } ?: (16f / 9f)
}

class VideoSplitterViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val geminiClient = GeminiDirectClient()

    private val _uiState = MutableStateFlow(VideoSplitterUiState())
    val uiState: StateFlow<VideoSplitterUiState> = _uiState.asStateFlow()

    private var audioEnergyProfile: FloatArray = FloatArray(0)
    private var loadJob: Job? = null
    private var overlayRenderJob: Job? = null
    private var aiJob: Job? = null
    private var exportJob: Job? = null
    private var thumbRefreshJob: Job? = null

    init {
        refreshSavedCustomFonts()
        scheduleOverlayPreviewRender()
    }

    private fun customFontsDir(): File = File(appContext.filesDir, "custom_fonts").apply { mkdirs() }

    private fun refreshSavedCustomFonts() {
        viewModelScope.launch(Dispatchers.IO) {
            val items = customFontsDir()
                .listFiles { f ->
                    f.isFile && (f.name.endsWith(".ttf", ignoreCase = true) || f.name.endsWith(".otf", ignoreCase = true))
                }
                ?.sortedBy { it.name.lowercase() }
                ?.map { file ->
                    val label = file.nameWithoutExtension
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                        .take(22)
                        .ifEmpty { "Custom Font" }
                    CustomFontItem(displayName = label, filePath = file.absolutePath)
                } ?: emptyList()
            _uiState.update { it.copy(customFonts = items) }
        }
    }

    fun importCustomFontUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                var rawName = "MyBanglaFont.ttf"
                runCatching {
                    appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val queried = cursor.getString(0)?.trim().orEmpty()
                                if (queried.isNotEmpty()) rawName = queried
                            }
                        }
                }
                val ext = if (rawName.endsWith(".otf", ignoreCase = true)) ".otf" else ".ttf"
                val safeBase = rawName.substringBeforeLast('.')
                    .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
                    .replace(Regex("\\s+"), "_")
                    .take(28)
                    .ifBlank { "CustomFont_${System.currentTimeMillis() % 10000}" }
                val destFile = File(customFontsDir(), "$safeBase$ext")

                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                } ?: throw IllegalStateException("ফন্ট ফাইলটি পড়া যায়নি।")

                // Validate that Android can load this TTF/OTF file
                val parsed = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
                if (parsed == null) {
                    destFile.delete()
                    _uiState.update {
                        it.copy(errorMessage = "সঠিক .ttf বা .otf বাংলা ফন্ট ফাইল সিলেক্ট করুন।")
                    }
                    return@launch
                }

                _uiState.update { state ->
                    state.copy(
                        frameStyle = state.frameStyle.copy(customFontPath = destFile.absolutePath),
                        errorMessage = null,
                        statusBanner = "নিজের ফন্ট '$safeBase' যুক্ত হয়েছে!"
                    )
                }
                refreshSavedCustomFonts()
                scheduleOverlayPreviewRender()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(errorMessage = "ফন্ট ইমপোর্ট ব্যর্থ: ${t.localizedMessage ?: "সঠিক .ttf/.otf ফাইল দিন"}")
                }
            }
        }
    }

    fun selectCustomFont(filePath: String) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(customFontPath = filePath)) }
        scheduleOverlayPreviewRender()
    }

    fun deleteCustomFont(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(filePath).delete() }
            _uiState.update { state ->
                val resetPath = if (state.frameStyle.customFontPath == filePath) null else state.frameStyle.customFontPath
                state.copy(frameStyle = state.frameStyle.copy(customFontPath = resetPath))
            }
            refreshSavedCustomFonts()
            scheduleOverlayPreviewRender()
        }
    }

    fun loadVideoUri(uri: Uri) {
        loadJob?.cancel()
        exportJob?.cancel()
        aiJob?.cancel()

        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAnalyzingVideo = true,
                    analysisStatusText = "ভিডিও মেটাডেটা ও অডিও পজ বিশ্লেষণ হচ্ছে…",
                    errorMessage = null,
                    statusBanner = null,
                    aiStatusText = null,
                    isPreviewPlaying = false
                )
            }
            try {
                val metadata = VideoPartEngine.readMetadata(appContext, uri)
                if (metadata.durationMs <= 1_000L) {
                    _uiState.update {
                        it.copy(
                            isAnalyzingVideo = false,
                            errorMessage = "ভিডিওটি পড়া যায়নি বা ফরম্যাট সাপোর্টেড নয়।"
                        )
                    }
                    return@launch
                }

                val current = _uiState.value
                audioEnergyProfile = FloatArray(0)
                val initialPlans = VideoPartEngine.buildPartPlans(
                    durationMs = metadata.durationMs,
                    splitMode = current.splitMode,
                    customMinutes = current.customMinutes,
                    smartSilenceCut = false,
                    hookIntroEnabled = current.globalHookIntroEnabled,
                    hookDurationMs = current.hookDurationSec * 1_000L,
                    audioProfile = audioEnergyProfile,
                    globalTopText = current.globalTopText,
                    globalBottomText = current.globalBottomText
                )

                // Show video & parts IMMEDIATELY (< 0.3s) without blocking UI on audio scan
                _uiState.update {
                    it.copy(
                        sourceVideo = metadata,
                        outputBaseName = metadata.displayName,
                        isAnalyzingVideo = false,
                        analysisStatusText = "",
                        parts = initialPlans,
                        selectedPartIndex = 0,
                        statusBanner = "${initialPlans.size}টি পার্টে ভাগ করা হয়েছে (${VideoPartEngine.formatTimecode(metadata.durationMs)})"
                    )
                }
                scheduleOverlayPreviewRender()
                loadThumbnailsForParts(uri, initialPlans)

                // Refine Smart Silence Cuts & Offline Audio Drama Peaks silently in background
                val scannedProfile = VideoPartEngine.scanAudioEnergyProfile(
                    context = appContext,
                    uri = uri,
                    durationMs = metadata.durationMs
                )
                audioEnergyProfile = scannedProfile
                val latest = _uiState.value
                if (latest.sourceVideo?.uri == uri && scannedProfile.any { it > 0f }) {
                    val refinedPlans = VideoPartEngine.buildPartPlans(
                        durationMs = metadata.durationMs,
                        splitMode = latest.splitMode,
                        customMinutes = latest.customMinutes,
                        smartSilenceCut = latest.smartSilenceCut,
                        hookIntroEnabled = latest.globalHookIntroEnabled,
                        hookDurationMs = latest.hookDurationSec * 1_000L,
                        audioProfile = scannedProfile,
                        globalTopText = latest.globalTopText,
                        globalBottomText = latest.globalBottomText,
                        existingParts = latest.parts
                    )
                    _uiState.update { it.copy(parts = refinedPlans) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isAnalyzingVideo = false,
                        errorMessage = "ভিডিও লোড করতে সমস্যা হয়েছে: ${t.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    private fun loadThumbnailsForParts(uri: Uri, plans: List<VideoPartPlan>) {
        viewModelScope.launch {
            plans.forEachIndexed { idx, part ->
                val sampleMs = if (part.hookEnabled) part.hookStartMs else (part.startMs + part.mainDurationMs / 3L)
                val path = VideoPartEngine.extractPreviewThumbnail(
                    context = appContext,
                    uri = uri,
                    timeMs = sampleMs,
                    tag = "p${part.partIndex}"
                )
                if (path != null) {
                    _uiState.update { state ->
                        if (idx !in state.parts.indices) return@update state
                        val updated = state.parts.toMutableList()
                        updated[idx] = updated[idx].copy(thumbnailPath = path)
                        state.copy(parts = updated)
                    }
                }
            }
        }
    }

    fun selectPart(index: Int) {
        _uiState.update { state ->
            val safe = index.coerceIn(0, (state.parts.size - 1).coerceAtLeast(0))
            state.copy(selectedPartIndex = safe, isPreviewPlaying = false)
        }
        scheduleOverlayPreviewRender()
    }

    fun setSplitMode(mode: VideoSplitMode) {
        _uiState.update { it.copy(splitMode = mode) }
        rebuildParts()
    }

    fun setCustomMinutes(minutes: Float) {
        _uiState.update {
            it.copy(
                splitMode = VideoSplitMode.CUSTOM,
                customMinutes = minutes.coerceIn(1.0f, 8.0f)
            )
        }
        rebuildParts()
    }

    fun toggleSmartSilenceCut(enabled: Boolean) {
        _uiState.update { it.copy(smartSilenceCut = enabled) }
        rebuildParts()
    }

    fun toggleGlobalHookIntro(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                globalHookIntroEnabled = enabled,
                parts = state.parts.map { part ->
                    part.copy(hookEnabled = enabled && part.mainDurationMs >= 25_000L)
                }
            )
        }
    }

    fun setHookDurationSec(sec: Int) {
        val safeSec = sec.coerceIn(5, 12)
        val durMs = safeSec * 1_000L
        _uiState.update { state ->
            state.copy(
                hookDurationSec = safeSec,
                parts = state.parts.map { part ->
                    val maxStart = (part.endMs - durMs).coerceAtLeast(part.startMs)
                    part.copy(
                        hookDurationMs = durMs,
                        hookStartMs = part.hookStartMs.coerceIn(part.startMs, maxStart)
                    )
                }
            )
        }
    }

    private fun rebuildParts() {
        val state = _uiState.value
        val source = state.sourceVideo ?: return
        val rebuilt = VideoPartEngine.buildPartPlans(
            durationMs = source.durationMs,
            splitMode = state.splitMode,
            customMinutes = state.customMinutes,
            smartSilenceCut = state.smartSilenceCut,
            hookIntroEnabled = state.globalHookIntroEnabled,
            hookDurationMs = state.hookDurationSec * 1_000L,
            audioProfile = audioEnergyProfile,
            globalTopText = state.globalTopText,
            globalBottomText = state.globalBottomText,
            existingParts = state.parts
        )
        _uiState.update {
            it.copy(
                parts = rebuilt,
                selectedPartIndex = it.selectedPartIndex.coerceIn(0, (rebuilt.size - 1).coerceAtLeast(0)),
                isPreviewPlaying = false
            )
        }
        scheduleOverlayPreviewRender()
        loadThumbnailsForParts(source.uri, rebuilt)
    }

    fun togglePartHookEnabled(partIdx: Int, enabled: Boolean) {
        _uiState.update { state ->
            if (partIdx !in state.parts.indices) return@update state
            val updated = state.parts.toMutableList()
            updated[partIdx] = updated[partIdx].copy(hookEnabled = enabled)
            state.copy(parts = updated)
        }
    }

    fun updatePartHookStartMs(partIdx: Int, newHookStartMs: Long) {
        val source = _uiState.value.sourceVideo
        _uiState.update { state ->
            if (partIdx !in state.parts.indices) return@update state
            val target = state.parts[partIdx]
            val maxStart = (target.endMs - target.hookDurationMs).coerceAtLeast(target.startMs)
            val clamped = newHookStartMs.coerceIn(target.startMs, maxStart)
            val updated = state.parts.toMutableList()
            updated[partIdx] = target.copy(
                hookStartMs = clamped,
                hookReasonBn = "ম্যানুয়ালি নির্বাচিত হুক (${VideoPartEngine.formatTimecode(clamped)})"
            )
            state.copy(parts = updated)
        }
        if (source != null) {
            thumbRefreshJob?.cancel()
            thumbRefreshJob = viewModelScope.launch {
                delay(240L)
                val part = _uiState.value.parts.getOrNull(partIdx) ?: return@launch
                val path = VideoPartEngine.extractPreviewThumbnail(
                    context = appContext,
                    uri = source.uri,
                    timeMs = part.hookStartMs,
                    tag = "p${part.partIndex}_h"
                )
                if (path != null) {
                    _uiState.update { state ->
                        if (partIdx !in state.parts.indices) return@update state
                        val updated = state.parts.toMutableList()
                        updated[partIdx] = updated[partIdx].copy(thumbnailPath = path)
                        state.copy(parts = updated)
                    }
                }
            }
        }
    }

    // --- Frame & Bengali Typography Customization ---

    fun selectFrameRatio(ratio: VideoFrameRatio) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(ratio = ratio)) }
        scheduleOverlayPreviewRender()
    }

    fun applyFramePreset(preset: VideoFramePreset) {
        _uiState.update { state ->
            state.copy(
                frameStyle = state.frameStyle.copy(
                    preset = preset,
                    topBarColor = preset.topBarColor,
                    bottomBarColor = preset.bottomBarColor,
                    topTextColor = preset.topTextColor,
                    bottomTextColor = preset.bottomTextColor,
                    bgStyle = preset.bgStyle,
                    dividerStyle = preset.dividerStyle,
                    textOutlineEnabled = preset.textOutline,
                    fontStyle = preset.defaultFont
                )
            )
        }
        scheduleOverlayPreviewRender()
    }

    fun setTopBarColor(color: Int) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(topBarColor = color)) }
        scheduleOverlayPreviewRender()
    }

    fun setBottomBarColor(color: Int) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(bottomBarColor = color)) }
        scheduleOverlayPreviewRender()
    }

    fun setTopTextColor(color: Int) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(topTextColor = color)) }
        scheduleOverlayPreviewRender()
    }

    fun setBottomTextColor(color: Int) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(bottomTextColor = color)) }
        scheduleOverlayPreviewRender()
    }

    fun setBannerBgStyle(bgStyle: BannerBgStyle) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(bgStyle = bgStyle)) }
        scheduleOverlayPreviewRender()
    }

    fun setDividerStyle(dividerStyle: FrameDividerStyle) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(dividerStyle = dividerStyle)) }
        scheduleOverlayPreviewRender()
    }

    fun toggleTextOutline(enabled: Boolean) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(textOutlineEnabled = enabled)) }
        scheduleOverlayPreviewRender()
    }

    fun selectFontStyle(font: NewsCardFontStyle) {
        _uiState.update {
            it.copy(frameStyle = it.frameStyle.copy(fontStyle = font, customFontPath = null))
        }
        scheduleOverlayPreviewRender()
    }

    fun setBarHeightScale(scale: Float) {
        _uiState.update {
            it.copy(frameStyle = it.frameStyle.copy(barHeightScale = scale.coerceIn(0.72f, 1.45f)))
        }
        scheduleOverlayPreviewRender()
    }

    fun applyViralHookTemplate(top: String, bottom: String) {
        _uiState.update { state ->
            val idx = state.selectedPartIndex
            val updatedParts = if (state.syncTextAcrossAllParts) {
                state.parts.map { it.copy(topText = top, bottomText = bottom) }
            } else {
                state.parts.mapIndexed { i, p -> if (i == idx) p.copy(topText = top, bottomText = bottom) else p }
            }
            state.copy(
                globalTopText = if (state.syncTextAcrossAllParts || state.parts.isEmpty()) top else state.globalTopText,
                globalBottomText = if (state.syncTextAcrossAllParts || state.parts.isEmpty()) bottom else state.globalBottomText,
                parts = updatedParts
            )
        }
        scheduleOverlayPreviewRender()
    }

    fun setTextScale(scale: Float) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(textScale = scale.coerceIn(0.75f, 1.35f))) }
        scheduleOverlayPreviewRender()
    }

    fun setVideoZoom(zoom: Float) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(videoZoom = zoom.coerceIn(1.0f, 1.35f))) }
    }

    fun setPageWatermark(text: String) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(pageWatermark = text.take(28))) }
        scheduleOverlayPreviewRender()
    }

    fun setWatermarkCorner(corner: WatermarkCorner) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(watermarkCorner = corner)) }
        scheduleOverlayPreviewRender()
    }

    fun setWatermarkColor(color: Int) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(watermarkColor = color)) }
        scheduleOverlayPreviewRender()
    }

    fun setWatermarkAlpha(alpha: Float) {
        _uiState.update {
            it.copy(frameStyle = it.frameStyle.copy(watermarkAlpha = alpha.coerceIn(0.15f, 1.0f)))
        }
        scheduleOverlayPreviewRender()
    }

    fun togglePartBadge(show: Boolean) {
        _uiState.update { it.copy(frameStyle = it.frameStyle.copy(showPartBadge = show)) }
        scheduleOverlayPreviewRender()
    }

    fun setPartBadgePosition(normX: Float, normY: Float) {
        _uiState.update {
            it.copy(
                frameStyle = it.frameStyle.copy(
                    partBadgeX = normX.coerceIn(0f, 1f),
                    partBadgeY = normY.coerceIn(0f, 1f)
                )
            )
        }
        scheduleOverlayPreviewRender()
    }

    fun toggleSyncTextAcrossAllParts(sync: Boolean) {
        _uiState.update { state ->
            val active = state.activePart
            val top = active?.topText ?: state.globalTopText
            val bottom = active?.bottomText ?: state.globalBottomText
            state.copy(
                syncTextAcrossAllParts = sync,
                globalTopText = top,
                globalBottomText = bottom,
                parts = if (sync) {
                    state.parts.map { it.copy(topText = top, bottomText = bottom) }
                } else {
                    state.parts
                }
            )
        }
        scheduleOverlayPreviewRender()
    }

    fun updateActiveTopText(text: String) {
        _uiState.update { state ->
            val idx = state.selectedPartIndex
            val updatedParts = if (state.syncTextAcrossAllParts) {
                state.parts.map { it.copy(topText = text) }
            } else {
                state.parts.mapIndexed { i, p -> if (i == idx) p.copy(topText = text) else p }
            }
            state.copy(
                globalTopText = if (state.syncTextAcrossAllParts || state.parts.isEmpty()) text else state.globalTopText,
                parts = updatedParts
            )
        }
        scheduleOverlayPreviewRender()
    }

    fun updateActiveBottomText(text: String) {
        _uiState.update { state ->
            val idx = state.selectedPartIndex
            val updatedParts = if (state.syncTextAcrossAllParts) {
                state.parts.map { it.copy(bottomText = text) }
            } else {
                state.parts.mapIndexed { i, p -> if (i == idx) p.copy(bottomText = text) else p }
            }
            state.copy(
                globalBottomText = if (state.syncTextAcrossAllParts || state.parts.isEmpty()) text else state.globalBottomText,
                parts = updatedParts
            )
        }
        scheduleOverlayPreviewRender()
    }

    fun updateOutputBaseName(name: String) {
        _uiState.update { it.copy(outputBaseName = name.take(40)) }
    }

    fun setPreviewPlayback(playing: Boolean, hookOnly: Boolean = false) {
        _uiState.update { it.copy(isPreviewPlaying = playing, previewPlayHookOnly = hookOnly) }
    }

    // --- AI Hook & Viral Bengali Headline Finder ---

    fun analyzeActivePartWithAi() {
        val state = _uiState.value
        val source = state.sourceVideo ?: return
        val partIdx = state.selectedPartIndex
        if (partIdx !in state.parts.indices) return
        analyzePartsWithAiInternal(source, listOf(partIdx))
    }

    fun analyzeAllPartsWithAi() {
        val state = _uiState.value
        val source = state.sourceVideo ?: return
        if (state.parts.isEmpty()) return
        analyzePartsWithAiInternal(source, state.parts.indices.toList())
    }

    private fun analyzePartsWithAiInternal(source: SourceVideoMetadata, targetIndices: List<Int>) {
        if (!geminiClient.hasValidApiKey()) {
            _uiState.update {
                it.copy(
                    errorMessage = "AI Hook Finder ব্যবহার করতে AI Studio Secrets-এ GEMINI_API_KEY সেট করুন (অফলাইন অডিও পিক হুক ইতিমধ্যেই চালু আছে)।"
                )
            }
            return
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAiAnalyzingHooks = true,
                    errorMessage = null,
                    aiStatusText = "AI সিন ও সাসপেন্স বিশ্লেষণ শুরু হয়েছে…"
                )
            }
            var successCount = 0
            try {
                for ((step, idx) in targetIndices.withIndex()) {
                    val currentState = _uiState.value
                    val part = currentState.parts.getOrNull(idx) ?: continue
                    _uiState.update {
                        it.copy(aiStatusText = "পর্ব ${part.partIndex}/${currentState.parts.size} এর সেরা হুক ও বাংলা হেডলাইন খোঁজা হচ্ছে (${step + 1}/${targetIndices.size})…")
                    }

                    val sheetBytes = VideoPartEngine.buildPartContactSheetJpeg(
                        context = appContext,
                        uri = source.uri,
                        partStartMs = part.startMs,
                        partEndMs = part.endMs
                    ) ?: continue

                    val suggestion = geminiClient.analyzeVideoPartHook(
                        contactSheetJpeg = sheetBytes,
                        partIndex = part.partIndex,
                        totalParts = currentState.parts.size,
                        partStartSec = part.startMs / 1000.0,
                        partEndSec = part.endMs / 1000.0,
                        audioPeakSec = part.hookStartMs / 1000.0,
                        movieHint = source.displayName
                    )

                    val hookMs = (suggestion.hookStartSec * 1000.0).toLong()
                        .coerceIn(part.startMs, (part.endMs - part.hookDurationMs).coerceAtLeast(part.startMs))

                    val newThumb = VideoPartEngine.extractPreviewThumbnail(
                        context = appContext,
                        uri = source.uri,
                        timeMs = hookMs,
                        tag = "p${part.partIndex}_ai"
                    )

                    _uiState.update { state ->
                        if (idx !in state.parts.indices) return@update state
                        val updated = state.parts.toMutableList()
                        val old = updated[idx]
                        updated[idx] = old.copy(
                            hookEnabled = old.mainDurationMs >= 25_000L,
                            hookStartMs = hookMs,
                            hookReasonBn = suggestion.hookReasonBn,
                            isAiSuggested = true,
                            topText = suggestion.topHeadlineBn.ifBlank { old.topText },
                            bottomText = suggestion.bottomHeadlineBn.ifBlank { old.bottomText },
                            thumbnailPath = newThumb ?: old.thumbnailPath
                        )
                        state.copy(parts = updated)
                    }
                    successCount++
                    if (idx == _uiState.value.selectedPartIndex) {
                        scheduleOverlayPreviewRender()
                    }
                }
                _uiState.update {
                    it.copy(
                        isAiAnalyzingHooks = false,
                        aiStatusText = if (successCount > 0) {
                            "AI $successCount টি পার্টের সেরা হুক সিন ও বাংলা হেডলাইন সেট করেছে!"
                        } else {
                            null
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isAiAnalyzingHooks = false,
                        aiStatusText = null,
                        errorMessage = "AI বিশ্লেষণ ব্যর্থ: ${t.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}"
                    )
                }
            }
        }
    }

    // --- Hardware Media3 Transformer Export (Single or Batch All Parts) ---

    fun exportSinglePart(partIdx: Int) {
        val state = _uiState.value
        val source = state.sourceVideo ?: return
        if (partIdx !in state.parts.indices || state.isBatchExporting) return

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchExporting = true,
                    isPreviewPlaying = false,
                    errorMessage = null,
                    batchExportSummary = "পর্ব ${partIdx + 1} রেন্ডার ও সেভ হচ্ছে…"
                )
            }
            exportPartInternal(source.uri, partIdx)
            _uiState.update {
                it.copy(
                    isBatchExporting = false,
                    batchExportSummary = "পর্ব ${partIdx + 1} গ্যালারির Movies/UniqueDL-এ সেভ হয়েছে!"
                )
            }
        }
    }

    fun exportAllParts() {
        val state = _uiState.value
        val source = state.sourceVideo ?: return
        if (state.parts.isEmpty() || state.isBatchExporting) return

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            val total = state.parts.size
            _uiState.update {
                it.copy(
                    isBatchExporting = true,
                    isPreviewPlaying = false,
                    errorMessage = null,
                    batchExportSummary = "১/$total পার্ট এক্সপোর্ট শুরু হয়েছে…"
                )
            }
            var savedCount = 0
            for (idx in 0 until total) {
                _uiState.update {
                    it.copy(batchExportSummary = "পর্ব ${idx + 1}/$total এক্সপোর্ট হচ্ছে…")
                }
                val ok = exportPartInternal(source.uri, idx)
                if (ok) savedCount++
            }
            _uiState.update {
                it.copy(
                    isBatchExporting = false,
                    batchExportSummary = "$savedCount/$total টি ভিডিও পার্ট Movies/UniqueDL-এ সেভ সম্পন্ন!"
                )
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isBatchExporting = false,
                batchExportSummary = "এক্সপোর্ট বাতিল করা হয়েছে।",
                parts = state.parts.map { part ->
                    if (part.exportState is PartExportState.Exporting) {
                        part.copy(exportState = PartExportState.Idle)
                    } else {
                        part
                    }
                }
            )
        }
    }

    private suspend fun exportPartInternal(sourceUri: Uri, partIdx: Int): Boolean {
        val state = _uiState.value
        val part = state.parts.getOrNull(partIdx) ?: return false

        updatePartExportState(partIdx, PartExportState.Exporting(1))
        return try {
            val (uri, fileName) = VideoPartEngine.exportPartWithTransformer(
                context = appContext,
                sourceUri = sourceUri,
                sourceVideoAspect = state.effectiveSourceAspect,
                part = part,
                totalParts = state.parts.size,
                style = state.frameStyle,
                outputBaseName = state.outputBaseName,
                onProgress = { pct ->
                    updatePartExportState(partIdx, PartExportState.Exporting(pct))
                }
            )
            updatePartExportState(partIdx, PartExportState.Saved(uri, fileName))
            true
        } catch (e: CancellationException) {
            updatePartExportState(partIdx, PartExportState.Idle)
            throw e
        } catch (t: Throwable) {
            updatePartExportState(
                partIdx,
                PartExportState.Error(t.localizedMessage ?: "রেন্ডার ব্যর্থ হয়েছে")
            )
            false
        }
    }

    private fun updatePartExportState(partIdx: Int, newState: PartExportState) {
        _uiState.update { state ->
            if (partIdx !in state.parts.indices) return@update state
            val updated = state.parts.toMutableList()
            updated[partIdx] = updated[partIdx].copy(exportState = newState)
            state.copy(parts = updated)
        }
    }

    private fun scheduleOverlayPreviewRender() {
        overlayRenderJob?.cancel()
        overlayRenderJob = viewModelScope.launch {
            delay(20L)
            val state = _uiState.value
            val active = state.activePart
            val top = active?.topText ?: state.globalTopText
            val bottom = active?.bottomText ?: state.globalBottomText
            val partNum = active?.partIndex ?: 1
            val total = state.parts.size.coerceAtLeast(1)

            val rendered = withContext(Dispatchers.Default) {
                VideoFrameOverlayRenderer.renderOverlayBitmap(
                    context = appContext,
                    style = state.frameStyle,
                    topText = top,
                    bottomText = bottom,
                    partIndex = partNum,
                    totalParts = total,
                    sourceVideoAspect = state.effectiveSourceAspect,
                    scaleFactor = 0.65f
                )
            }
            _uiState.update { it.copy(previewOverlayBitmap = rendered) }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
        exportJob?.cancel()
        aiJob?.cancel()
    }
}
