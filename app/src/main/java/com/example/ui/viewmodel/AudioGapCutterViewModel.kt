package com.example.ui.viewmodel

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.AudioCutPreset
import com.example.util.AudioExportFormat
import com.example.util.AudioGapCutterEngine
import com.example.util.DecodedPcmAudio
import com.example.util.GapAnalysisResult
import com.example.util.MediaSaver
import com.example.util.WaveformBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class PreviewAudioMode {
    CLEANED,
    ORIGINAL
}

data class AudioGapCutterUiState(
    val sourceUri: Uri? = null,
    val sourceFileName: String? = null,
    val exportBaseName: String = "",
    val sampleRate: Int = 0,
    val channelCount: Int = 0,
    val selectedPreset: AudioCutPreset? = AudioCutPreset.YOUTUBE_BALANCED,
    val thresholdDb: Float = AudioCutPreset.YOUTUBE_BALANCED.thresholdDb,
    val minGapMs: Int = AudioCutPreset.YOUTUBE_BALANCED.minGapMs,
    val paddingMs: Int = AudioCutPreset.YOUTUBE_BALANCED.paddingMs,
    val exportFormat: AudioExportFormat = AudioExportFormat.M4A_AAC,
    val originalDurationMs: Long = 0L,
    val cleanedDurationMs: Long = 0L,
    val savedDurationMs: Long = 0L,
    val removedGapCount: Int = 0,
    val keptSegmentCount: Int = 0,
    val waveformBars: List<WaveformBar> = emptyList(),
    val isLoadingFile: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isPreparingPreview: Boolean = false,
    val isExporting: Boolean = false,
    val statusText: String? = null,
    val previewMode: PreviewAudioMode = PreviewAudioMode.CLEANED,
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 0L,
    val playbackDurationMs: Long = 0L,
    val lastExportedUri: Uri? = null,
    val lastExportedFileName: String? = null,
    val lastExportedMime: String? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
) {
    val hasLoadedAudio: Boolean get() = sourceUri != null && originalDurationMs > 0L
}

class AudioGapCutterViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AudioGapCutterUiState())
    val uiState: StateFlow<AudioGapCutterUiState> = _uiState.asStateFlow()

    private var decodedAudio: DecodedPcmAudio? = null
    private var latestAnalysis: GapAnalysisResult? = null
    private var previewFileDirty = true
    private var cachedCleanedPreviewFile: File? = null

    private var analysisJob: Job? = null
    private var playbackPollJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

    fun loadAudioFile(uri: Uri) {
        stopPlayback()
        val displayName = resolveDisplayName(uri)
        val cleanDefaultName = displayName
            .substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9_\\-\\u0980-\\u09FF ]"), "")
            .trim()
            .ifBlank { "voice_narration" } + "_clean"

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    sourceUri = uri,
                    sourceFileName = displayName,
                    exportBaseName = cleanDefaultName,
                    isLoadingFile = true,
                    statusText = "অডিও ফাইল ডিকোড ও অ্যানালাইজ করা হচ্ছে...",
                    errorMessage = null,
                    successMessage = null,
                    lastExportedUri = null,
                    lastExportedFileName = null
                )
            }

            try {
                val pcm = AudioGapCutterEngine.decodeAudioUri(getApplication(), uri)
                decodedAudio = pcm
                previewFileDirty = true

                val stateNow = _uiState.value
                val analysis = withContext(Dispatchers.Default) {
                    AudioGapCutterEngine.analyzeGaps(
                        audio = pcm,
                        thresholdDb = stateNow.thresholdDb,
                        minGapMs = stateNow.minGapMs,
                        paddingMs = stateNow.paddingMs
                    )
                }
                latestAnalysis = analysis

                _uiState.update {
                    it.copy(
                        sampleRate = pcm.sampleRate,
                        channelCount = pcm.channelCount,
                        originalDurationMs = analysis.originalDurationMs,
                        cleanedDurationMs = analysis.cleanedDurationMs,
                        savedDurationMs = analysis.savedDurationMs,
                        removedGapCount = analysis.removedGapCount,
                        keptSegmentCount = analysis.keptSegments.size,
                        waveformBars = analysis.waveformBars,
                        playbackDurationMs = analysis.cleanedDurationMs,
                        playbackPositionMs = 0L,
                        isLoadingFile = false,
                        statusText = null
                    )
                }
            } catch (e: Throwable) {
                decodedAudio = null
                latestAnalysis = null
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        statusText = null,
                        errorMessage = e.message ?: "অডিও ফাইলটি পড়া যায়নি। অনুগ্রহ করে সঠিক WAV বা MP3 ফাইল দিন।"
                    )
                }
            }
        }
    }

    fun applyPreset(preset: AudioCutPreset) {
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                thresholdDb = preset.thresholdDb,
                minGapMs = preset.minGapMs,
                paddingMs = preset.paddingMs,
                successMessage = null,
                errorMessage = null
            )
        }
        reanalyzeAsync()
    }

    fun updateThresholdDb(value: Float) {
        _uiState.update {
            it.copy(
                selectedPreset = null,
                thresholdDb = value,
                successMessage = null
            )
        }
        reanalyzeAsync()
    }

    fun updateMinGapMs(value: Int) {
        _uiState.update {
            it.copy(
                selectedPreset = null,
                minGapMs = value,
                successMessage = null
            )
        }
        reanalyzeAsync()
    }

    fun updatePaddingMs(value: Int) {
        _uiState.update {
            it.copy(
                selectedPreset = null,
                paddingMs = value,
                successMessage = null
            )
        }
        reanalyzeAsync()
    }

    fun updateExportBaseName(name: String) {
        _uiState.update { it.copy(exportBaseName = name, errorMessage = null) }
    }

    fun selectExportFormat(format: AudioExportFormat) {
        _uiState.update { it.copy(exportFormat = format) }
    }

    fun setPreviewMode(mode: PreviewAudioMode) {
        if (_uiState.value.previewMode == mode) return
        stopPlayback()
        val analysis = latestAnalysis
        _uiState.update {
            it.copy(
                previewMode = mode,
                playbackPositionMs = 0L,
                playbackDurationMs = if (mode == PreviewAudioMode.CLEANED) {
                    analysis?.cleanedDurationMs ?: 0L
                } else {
                    analysis?.originalDurationMs ?: 0L
                }
            )
        }
    }

    fun togglePlayback() {
        val current = _uiState.value
        if (!current.hasLoadedAudio || current.isPreparingPreview) return

        val player = mediaPlayer
        if (player != null) {
            if (player.isPlaying) {
                runCatching { player.pause() }
                playbackPollJob?.cancel()
                _uiState.update { it.copy(isPlaying = false) }
            } else {
                runCatching { player.start() }
                startPlaybackPolling()
                _uiState.update { it.copy(isPlaying = true) }
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPreparingPreview = true, errorMessage = null) }
            try {
                val app = getApplication<Application>()
                val newPlayer = MediaPlayer()
                if (current.previewMode == PreviewAudioMode.ORIGINAL) {
                    val uri = current.sourceUri ?: return@launch
                    newPlayer.setDataSource(app, uri)
                } else {
                    val previewFile = ensureCleanedPreviewWav()
                    newPlayer.setDataSource(previewFile.absolutePath)
                }
                newPlayer.prepare()
                newPlayer.setOnCompletionListener {
                    playbackPollJob?.cancel()
                    _uiState.update {
                        it.copy(isPlaying = false, playbackPositionMs = it.playbackDurationMs)
                    }
                    releasePlayerOnly()
                }
                mediaPlayer = newPlayer
                newPlayer.start()
                _uiState.update {
                    it.copy(
                        isPreparingPreview = false,
                        isPlaying = true,
                        playbackDurationMs = newPlayer.duration.toLong().coerceAtLeast(1L),
                        playbackPositionMs = 0L
                    )
                }
                startPlaybackPolling()
            } catch (e: Throwable) {
                releasePlayerOnly()
                _uiState.update {
                    it.copy(
                        isPreparingPreview = false,
                        isPlaying = false,
                        errorMessage = "অডিও প্রিভিউ প্লে করা যায়নি: ${e.message.orEmpty()}"
                    )
                }
            }
        }
    }

    fun seekPlayback(fraction: Float) {
        val player = mediaPlayer ?: return
        val dur = _uiState.value.playbackDurationMs.coerceAtLeast(1L)
        val targetMs = (fraction.coerceIn(0f, 1f) * dur).toInt()
        runCatching { player.seekTo(targetMs) }
        _uiState.update { it.copy(playbackPositionMs = targetMs.toLong()) }
    }

    fun stopPlayback() {
        playbackPollJob?.cancel()
        releasePlayerOnly()
        _uiState.update { it.copy(isPlaying = false, playbackPositionMs = 0L) }
    }

    fun exportCleanedAudio() {
        val audio = decodedAudio
        val analysis = latestAnalysis
        val current = _uiState.value
        if (audio == null || analysis == null || current.isExporting) return

        val sanitizedBase = current.exportBaseName
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .ifBlank { "UniqueDL_Audio_${System.currentTimeMillis() % 10000}" }
        val finalFileName = "$sanitizedBase.${current.exportFormat.extension}"

        stopPlayback()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExporting = true,
                    statusText = "গ্যাপ কেটে ${current.exportFormat.label} ফাইল তৈরি হচ্ছে...",
                    errorMessage = null,
                    successMessage = null
                )
            }

            var tempFile: File? = null
            try {
                val app = getApplication<Application>()
                val stitched = withContext(Dispatchers.Default) {
                    AudioGapCutterEngine.stitchKeptSegments(audio, analysis.keptSegments)
                }
                if (stitched.isEmpty()) {
                    throw IllegalStateException("এক্সপোর্ট করার মতো কোনো অডিও পাওয়া যায়নি। Threshold একটু কমান।")
                }

                tempFile = File(app.cacheDir, "export_${System.currentTimeMillis()}.${current.exportFormat.extension}")
                when (current.exportFormat) {
                    AudioExportFormat.M4A_AAC -> AudioGapCutterEngine.writeM4aAacFile(
                        samples = stitched,
                        sampleRate = audio.sampleRate,
                        channelCount = audio.channelCount,
                        outputFile = tempFile
                    )

                    AudioExportFormat.WAV_LOSSLESS -> AudioGapCutterEngine.writeWavFile(
                        samples = stitched,
                        sampleRate = audio.sampleRate,
                        channelCount = audio.channelCount,
                        outputFile = tempFile
                    )
                }

                val savedUri = MediaSaver.saveAudioFileToDownloads(
                    context = app,
                    sourceFile = tempFile,
                    displayName = finalFileName,
                    mimeType = current.exportFormat.mimeType
                ) ?: throw IllegalStateException("Downloads ফোল্ডারে সেভ করা যায়নি।")

                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusText = null,
                        lastExportedUri = savedUri,
                        lastExportedFileName = finalFileName,
                        lastExportedMime = current.exportFormat.mimeType,
                        successMessage = "Downloads/UniqueDL/$finalFileName হিসেবে সেভ হয়েছে! (${formatMs(analysis.savedDurationMs)} গ্যাপ কমানো হয়েছে)"
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusText = null,
                        errorMessage = e.message ?: "অডিও এক্সপোর্ট করতে সমস্যা হয়েছে।"
                    )
                }
            } finally {
                runCatching { tempFile?.delete() }
            }
        }
    }

    private fun reanalyzeAsync() {
        val audio = decodedAudio ?: return
        stopPlayback()
        previewFileDirty = true
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true) }
            val snap = _uiState.value
            val analysis = withContext(Dispatchers.Default) {
                AudioGapCutterEngine.analyzeGaps(
                    audio = audio,
                    thresholdDb = snap.thresholdDb,
                    minGapMs = snap.minGapMs,
                    paddingMs = snap.paddingMs
                )
            }
            latestAnalysis = analysis
            _uiState.update {
                it.copy(
                    originalDurationMs = analysis.originalDurationMs,
                    cleanedDurationMs = analysis.cleanedDurationMs,
                    savedDurationMs = analysis.savedDurationMs,
                    removedGapCount = analysis.removedGapCount,
                    keptSegmentCount = analysis.keptSegments.size,
                    waveformBars = analysis.waveformBars,
                    playbackDurationMs = if (it.previewMode == PreviewAudioMode.CLEANED) {
                        analysis.cleanedDurationMs
                    } else {
                        analysis.originalDurationMs
                    },
                    playbackPositionMs = 0L,
                    isAnalyzing = false
                )
            }
        }
    }

    private suspend fun ensureCleanedPreviewWav(): File {
        val existing = cachedCleanedPreviewFile
        if (!previewFileDirty && existing != null && existing.exists()) {
            return existing
        }
        val audio = decodedAudio ?: throw IllegalStateException("No audio loaded.")
        val analysis = latestAnalysis ?: throw IllegalStateException("Audio not analyzed.")
        val stitched = withContext(Dispatchers.Default) {
            AudioGapCutterEngine.stitchKeptSegments(audio, analysis.keptSegments)
        }
        val previewFile = File(getApplication<Application>().cacheDir, "cleaned_preview.wav")
        AudioGapCutterEngine.writeWavFile(stitched, audio.sampleRate, audio.channelCount, previewFile)
        cachedCleanedPreviewFile = previewFile
        previewFileDirty = false
        return previewFile
    }

    private fun startPlaybackPolling() {
        playbackPollJob?.cancel()
        playbackPollJob = viewModelScope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                val pos = runCatching {
                    if (player.isPlaying) player.currentPosition.toLong() else -1L
                }.getOrDefault(-1L)
                if (pos < 0L) break
                _uiState.update { it.copy(playbackPositionMs = pos) }
                delay(80L)
            }
        }
    }

    private fun releasePlayerOnly() {
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "audio.wav"
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
        runCatching { cachedCleanedPreviewFile?.delete() }
    }

    companion object {
        fun formatMs(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            val tenths = ((ms % 1000L) / 100L).coerceAtLeast(0L)
            return if (mins > 0) {
                String.format("%02d:%02d.%d", mins, secs, tenths)
            } else {
                String.format("00:%02d.%d", secs, tenths)
            }
        }
    }
}
