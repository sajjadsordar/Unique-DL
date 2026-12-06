package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.network.GeminiDirectClient
import com.example.util.MediaSaver
import com.example.util.NotepadSpacingStyle
import com.example.util.PartHeaderStyle
import com.example.util.ScriptPartItem
import com.example.util.ScriptSentence
import com.example.util.ScriptSplitterEngine
import com.example.util.VoicePacePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class ScriptSplitterUiState(
    val rawScript: String = "",
    val totalWords: Int = 0,
    val totalEstimatedSeconds: Int = 0,
    val voicePace: VoicePacePreset = VoicePacePreset.NORMAL_130,
    val maxLimitSeconds: Int = 160, // Default 2:40 max (strictly under 3:00)
    val spacingStyle: NotepadSpacingStyle = NotepadSpacingStyle.WIDE_6,
    val headerStyle: PartHeaderStyle = PartHeaderStyle.SIMPLE_EN,
    val includeDurationInHeader: Boolean = false,
    val customCueWordsText: String = "",
    val parts: List<ScriptPartItem> = emptyList(),
    val isAiOptimizing: Boolean = false,
    val isAiOptimized: Boolean = false,
    val isSavingFile: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastCopiedPartNumber: Int? = null,
    val copiedAllSuccess: Boolean = false
) {
    val completedPartsCount: Int
        get() = parts.count { it.isDone }

    val formattedNotepadOutput: String
        get() = ScriptSplitterEngine.formatForNotepad(
            parts = parts,
            spacingStyle = spacingStyle,
            headerStyle = headerStyle,
            includeDurationInHeader = includeDurationInHeader
        )
}

class ScriptSplitterViewModel(application: Application) : AndroidViewModel(application) {

    private val geminiClient = GeminiDirectClient()

    private val _uiState = MutableStateFlow(ScriptSplitterUiState())
    val uiState: StateFlow<ScriptSplitterUiState> = _uiState.asStateFlow()

    private var cachedSentences: List<ScriptSentence> = emptyList()
    private var cachedAiReasons: Map<Int, String> = emptyMap()

    fun updateRawScript(text: String) {
        val pace = _uiState.value.voicePace
        val words = ScriptSplitterEngine.countWords(text)
        val estSec = ScriptSplitterEngine.estimateSeconds(text, words, pace.wpm).roundToInt()
        _uiState.update {
            it.copy(
                rawScript = text,
                totalWords = words,
                totalEstimatedSeconds = estSec,
                errorMessage = null,
                copiedAllSuccess = false
            )
        }
    }

