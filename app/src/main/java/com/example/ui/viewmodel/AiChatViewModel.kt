package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiChatUiState
import com.example.data.model.ApiServerCatalog
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRole
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import com.example.data.network.GeminiDirectClient
import com.example.data.network.GeminiHttpException
import com.example.data.network.GeminiTurn
import com.example.data.network.MasterApiRepository
import com.example.data.network.ResponseParser
import com.example.data.prefs.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "AiChatViewModel"
private const val PRIMARY_MODEL = "gemini-3.8-flash"
private const val FALLBACK_MODEL_1 = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_2 = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_ENTRIES = 20

private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "not found"
)

class AiChatViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = AppPreferences(application.applicationContext)
    private val repository = MasterApiRepository()
    private val geminiClient = GeminiDirectClient()
    private val idCounter = AtomicLong(1L)
    private var selectedServers: Map<ApiToolId, String> = emptyMap()

    private val systemPrompt: String =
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

    private val conversationHistory = mutableListOf<GeminiTurn>()

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.autoCaptionInChat.collect { enabled ->
                _uiState.update { it.copy(autoCaptionEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            preferences.selectedServers.collect { servers ->
                selectedServers = servers
            }
        }
    }

    fun updateInput(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun toggleAutoCaption() {
        val next = !_uiState.value.autoCaptionEnabled
        _uiState.update { it.copy(autoCaptionEnabled = next) }
        viewModelScope.launch {
            preferences.setAutoCaptionInChat(next)
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        val keepAutoCaption = _uiState.value.autoCaptionEnabled
        _uiState.update { AiChatUiState(autoCaptionEnabled = keepAutoCaption) }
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

    fun generateVideoCaptionAction(messageId: Long, actionStyle: String) {
        if (_uiState.value.isBusy) return
        val sourceMessage = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val media = sourceMessage.mediaResult ?: return
        val platformName = sourceMessage.detectedToolId?.let { ApiToolCatalog.getSpec(it).shortTitle } ?: "Video"
        val metadataContext = sourceMessage.captionContext ?: buildVideoMetadataContext(platformName, media)

        val (userLabel, instruction) = when (actionStyle) {
            "bangla_caption" -> "এই ভিডিওর জন্য বাংলা ক্যাপশন দাও" to
                "Write 3 engaging, natural Bengali (বাংলা) captions for this $platformName video, ready to copy-paste. Keep them catchy and concise with relevant emojis."
            "viral_hashtags" -> "ভাইরাল হ্যাশট্যাগ দাও" to
                "Generate 12 high-reach, relevant hashtags (mix of Bangla/Banglish & English trending tags) for this $platformName video, grouped cleanly so the user can copy them in one tap."
            "short_title" -> "শর্ট টাইটেল দাও" to
                "Suggest 4 catchy, scroll-stopping short video titles (2 in Bengali, 2 in English) for this $platformName video."
            else -> "English Caption" to
                "Write 3 crisp, modern English captions with 5 matching hashtags for this $platformName video."
        }

        val userMsgId = idCounter.getAndIncrement()
        val assistantMsgId = idCounter.getAndIncrement()

        val fullPrompt = buildString {
            append(instruction)
            append("\n\nVideo Details:\n")
            append(metadataContext)
        }

        _uiState.update { state ->
            state.copy(
                messages = state.messages + ChatMessage(
                    id = userMsgId,
                    role = ChatRole.USER,
                    text = userLabel
                ) + ChatMessage(
                    id = assistantMsgId,
                    role = ChatRole.ASSISTANT,
                    text = "",
                    isStreaming = true,
                    retryInput = fullPrompt
                ),
                isBusy = true
            )
        }

        handleAiConversationMessage(assistantMsgId, fullPrompt)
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

            val selectedServerId = selectedServers[toolId] ?: ApiServerCatalog.AUTO_SERVER_ID

            try {
                val result = repository.executeTool(toolId, url, extraParam, selectedServerId)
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
                        val metadataContext = buildVideoMetadataContext(spec.shortTitle, mediaResult)

                        val hasCustomQuestion = remainingPrompt.length >= 6 &&
                            !isSimpleDownloadCommand(remainingPrompt)
                        val hasRichMetadata = !mediaResult.headline.isNullOrBlank() ||
                            !mediaResult.captionText.isNullOrBlank() ||
                            !mediaResult.authorName.isNullOrBlank()
                        val shouldAutoCaption = !hasCustomQuestion &&
                            _uiState.value.autoCaptionEnabled &&
                            hasRichMetadata
                        val shouldAskAi = (hasCustomQuestion || shouldAutoCaption) &&
                            geminiClient.hasValidApiKey()

                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                isFetchingMedia = false,
                                mediaResult = mediaResult,
                                captionContext = metadataContext,
                                text = if (shouldAskAi) "" else defaultSummary,
                                isStreaming = shouldAskAi,
                                errorMessage = null
                            )
                        }

                        if (shouldAskAi) {
                            val contextualPrompt = if (hasCustomQuestion) {
                                buildString {
                                    append("The user pasted a ${spec.shortTitle} link and asked: \"$remainingPrompt\"\n")
                                    append(metadataContext)
                                    append("\nNote: The inline video player & download buttons are already displayed below your message. Answer the user's request concisely.")
                                }
                            } else {
                                buildString {
                                    append("The user pasted a ${spec.shortTitle} video link and Auto-Caption is ON.\n")
                                    append(metadataContext)
                                    append(
                                        "\nThe video preview & Save buttons are already shown right below your reply. " +
                                            "Write a super clean, ready-to-post caption suggestion based on this video:\n" +
                                            "1) 1 catchy Bengali (বাংলা) caption\n" +
                                            "2) 1 crisp English caption\n" +
                                            "3) 6 relevant viral hashtags on one line.\n" +
                                            "Keep the whole response short, clean, and directly copyable (no filler intro)."
                                    )
                                }
                            }
                            streamGeminiWithFallback(
                                assistantMsgId = assistantMsgId,
                                prompt = contextualPrompt,
                                keepMediaOnError = true,
                                fallbackTextOnError = defaultSummary
                            )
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
            if (!geminiClient.hasValidApiKey()) {
                Log.e(TAG, "GEMINI_API_KEY is missing or placeholder in BuildConfig.")
                val msg = if (containsBengali(prompt)) {
                    "এই বিল্ডে GEMINI_API_KEY সেট করা নেই। AI Studio-এর Secrets প্যানেলে (এবং GitHub-এ বিল্ড করলে Repo Settings → Secrets → Actions-এ) GEMINI_API_KEY যোগ করে নতুন APK বিল্ড করুন। ভিডিও ডাউনলোড ও নাম্বার লুকআপ এখনই কাজ করবে।"
                } else {
                    "GEMINI_API_KEY is not configured in this build. Add GEMINI_API_KEY in the AI Studio Secrets panel (and in GitHub Repo Settings → Secrets → Actions for GitHub APK builds), then rebuild."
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
        keepMediaOnError: Boolean,
        fallbackTextOnError: String? = null
    ) {
        val attempts = mutableListOf<Triple<String, String?, Long>>(
            Triple(PRIMARY_MODEL, "LOW", PRIMARY_TIMEOUT_MS),
            Triple(PRIMARY_MODEL, null, PRIMARY_TIMEOUT_MS),
            Triple(FALLBACK_MODEL_1, "LOW", FALLBACK_TIMEOUT_MS),
            Triple(FALLBACK_MODEL_2, "MINIMAL", FALLBACK_TIMEOUT_MS)
        )

        var lastError: Exception? = null
        var discoveredFallbackAdded = false
        val historySnapshot = conversationHistory.toList()

        try {
            var index = 0
            while (index < attempts.size) {
                val (modelName, thinkingLevel, timeoutMs) = attempts[index]
                index++
                val accumulated = StringBuilder()
                try {
                    withTimeout(timeoutMs) {
                        geminiClient.streamGenerateContent(
                            modelName = modelName,
                            systemInstruction = systemPrompt,
                            history = historySnapshot,
                            prompt = prompt,
                            thinkingLevel = thinkingLevel
                        ).collect { piece ->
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
                        Log.w(TAG, "Empty response from $modelName (attempt $index)")
                    }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Timed out on $modelName after ${timeoutMs}ms (attempt $index)", e)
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
                    Log.e(TAG, "Gemini direct API error on $modelName (attempt $index): ${e.message}", e)
                    if (accumulated.isNotBlank()) {
                        val partial = accumulated.toString().trim()
                        recordTurnInHistory(prompt, partial)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = partial, isStreaming = false, errorMessage = null)
                        }
                        return
                    }
                    lastError = e
                    val isThinkingConfigError = e is GeminiHttpException &&
                        e.statusCode == 400 &&
                        e.message.contains("thinking", ignoreCase = true)
                    val isModelNotFound = e is GeminiHttpException && e.statusCode == 404
                    if (isModelNotFound && !discoveredFallbackAdded && index >= attempts.size) {
                        discoveredFallbackAdded = true
                        val liveModel = geminiClient.discoverFallbackFlashModel()
                        if (!liveModel.isNullOrBlank() && attempts.none { it.first == liveModel }) {
                            attempts.add(Triple(liveModel, null, FALLBACK_TIMEOUT_MS))
                        }
                    }
                    if (!isTransientAiFailure(e) && !isThinkingConfigError) {
                        break
                    }
                }
            }

            val err = lastError
            val rawMessage = err?.localizedMessage.orEmpty()
            val errorText = when {
                err is TimeoutCancellationException -> if (containsBengali(prompt)) {
                    "সার্ভার থেকে উত্তর আসতে দেরি হচ্ছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
                } else {
                    "The AI server took too long to respond. Please try again."
                }
                err is GeminiHttpException && (err.statusCode == 400 || err.statusCode == 401 || err.statusCode == 403) &&
                    rawMessage.contains("api key", ignoreCase = true) -> if (containsBengali(prompt)) {
                    "আপনার GEMINI_API_KEY সঠিক নয় বা মেয়াদ শেষ হয়েছে। সঠিক Key বসিয়ে আবার বিল্ড করুন।"
                } else {
                    "Invalid GEMINI_API_KEY. Please verify your key in AI Studio / GitHub Secrets and rebuild."
                }
                err is GeminiHttpException && err.statusCode == 429 -> if (containsBengali(prompt)) {
                    "ফ্রি API লিমিট সাময়িকভাবে পূর্ণ হয়েছে। কয়েক সেকেন্ড পর আবার চেষ্টা করুন।"
                } else {
                    "Free Gemini API rate limit reached. Please wait a few seconds and try again."
                }
                else -> rawMessage.ifBlank {
                    "AI assistant could not respond right now. Please try again."
                }
            }

            updateAssistantMessage(assistantMsgId) {
                val keepMedia = keepMediaOnError && it.mediaResult != null
                it.copy(
                    text = if (keepMedia && it.text.isBlank() && !fallbackTextOnError.isNullOrBlank()) {
                        fallbackTextOnError
                    } else {
                        it.text
                    },
                    isStreaming = false,
                    errorMessage = if (keepMedia) null else errorText
                )
            }
        } finally {
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    private fun buildVideoMetadataContext(
        platformName: String,
        mediaResult: ToolResponseResult
    ): String = buildString {
        append("Platform: $platformName\n")
        mediaResult.headline?.takeIf { it.isNotBlank() }?.let { append("Title: $it\n") }
        mediaResult.authorName?.takeIf { it.isNotBlank() }?.let { append("Creator: $it\n") }
        mediaResult.captionText?.takeIf { it.isNotBlank() }?.let { append("Original Caption: ${it.take(500)}\n") }
        mediaResult.viewsCount?.let { append("Views: $it\n") }
        mediaResult.likesCount?.let { append("Likes: $it\n") }
        mediaResult.durationText?.let { append("Duration: $it\n") }
    }.trim()

    private fun recordTurnInHistory(userText: String, modelReply: String) {
        conversationHistory.add(GeminiTurn(role = "user", text = userText))
        conversationHistory.add(GeminiTurn(role = "model", text = modelReply))
        while (conversationHistory.size > MAX_HISTORY_ENTRIES) {
            conversationHistory.removeAt(0)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is GeminiHttpException) {
            val code = e.statusCode
            if (code == 401 || code == 403) return false
            if (code == 429 || code == 404 || code == 500 || code == 503 || code == 504) return true
            val msg = e.message.lowercase(Locale.US)
            return TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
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
