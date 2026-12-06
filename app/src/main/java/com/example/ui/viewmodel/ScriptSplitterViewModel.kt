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

data class ScriptSplitterUiState(
    val rawScript: String = "",
    val totalWords: Int = 0,
    val totalEstimatedSeconds: Int = 0,
    val voicePace: VoicePacePreset = VoicePacePreset.NORMAL_190,
    val targetWordsPerPart: Int = ScriptSplitterEngine.DEFAULT_TARGET_WORDS, // 400 words ≈ 2:06 (calibrated to 411w = 2:10)
    val maxAllowedWords: Int = ScriptSplitterEngine.DEFAULT_MAX_WORDS,       // 505 words ≈ 2:39 (strictly under 2:40 / never 3:00)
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

    val maxAllowedSecondsDisplay: Int
        get() = ScriptSplitterEngine.estimateSecondsFromWords(maxAllowedWords, voicePace)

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
        val estSec = ScriptSplitterEngine.estimateSecondsFromWords(words, pace)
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
        val estSec = ScriptSplitterEngine.estimateSecondsFromWords(state.totalWords, pace)
        // Adjust default target & max words smoothly to match selected WPM (~2:06 target, ~2:39 max)
        val syncedTarget = ScriptSplitterEngine.wordsForSeconds(126, pace)
        val syncedMax = ScriptSplitterEngine.wordsForSeconds(159, pace)
        _uiState.update {
            it.copy(
                voicePace = pace,
                targetWordsPerPart = syncedTarget,
                maxAllowedWords = syncedMax,
                totalEstimatedSeconds = estSec,
                copiedAllSuccess = false
            )
        }
        if (state.parts.isNotEmpty()) {
            splitScriptOffline(silent = true)
        }
    }

    fun selectTargetWords(words: Int) {
        val safeTarget = words.coerceIn(300, 460)
        val currentMax = _uiState.value.maxAllowedWords
        val adjustedMax = currentMax.coerceAtLeast(safeTarget + 55)
        _uiState.update {
            it.copy(
                targetWordsPerPart = safeTarget,
                maxAllowedWords = adjustedMax,
                copiedAllSuccess = false
            )
        }
        if (_uiState.value.parts.isNotEmpty()) {
            splitScriptOffline(silent = true)
        }
    }

    fun selectMaxAllowedWords(words: Int) {
        val safeMax = words.coerceIn(380, 540)
        val safeTarget = _uiState.value.targetWordsPerPart.coerceAtMost(safeMax - 40)
        _uiState.update {
            it.copy(
                targetWordsPerPart = safeTarget,
                maxAllowedWords = safeMax,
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
                val split = ScriptSplitterEngine.splitScriptByWordCount(
                    sentences = tokenized,
                    pace = state.voicePace,
                    targetWords = state.targetWordsPerPart,
                    maxAllowedWords = state.maxAllowedWords,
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
                        "মোট $totalWords শব্দ → ${ScriptSplitterEngine.toBengaliDigits(parts.size)}টি পার্ট (~${state.targetWordsPerPart} শব্দ/পার্ট • সর্বোচ্চ ${state.maxAllowedWords} শব্দ)"
                    }
                )
            }
        }
    }

    /**
     * Optional 1-tap Gemini AI Scene-Transition refinement:
     * Keeps 100% of original script text untouched, only optimizes cut sentence boundaries
     * using exact word-count targets calibrated to 411 words ≈ 2:10.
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
                    statusMessage = "AI গল্পের দৃশ্য পরিবর্তন খুঁজে ~${state.targetWordsPerPart} শব্দের নিখুঁত কাট পয়েন্ট ঠিক করছে..."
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

                val totalWords = sentences.sumOf { it.wordCount }
                if (totalWords <= state.maxAllowedWords || sentences.size < 4) {
                    val offlineParts = ScriptSplitterEngine.splitScriptByWordCount(
                        sentences = sentences,
                        pace = state.voicePace,
                        targetWords = state.targetWordsPerPart,
                        maxAllowedWords = state.maxAllowedWords,
                        customCues = parsedCustomCues()
                    )
                    _uiState.update {
                        it.copy(
                            parts = offlineParts,
                            totalWords = totalWords,
                            totalEstimatedSeconds = offlineParts.sumOf { p -> p.estimatedSeconds },
                            isAiOptimizing = false,
                            statusMessage = "মোট $totalWords শব্দ (~${ScriptSplitterEngine.formatDurationMmSs(offlineParts.sumOf { p -> p.estimatedSeconds })}) হওয়ায় এটি ১টি পার্টেই সম্পূর্ণ ফিট হয়েছে।"
                        )
                    }
                    return@launch
                }

                val aiCuts = geminiClient.suggestBengaliScriptCutIndices(
                    sentences = sentences,
                    pace = state.voicePace,
                    targetWords = state.targetWordsPerPart,
                    maxAllowedWords = state.maxAllowedWords
                )

                val doneSet = state.parts.filter { it.isDone }.map { it.partNumber }.toSet()
                val aiParts = withContext(Dispatchers.Default) {
                    ScriptSplitterEngine.applyValidatedAiCuts(
                        sentences = sentences,
                        aiCuts = aiCuts,
                        pace = state.voicePace,
                        targetWords = state.targetWordsPerPart,
                        maxAllowedWords = state.maxAllowedWords,
                        customCues = parsedCustomCues(),
                        donePartNumbers = doneSet
                    )
                }

                cachedAiReasons = aiCuts.associate { it.startSentenceIndex to it.reasonBn }
                val totalSec = aiParts.sumOf { it.estimatedSeconds }

                _uiState.update {
                    it.copy(
                        parts = aiParts,
                        totalWords = totalWords,
                        totalEstimatedSeconds = totalSec,
                        isAiOptimizing = false,
                        isAiOptimized = true,
                        copiedAllSuccess = false,
                        statusMessage = "AI সিন-কাট সম্পন্ন! $totalWords শব্দ → ${ScriptSplitterEngine.toBengaliDigits(aiParts.size)}টি স্মুথ পার্ট।"
                    )
                }
            } catch (t: Throwable) {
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
                statusMessage = "Part ${part.partNumber} (${part.wordCount} শব্দ • ~${ScriptSplitterEngine.formatDurationMmSs(part.estimatedSeconds)}) কপি হয়েছে।"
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
                statusMessage = "সম্পূর্ণ ${ScriptSplitterEngine.toBengaliDigits(state.parts.size)}টি পার্ট পর্যাপ্ত ফাঁকা লাইনসহ কপি হয়েছে! এখন Notepad-এ Paste করুন।"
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