    fun pasteFromClipboardAndSplit() {
        val clip = MediaSaver.readClipboard(getApplication())?.trim().orEmpty()
        if (clip.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "ক্লিপবোর্ডে কোনো স্ক্রিপ্ট পাওয়া যায়নি। আগে স্ক্রিপ্ট কপি করুন।")
            }
            return
        }
        updateRawScript(clip)
        splitScriptOffline()
    }

    fun clearAll() {
        cachedSentences = emptyList()
        cachedAiReasons = emptyMap()
        _uiState.update {
            it.copy(
                rawScript = "",
                totalWords = 0,
                totalEstimatedSeconds = 0,
                parts = emptyList(),
                isAiOptimized = false,
                statusMessage = null,
                errorMessage = null,
                lastCopiedPartNumber = null,
                copiedAllSuccess = false
            )
        }
    }

    fun selectVoicePace(pace: VoicePacePreset) {
        val state = _uiState.value
        val estSec = ScriptSplitterEngine.estimateSeconds(state.rawScript, state.totalWords, pace.wpm).roundToInt()
        _uiState.update {
            it.copy(
                voicePace = pace,
                totalEstimatedSeconds = estSec,
                copiedAllSuccess = false
            )
        }
        if (state.parts.isNotEmpty()) {
            splitScriptOffline(silent = true)
        }
    }

    fun selectMaxLimitSeconds(seconds: Int) {
        val safe = seconds.coerceIn(135, ScriptSplitterEngine.HARD_NEVER_THREE_MIN_SECONDS)
        _uiState.update {
            it.copy(
                maxLimitSeconds = safe,
                copiedAllSuccess = false
            )
        }
        if (_uiState.value.parts.isNotEmpty()) {
            splitScriptOffline(silent = true)
        }
    }

    fun selectSpacingStyle(style: NotepadSpacingStyle) {
        _uiState.update {
            it.copy(spacingStyle = style, copiedAllSuccess = false)
        }
    }

    fun selectHeaderStyle(style: PartHeaderStyle) {
        _uiState.update {
            it.copy(headerStyle = style, copiedAllSuccess = false)
        }
    }

    fun toggleIncludeDurationInHeader(include: Boolean) {
        _uiState.update {
            it.copy(includeDurationInHeader = include, copiedAllSuccess = false)
        }
    }

    fun updateCustomCueWords(text: String) {
        _uiState.update {
            it.copy(customCueWordsText = text, copiedAllSuccess = false)
        }
    }

    private fun parsedCustomCues(): List<String> {
        return _uiState.value.customCueWordsText
            .split(',', '،', '\n')
            .map { it.trim() }
            .filter { it.length >= 2 }
    }

    fun splitScriptOffline(silent: Boolean = false) {
        val state = _uiState.value
        if (state.rawScript.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "আগে আপনার সম্পূর্ণ বাংলা স্ক্রিপ্ট পেস্ট করুন।")
            }
            return
        }

        viewModelScope.launch {
            val (sentences, parts) = withContext(Dispatchers.Default) {
                val tokenized = ScriptSplitterEngine.tokenizeIntoSentences(state.rawScript)
                val split = ScriptSplitterEngine.splitScriptSmartly(
                    sentences = tokenized,
                    pace = state.voicePace,
                    targetSeconds = ScriptSplitterEngine.TARGET_SECONDS,
                    maxAllowedSeconds = state.maxLimitSeconds,
                    customCues = parsedCustomCues()
                )
                tokenized to split
            }
            cachedSentences = sentences
            cachedAiReasons = emptyMap()

            val totalSec = parts.sumOf { it.estimatedSeconds }
            val totalWords = parts.sumOf { it.wordCount }

            _uiState.update {
                it.copy(
                    parts = parts,
                    totalWords = totalWords,
                    totalEstimatedSeconds = totalSec,
                    isAiOptimized = false,
                    errorMessage = null,
                    lastCopiedPartNumber = null,
                    copiedAllSuccess = false,
                    statusMessage = if (silent) {
                        it.statusMessage
                    } else {
                        "মোট ${ScriptSplitterEngine.toBengaliDigits(parts.size)}টি স্মুথ পার্ট তৈরি হয়েছে • প্রতিটি পার্ট ট্রানজিশন শব্দ থেকে শুরু!"
                    }
                )
            }
        }
    }

    /**
     * Optional 1-tap Gemini AI Scene-Transition refinement:
     * Keeps 100% of original script text untouched, only optimizes cut sentence boundaries.
     */
    fun optimizeCutsWithAi() {
        val state = _uiState.value
        if (state.rawScript.isBlank()) {
            _uiState.update { it.copy(errorMessage = "আগে সম্পূর্ণ স্ক্রিপ্ট পেস্ট করুন।") }
            return
        }
        if (state.isAiOptimizing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAiOptimizing = true,
                    errorMessage = null,
                    statusMessage = "AI গল্পের দৃশ্য পরিবর্তন খুঁজে নিখুঁত কাট পয়েন্ট ঠিক করছে..."
                )
            }

            try {
                val sentences = withContext(Dispatchers.Default) {
                    if (cachedSentences.isNotEmpty() && state.parts.isNotEmpty()) {
                        cachedSentences
                    } else {
                        ScriptSplitterEngine.tokenizeIntoSentences(state.rawScript)
                    }
                }
                cachedSentences = sentences

                if (sentences.size < 4) {
                    val offlineParts = ScriptSplitterEngine.splitScriptSmartly(
                        sentences = sentences,
                        pace = state.voicePace,
                        maxAllowedSeconds = state.maxLimitSeconds,
                        customCues = parsedCustomCues()
                    )
                    _uiState.update {
                        it.copy(
                            parts = offlineParts,
                            isAiOptimizing = false,
                            statusMessage = "স্ক্রিপ্টটি ছোট হওয়ায় ১টি পার্টেই রাখা হয়েছে।"
                        )
                    }
                    return@launch
                }

                val aiCuts = geminiClient.suggestBengaliScriptCutIndices(
                    sentences = sentences,
                    pace = state.voicePace,
                    maxAllowedSeconds = state.maxLimitSeconds
                )

                val doneSet = state.parts.filter { it.isDone }.map { it.partNumber }.toSet()
                val aiParts = withContext(Dispatchers.Default) {
                    ScriptSplitterEngine.applyValidatedAiCuts(
                        sentences = sentences,
                        aiCuts = aiCuts,
                        pace = state.voicePace,
                        maxAllowedSeconds = state.maxLimitSeconds,
                        customCues = parsedCustomCues(),
                        donePartNumbers = doneSet
                    )
                }

                cachedAiReasons = aiCuts.associate { it.startSentenceIndex to it.reasonBn }
                val totalSec = aiParts.sumOf { it.estimatedSeconds }
                val totalWords = aiParts.sumOf { it.wordCount }

                _uiState.update {
                    it.copy(
                        parts = aiParts,
                        totalWords = totalWords,
                        totalEstimatedSeconds = totalSec,
                        isAiOptimizing = false,
                        isAiOptimized = true,
                        copiedAllSuccess = false,
                        statusMessage = "AI সিন-কাট সম্পন্ন! ${ScriptSplitterEngine.toBengaliDigits(aiParts.size)}টি পার্ট গল্পের সেরা দৃশ্য পরিবর্তনে ভাগ হয়েছে।"
                    )
                }
            } catch (t: Throwable) {
                // Gracefully ensure offline split is still ready so the user is never blocked
                if (_uiState.value.parts.isEmpty()) {
                    splitScriptOffline(silent = true)
                }
                _uiState.update {
                    it.copy(
                        isAiOptimizing = false,
                        errorMessage = t.message ?: "AI সিন-কাট করা যায়নি। অফলাইন স্মার্ট স্প্লিট তৈরি আছে।"
                    )
                }
            }
        }
    }

    /**
     * Moves 1 sentence across the boundary BEFORE [partNumber] (partNumber >= 2):
     * - delta = -1 -> pulls 1 sentence from previous part down into this part (starts earlier)
     * - delta = +1 -> pushes 1 sentence from this part up into previous part (starts later)
     */
    fun nudgePartStartBoundary(partNumber: Int, deltaSentences: Int) {
        val state = _uiState.value
        val parts = state.parts
        if (partNumber < 2 || partNumber > parts.size || cachedSentences.isEmpty()) return

        val idx = partNumber - 1
        val prevPart = parts[idx - 1]
        val currPart = parts[idx]

        val newCut = currPart.startSentenceIndex + deltaSentences
        val minAllowed = prevPart.startSentenceIndex + 1
        val maxAllowed = currPart.endSentenceIndexExclusive - 1
        if (newCut !in minAllowed..maxAllowed) return

        val updatedStarts = parts.mapIndexed { i, p ->
            if (i == idx) newCut else p.startSentenceIndex
        }
        val doneSet = parts.filter { it.isDone }.map { it.partNumber }.toSet()

        val rebuilt = ScriptSplitterEngine.buildPartsFromCutIndices(
            sentences = cachedSentences,
            cutStartIndices = updatedStarts,
            pace = state.voicePace,
            customCues = parsedCustomCues(),
            aiReasons = cachedAiReasons,
            donePartNumbers = doneSet
        )
        _uiState.update {
            it.copy(
                parts = rebuilt,
                copiedAllSuccess = false,
                statusMessage = "Part $partNumber-এর শুরু ১ বাক্য অ্যাডজাস্ট করা হয়েছে।"
            )
        }
    }

    fun togglePartDone(partNumber: Int) {
        _uiState.update { state ->
            state.copy(
                parts = state.parts.map { part ->
                    if (part.partNumber == partNumber) part.copy(isDone = !part.isDone) else part
                }
            )
        }
    }

    fun copySinglePart(part: ScriptPartItem) {
        MediaSaver.copyToClipboard(
            context = getApplication(),
            label = "Part ${part.partNumber}",
            text = part.text
        )
        _uiState.update {
            it.copy(
                lastCopiedPartNumber = part.partNumber,
                statusMessage = "Part ${part.partNumber} (${ScriptSplitterEngine.formatDurationMmSs(part.estimatedSeconds)}) কপি হয়েছে — সরাসরি AI Studio-তে পেস্ট করুন।"
            )
        }
    }

    fun copyAllForNotepad() {
        val state = _uiState.value
        if (state.parts.isEmpty()) return
        val fullFormatted = state.formattedNotepadOutput
        MediaSaver.copyToClipboard(
            context = getApplication(),
            label = "সম্পূর্ণ নোটপ্যাড স্ক্রিপ্ট (${state.parts.size} পার্ট)",
            text = fullFormatted
        )
        _uiState.update {
            it.copy(
                copiedAllSuccess = true,
                statusMessage = "সম্পূর্ণ ${ScriptSplitterEngine.toBengaliDigits(state.parts.size)}টি পার্ট পর্যাপ্ত ফাঁকা লাইনসহ কপি হয়েছে! এখন আপনার Notepad-এ Paste করুন।"
            )
        }
    }

    fun shareAllForNotepad() {
        val state = _uiState.value
        if (state.parts.isEmpty()) return
        MediaSaver.shareText(
            context = getApplication(),
            title = "Unique DL Script Parts (${state.parts.size} Parts)",
            content = state.formattedNotepadOutput
        )
    }

    fun saveTxtToDownloads() {
        val state = _uiState.value
        if (state.parts.isEmpty() || state.isSavingFile) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingFile = true, errorMessage = null) }
            val stamp = SimpleDateFormat("ddMMM_HHmm", Locale.US).format(Date())
            val fileName = "Script_Parts_${state.parts.size}p_$stamp.txt"
            val uri = MediaSaver.saveTextFileToDownloads(
                context = getApplication(),
                displayName = fileName,
                content = state.formattedNotepadOutput
            )
            if (uri != null) {
                _uiState.update {
                    it.copy(
                        isSavingFile = false,
                        statusMessage = "Downloads/UniqueDL/$fileName ফাইল হিসেবে সেভ হয়েছে!"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSavingFile = false,
                        errorMessage = "টেক্সট ফাইল সেভ করা যায়নি। Copy All ব্যবহার করুন।"
                    )
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
