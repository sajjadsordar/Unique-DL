package com.example.data.model

enum class ChatRole {
    USER,
    ASSISTANT
}

data class ChatMessage(
    val id: Long,
    val role: ChatRole,
    val text: String = "",
    val isStreaming: Boolean = false,
    val isFetchingMedia: Boolean = false,
    val detectedToolId: ApiToolId? = null,
    val mediaResult: ToolResponseResult? = null,
    val captionContext: String? = null,
    val errorMessage: String? = null,
    val retryInput: String? = null
)

data class AiChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isBusy: Boolean = false,
    val autoCaptionEnabled: Boolean = true
)
