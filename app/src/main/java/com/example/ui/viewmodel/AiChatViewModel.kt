package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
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
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "AiChatViewModel"

class AiChatViewModel : ViewModel() {

    private val repository = MasterApiRepository()
    private val idCounter = AtomicLong(1L)

    private val generativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    "You are Unique DL AI, a friendly, concise video downloader and creator assistant inside the Unique DL Android app. " +
                        "Respond in the same language the user writes in (Bengali or English). " +
                        "Help users download videos from TikTok, Facebook, Instagram, YouTube, Pinterest, and X (they can paste any link directly in this chat to get instant Chrome download links), " +
                        "and help write viral titles, captions, descriptions, and hashtags. " +
                        "Keep responses crisp, clean, practical, and easy to read on mobile."
                )
            }
        )
    }

    private var chatSession: Chat? = null

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    fun updateInput(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun clearChat() {
        chatSession = null
        _uiState.update { AiChatUiState() }
    }

    fun sendMessage(overrideText: String? = null) {
        val raw = (overrideText ?: _uiState.value.inputText).trim()
        if (raw.isBlank() || _uiState.value.isBusy) return

        val userMsgId = idCounter.getAndIncrement()
        val assistantMsgId = idCounter.getAndIncrement()

        val extractedUrl = ResponseParser.extractFirstUrl(raw)
        val detectedTool = extractedUrl?.let { ResponseParser.detectToolFromUrl(it) }
            ?.takeIf { it != ApiToolId.NUMBER_INFO }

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

        if (detectedTool != null && extractedUrl != null) {
            handleLinkDownloadMessage(
                assistantMsgId = assistantMsgId,
                fullUserText = raw,
                url = extractedUrl,
                toolId = detectedTool
            )
        } else {
            handleAiConversationMessage(
                assistantMsgId = assistantMsgId,
                prompt = raw
            )
        }
    }

    fun retryMessage(messageId: Long) {
        val failedMsg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val retryInput = failedMsg.retryInput?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.isBusy) return

        val extractedUrl = ResponseParser.extractFirstUrl(retryInput)
        val detectedTool = extractedUrl?.let { ResponseParser.detectToolFromUrl(it) }
            ?.takeIf { it != ApiToolId.NUMBER_INFO }

        updateAssistantMessage(messageId) {
            it.copy(
                text = "",
                errorMessage = null,
                mediaResult = null,
                isFetchingMedia = detectedTool != null,
                isStreaming = detectedTool == null
            )
        }
        _uiState.update { it.copy(isBusy = true) }

        if (detectedTool != null && extractedUrl != null) {
            handleLinkDownloadMessage(messageId, retryInput, extractedUrl, detectedTool)
        } else {
            handleAiConversationMessage(messageId, retryInput)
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
                            !isSimpleDownloadCommand(remainingPrompt)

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
                            streamGeminiReply(assistantMsgId, contextualPrompt, keepMediaOnError = true)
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
            streamGeminiReply(assistantMsgId, prompt, keepMediaOnError = false)
        }
    }

    private suspend fun streamGeminiReply(
        assistantMsgId: Long,
        prompt: String,
        keepMediaOnError: Boolean
    ) {
        val accumulated = StringBuilder()
        try {
            val session = chatSession ?: generativeModel.startChat().also { chatSession = it }
            withTimeout(60_000L) {
                session.sendMessageStream(prompt).collect { chunk ->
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
            if (accumulated.isNotBlank()) {
                updateAssistantMessage(assistantMsgId) {
                    it.copy(text = accumulated.toString().trim(), isStreaming = false, errorMessage = null)
                }
            } else {
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        errorMessage = if (keepMediaOnError) null else "AI returned an empty response. Please try again."
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chat streaming timed out", e)
            updateAssistantMessage(assistantMsgId) {
                it.copy(
                    isStreaming = false,
                    errorMessage = if (keepMediaOnError && it.mediaResult != null) {
                        null
                    } else {
                        "Response timed out after 60 seconds. Please try again."
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat failed", e)
            updateAssistantMessage(assistantMsgId) {
                it.copy(
                    isStreaming = false,
                    errorMessage = if (keepMediaOnError && it.mediaResult != null) {
                        null
                    } else {
                        e.localizedMessage ?: "AI assistant could not respond right now. Please try again."
                    }
                )
            }
        } finally {
            _uiState.update { it.copy(isBusy = false) }
        }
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
