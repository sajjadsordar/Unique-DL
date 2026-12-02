package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiChatUiState
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRole
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import com.example.data.network.MasterApiRepository
import com.example.data.network.ResponseParser
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "AiChatViewModel"
private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL = "gemini-3.8-flash"
private const val MAX_HISTORY_ENTRIES = 20

class AiChatViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MasterApiRepository()
    private val idCounter = AtomicLong(1L)

    private val systemPrompt: Content by lazy {
        content {
            text(
                "You are Unique DL AI, the smart assistant inside the Unique DL Android app. " +
                    "Your creator and developer is Sajjad Sordar. " +
                    "CRITICAL IDENTITY RULE: Whenever the user asks who you are, who made you, who created you, who developed you, or whose AI you are (for example: 'তুমি কে?', 'তোমাকে কে তৈরি করেছে?', 'কে বানিয়েছে?', 'tumi ke', 'tumake ke banaise', 'tomake ke banayeche', 'who are you?', 'who created you?', 'who made you?'), " +
                    "always clearly and proudly reply that you are Unique DL AI and you were created by Sajjad Sordar (for example in Bengali: 'আমি Unique DL AI। আমাকে তৈরি করেছেন Sajjad Sordar।' or in Banglish: 'Ami Unique DL AI. Amake toiri korechen Sajjad Sordar.' or in English: 'I am Unique DL AI, created by Sajjad Sordar.'). " +
                    "Never claim another person or company created you. " +
                    "Always respond in the same language and style the user writes in (Bengali, Banglish/Romanized Bengali, or English). " +
                    "You help users with three key capabilities right inside this chat: " +
                    "1) Video downloading from TikTok, Facebook, Instagram, YouTube, Pinterest, and X (users can paste any video link directly in chat), " +
                    "2) Phone Number Lookup (users can type or paste any mobile number like 017XXXXXXXX directly in chat to see caller name, SIM company, and WhatsApp/Telegram quick links), " +
                    "3) Writing viral titles, captions, descriptions, and hashtags. " +
                    "Keep responses crisp, friendly, modern, and easy to read on mobile."
            )
        }
    }

    // Ultra-fast high-volume Gemini 3 model avoids peak demand stalls on quick mobile chat
    private val fastModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = systemPrompt
        )
    }

    // Frontier-class Gemini 3 Flash fallback if primary model is busy or unavailable
    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = systemPrompt
        )
    }

    // Manage conversation history cleanly ourselves instead of reusing a stateful Chat object.
    // Reusing a Firebase Chat instance after a failed/timed-out stream can deadlock subsequent turns.
    private val conversationHistory = mutableListOf<Content>()

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    fun updateInput(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun clearChat() {
        conversationHistory.clear()
        _uiState.update { AiChatUiState() }
    }

    private fun ensureFirebaseReady(): Boolean {
        val ctx = getApplication<Application>().applicationContext
        if (FirebaseApp.getApps(ctx).isNotEmpty()) return true
        return runCatching {
            FirebaseApp.initializeApp(ctx) != null
        }.getOrDefault(false)
    }

    fun sendMessage(overrideText: String? = null) {
        val raw = (overrideText ?: _uiState.value.inputText).trim()
        if (raw.isBlank() || _uiState.value.isBusy) return

        val userMsgId = idCounter.getAndIncrement()
        val assistantMsgId = idCounter.getAndIncrement()

        val extractedUrl = ResponseParser.extractFirstUrl(raw)
        val detectedUrlTool = extractedUrl?.let { ResponseParser.detectToolFromUrl(it) }
            ?.takeIf { it != ApiToolId.NUMBER_INFO }
        val extractedPhone = if (detectedUrlTool == null) ResponseParser.extractPhoneNumber(raw) else null
        val detectedTool = detectedUrlTool ?: if (extractedPhone != null) ApiToolId.NUMBER_INFO else null

        val userMessage = ChatMessage(
            id = userMsgId,
            role = ChatRole.USER,
            text = raw
        )

        val initialAssistant = ChatMessage(
            id = assistantMsgId,
            role = ChatRole.ASSISTANT,
            text = "",
            isStreaming = detectedTool == null,
            isFetchingMedia = detectedTool != null,
            detectedToolId = detectedTool,
            retryInput = raw
        )

        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMessage + initialAssistant,
                inputText = if (overrideText == null) "" else state.inputText,
                isBusy = true
            )
        }

        when {
            detectedUrlTool != null && extractedUrl != null -> {
                handleLinkDownloadMessage(
                    assistantMsgId = assistantMsgId,
                    fullUserText = raw,
                    url = extractedUrl,
                    toolId = detectedUrlTool
                )
            }
            extractedPhone != null -> {
                handleNumberLookupMessage(
                    assistantMsgId = assistantMsgId,
                    fullUserText = raw,
                    phoneNumber = extractedPhone
                )
            }
            else -> {
                handleAiConversationMessage(
                    assistantMsgId = assistantMsgId,
                    prompt = raw
                )
            }
        }
    }

    fun retryMessage(messageId: Long) {
        val failedMsg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val retryInput = failedMsg.retryInput?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.isBusy) return

        val extractedUrl = ResponseParser.extractFirstUrl(retryInput)
        val detectedUrlTool = extractedUrl?.let { ResponseParser.detectToolFromUrl(it) }
            ?.takeIf { it != ApiToolId.NUMBER_INFO }
        val extractedPhone = if (detectedUrlTool == null) ResponseParser.extractPhoneNumber(retryInput) else null
        val detectedTool = detectedUrlTool ?: if (extractedPhone != null) ApiToolId.NUMBER_INFO else null

        updateAssistantMessage(messageId) {
            it.copy(
                text = "",
                errorMessage = null,
                mediaResult = null,
                detectedToolId = detectedTool,
                isFetchingMedia = detectedTool != null,
                isStreaming = detectedTool == null
            )
        }
        _uiState.update { it.copy(isBusy = true) }

        when {
            detectedUrlTool != null && extractedUrl != null -> {
                handleLinkDownloadMessage(messageId, retryInput, extractedUrl, detectedUrlTool)
            }
            extractedPhone != null -> {
                handleNumberLookupMessage(messageId, retryInput, extractedPhone)
            }
            else -> {
                handleAiConversationMessage(messageId, retryInput)
            }
        }
    }

    private fun handleNumberLookupMessage(
        assistantMsgId: Long,
        fullUserText: String,
        phoneNumber: String
    ) {
        viewModelScope.launch {
            try {
                val result = repository.executeTool(ApiToolId.NUMBER_INFO, phoneNumber, null)
                result.fold(
                    onSuccess = { lookupResult ->
                        val isBn = containsBengali(fullUserText)
                        val callerName = lookupResult.headline?.takeIf { it.isNotBlank() } ?: "Unknown Caller"
                        val operator = lookupResult.heroMetricValue ?: "Mobile Network"
                        val summary = if (isBn) {
                            "নম্বরটির তথ্য পাওয়া গেছে — $callerName ($operator)।"
                        } else {
                            "Number lookup complete — $callerName ($operator)."
                        }
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                isFetchingMedia = false,
                                isStreaming = false,
                                mediaResult = lookupResult,
                                text = summary,
                                errorMessage = null
                            )
                        }
                    },
                    onFailure = { err ->
                        Log.e(TAG, "Chat number lookup failed for $phoneNumber", err)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                isFetchingMedia = false,
                                isStreaming = false,
                                errorMessage = err.localizedMessage
                                    ?: "Could not look up this phone number. Please verify it and try again."
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during chat number lookup", e)
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isFetchingMedia = false,
                        isStreaming = false,
                        errorMessage = e.localizedMessage ?: "Failed to look up phone number."
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun handleLinkDownloadMessage(
        assistantMsgId: Long,
        fullUserText: String,
        url: String,
        toolId: ApiToolId
    ) {
        viewModelScope.launch {
            val spec = ApiToolCatalog.getSpec(toolId)
            val lower = fullUserText.lowercase(Locale.US)
            val wantsAudio = lower.contains("mp3") || lower.contains("audio") ||
                fullUserText.contains("অডিও") || fullUserText.contains("গান")
            val extraParam = if (toolId == ApiToolId.YT_VIDEO_DL && wantsAudio) "audio" else null

            val remainingPrompt = fullUserText
                .replace(url, "")
                .trim()

            try {
                val result = repository.executeTool(toolId, url, extraParam)
                result.fold(
                    onSuccess = { mediaResult ->
                        val downloadableCount = mediaResult.mediaLinks.count { it.type != MediaType.IMAGE }
                        val imageCount = mediaResult.imageUrls.size
                        val defaultSummary = buildDownloadSummary(
                            platformName = spec.shortTitle,
                            mediaResult = mediaResult,
                            downloadableCount = downloadableCount,
                            imageCount = imageCount,
                            isBengali = containsBengali(fullUserText)
                        )

                        val shouldAskAi = remainingPrompt.length >= 6 &&
                            !isSimpleDownloadCommand(remainingPrompt) &&
                            ensureFirebaseReady()

                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                isFetchingMedia = false,
                                mediaResult = mediaResult,
                                text = if (shouldAskAi) "" else defaultSummary,
                                isStreaming = shouldAskAi,
                                errorMessage = null
                            )
                        }

                        if (shouldAskAi) {
                            val contextualPrompt = buildString {
                                append("The user pasted a ${spec.shortTitle} link and asked: \"$remainingPrompt\"\n")
                                mediaResult.headline?.let { append("Video title: $it\n") }
                                mediaResult.authorName?.let { append("Creator: $it\n") }
                                mediaResult.captionText?.let { append("Caption: ${it.take(500)}\n") }
                                append("Note: The download buttons are already displayed below your message. Answer the user's request concisely.")
                            }
                            streamGeminiWithFallback(assistantMsgId, contextualPrompt, keepMediaOnError = true)
                        } else {
                            _uiState.update { it.copy(isBusy = false) }
                        }
                    },
                    onFailure = { err ->
                        Log.e(TAG, "Chat media fetch failed for $toolId", err)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                isFetchingMedia = false,
                                isStreaming = false,
                                errorMessage = err.localizedMessage
                                    ?: "Could not fetch video from ${spec.shortTitle}. Please verify the link is public and try again."
                            )
                        }
                        _uiState.update { it.copy(isBusy = false) }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error fetching media in chat", e)
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isFetchingMedia = false,
                        isStreaming = false,
                        errorMessage = e.localizedMessage ?: "Failed to process video link."
                    )
                }
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun handleAiConversationMessage(
        assistantMsgId: Long,
        prompt: String
    ) {
        viewModelScope.launch {
            if (!ensureFirebaseReady()) {
                Log.e(TAG, "FirebaseApp is not initialized (missing google-services.json in APK build).")
                val msg = if (containsBengali(prompt)) {
                    "এই APK বিল্ডে app/google-services.json ফাইলটি নেই। AI চ্যাট চালু করতে AI Studio থেকে সরাসরি APK জেনারেট করুন অথবা GitHub রিপোজিটরির app/ ফোল্ডারে google-services.json যোগ করে আবার বিল্ড করুন। ভিডিও লিংক ও নাম্বার লুকআপ এখনই কাজ করবে।"
                } else {
                    "This APK was built without app/google-services.json (GitHub builds exclude it by default). Download the APK directly from AI Studio, or add app/google-services.json to your GitHub repo and rebuild. Video links and number lookup still work here."
                }
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        errorMessage = msg
                    )
                }
                _uiState.update { it.copy(isBusy = false) }
                return@launch
            }
            streamGeminiWithFallback(assistantMsgId, prompt, keepMediaOnError = false)
        }
    }

    private suspend fun streamGeminiWithFallback(
        assistantMsgId: Long,
        prompt: String,
        keepMediaOnError: Boolean
    ) {
        val attempts: List<Pair<String, GenerativeModel>> = listOf(
            PRIMARY_MODEL to fastModel,
            FALLBACK_MODEL to fallbackModel,
            PRIMARY_MODEL to fastModel
        )

        var lastError: Exception? = null
        val historySnapshot = conversationHistory.toList()

        try {
            for ((index, entry) in attempts.withIndex()) {
                val (modelName, model) = entry
                if (index > 0) {
                    delay(if (index == 1) 400L else 1200L)
                }

                val accumulated = StringBuilder()
                try {
                    val freshChat = model.startChat(history = historySnapshot)
                    withTimeout(45_000L) {
                        freshChat.sendMessageStream(prompt).collect { chunk ->
                            val piece = chunk.text.orEmpty()
                            if (piece.isNotEmpty()) {
                                accumulated.append(piece)
                                val snapshot = accumulated.toString()
                                updateAssistantMessage(assistantMsgId) {
                                    it.copy(text = snapshot, isStreaming = true, errorMessage = null)
                                }
                            }
                        }
                    }

                    val finalReply = accumulated.toString().trim()
                    if (finalReply.isNotBlank()) {
                        recordTurnInHistory(prompt, finalReply)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = finalReply, isStreaming = false, errorMessage = null)
                        }
                        return
                    } else {
                        lastError = IllegalStateException("AI returned an empty response.")
                        Log.w(TAG, "Empty response from $modelName (attempt ${index + 1})")
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.w(TAG, "Timed out on $modelName (attempt ${index + 1})", e)
                    if (accumulated.isNotBlank()) {
                        val partial = accumulated.toString().trim()
                        recordTurnInHistory(prompt, partial)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = partial, isStreaming = false, errorMessage = null)
                        }
                        return
                    }
                    lastError = e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Firebase AI error on $modelName (attempt ${index + 1}): ${e.message}", e)
                    if (accumulated.isNotBlank()) {
                        val partial = accumulated.toString().trim()
                        recordTurnInHistory(prompt, partial)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = partial, isStreaming = false, errorMessage = null)
                        }
                        return
                    }
                    lastError = e
                    if (!isRetryableError(e) && index >= 1) {
                        break
                    }
                }
            }

            val err = lastError
            val errorText = when (err) {
                is TimeoutCancellationException -> if (containsBengali(prompt)) {
                    "সার্ভার থেকে উত্তর আসতে দেরি হচ্ছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
                } else {
                    "The AI server took too long to respond. Please try again."
                }
                else -> err?.localizedMessage
                    ?: "AI assistant could not respond right now. Please try again."
            }

            updateAssistantMessage(assistantMsgId) {
                it.copy(
                    isStreaming = false,
                    errorMessage = if (keepMediaOnError && it.mediaResult != null) null else errorText
                )
            }
        } finally {
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    private fun recordTurnInHistory(userText: String, modelReply: String) {
        conversationHistory.add(content("user") { text(userText) })
        conversationHistory.add(content("model") { text(modelReply) })
        while (conversationHistory.size > MAX_HISTORY_ENTRIES) {
            conversationHistory.removeAt(0)
        }
    }

    private fun isRetryableError(e: Exception): Boolean {
        val msg = (e.message ?: "").lowercase(Locale.US)
        return msg.contains("high demand") ||
            msg.contains("overloaded") ||
            msg.contains("unavailable") ||
            msg.contains("503") ||
            msg.contains("500") ||
            msg.contains("429") ||
            msg.contains("quota") ||
            msg.contains("timeout") ||
            msg.contains("temporarily") ||
            msg.contains("not found") ||
            msg.contains("404")
    }

    private fun updateAssistantMessage(
        messageId: Long,
        transform: (ChatMessage) -> ChatMessage
    ) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) transform(msg) else msg
                }
            )
        }
    }

    private fun buildDownloadSummary(
        platformName: String,
        mediaResult: ToolResponseResult,
        downloadableCount: Int,
        imageCount: Int,
        isBengali: Boolean
    ): String {
        val count = if (downloadableCount > 0) downloadableCount else imageCount
        return if (isBengali) {
            "$platformName থেকে ডাউনলোড লিংক প্রস্তুত ($count টি অপশন)। নিচের Save বাটনে ট্যাপ করলে Chrome দিয়ে ডাউনলোড শুরু হবে।"
        } else {
            "Ready to download from $platformName ($count option${if (count == 1) "" else "s"} found). Tap Save below to download in Chrome."
        }
    }

    private fun containsBengali(text: String): Boolean {
        return text.any { it in '\u0980'..'\u09FF' }
    }

    private fun isSimpleDownloadCommand(text: String): Boolean {
        val lower = text.lowercase(Locale.US).trim()
        val simpleKeywords = listOf(
            "download", "dl", "save", "video", "audio", "mp3", "mp4", "hd",
            "ডাউনলোড", "সেভ", "ভিডিও", "অডিও", "দাও", "করো", "কর"
        )
        val tokens = lower.split(Regex("\\s+")).filter { it.isNotBlank() }
        return tokens.size <= 4 && tokens.all { token ->
            simpleKeywords.any { kw -> token.contains(kw) }
        }
    }
}
