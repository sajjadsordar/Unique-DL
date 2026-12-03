package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AiChatUiState
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRole
import com.example.data.model.MediaLink
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import com.example.ui.components.InlineVideoPreviewPlayer
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandCobalt
import com.example.ui.theme.BrandMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.util.MediaSaver

@Composable
fun AiChatScreen(
    uiState: AiChatUiState,
    userDisplayName: String? = null,
    isImeVisible: Boolean = false,
    onInputChange: (String) -> Unit,
    onSend: (String?) -> Unit,
    onRetry: (Long) -> Unit,
    onClearChat: () -> Unit,
    onToggleAutoCaption: () -> Unit = {},
    onVideoCaptionAction: (Long, String) -> Unit = { _, _ -> },
    onOpenAiSetup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, isImeVisible) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    LaunchedEffect(
        uiState.messages.lastOrNull()?.text?.length,
        uiState.messages.lastOrNull()?.mediaResult != null
    ) {
        if (uiState.messages.isNotEmpty()) {
            listState.scrollToItem(uiState.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (isImeVisible) Modifier.imePadding() else Modifier)
            .testTag("ai_chat_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Persistent slim header with Auto-Caption toggle + New Chat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Unique DL AI",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val autoOn = uiState.autoCaptionEnabled
                    Surface(
                        onClick = onToggleAutoCaption,
                        shape = RoundedCornerShape(99.dp),
                        color = if (autoOn) {
                            BrandCobalt.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 0.85.dp,
                            color = if (autoOn) {
                                BrandCobalt.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            }
                        ),
                        modifier = Modifier.testTag("chat_auto_caption_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Toggle Auto Caption",
                                tint = if (autoOn) BrandCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (autoOn) "Auto Caption: ON" else "Auto Caption",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (autoOn) BrandCobalt else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (uiState.messages.isNotEmpty()) {
                        Surface(
                            onClick = onClearChat,
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                0.75.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.testTag("chat_clear_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Clear chat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uiState.messages.isEmpty()) {
                    ChatEmptyState(
                        userDisplayName = userDisplayName,
                        onPasteLink = {
                            val clip = readClipboard(context)
                            if (clip.isNotBlank()) {
                                onSend(clip)
                            } else {
                                Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPromptClick = { prompt -> onSend(prompt) },
                        onFocusNumber = { onInputChange("017") }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 14.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(uiState.messages, key = { it.id }) { msg ->
                            if (msg.role == ChatRole.USER) {
                                UserMessageBubble(message = msg)
                            } else {
                                AssistantMessageBlock(
                                    message = msg,
                                    isBusy = uiState.isBusy,
                                    onRetry = { onRetry(msg.id) },
                                    onOpenAiSetup = onOpenAiSetup,
                                    onVideoCaptionAction = { style ->
                                        onVideoCaptionAction(msg.id, style)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Flush, sleek pill composer with zero extra keyboard gap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (isImeVisible) 6.dp else 9.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(
                        width = 0.85.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val clip = readClipboard(context)
                                if (clip.isNotBlank()) {
                                    val next = if (uiState.inputText.isBlank()) clip else "${uiState.inputText} $clip"
                                    onInputChange(next)
                                } else {
                                    Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("chat_paste_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste link or number",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (uiState.inputText.isEmpty()) {
                                Text(
                                    text = "Link, phone number, or message…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = uiState.inputText,
                                onValueChange = onInputChange,
                                maxLines = 4,
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.5.sp,
                                    lineHeight = 20.sp
                                ),
                                cursorBrush = SolidColor(BrandCobalt),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (uiState.inputText.isNotBlank() && !uiState.isBusy) {
                                            keyboard?.hide()
                                            onSend(null)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_input_field")
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        val canSend = uiState.inputText.isNotBlank() && !uiState.isBusy
                        Surface(
                            onClick = {
                                if (canSend) {
                                    keyboard?.hide()
                                    onSend(null)
                                }
                            },
                            enabled = canSend,
                            shape = CircleShape,
                            color = if (canSend) BrandCobalt else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (uiState.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = BrandCobalt
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatEmptyState(
    userDisplayName: String?,
    onPasteLink: () -> Unit,
    onPromptClick: (String) -> Unit,
    onFocusNumber: () -> Unit
) {
    val greetingTitle = if (!userDisplayName.isNullOrBlank()) {
        "Hi $userDisplayName,\nhow can I help?"
    } else {
        "How can I help today?"
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp
        ) {
            Box(modifier = Modifier.padding(5.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.ic_udl_brand),
                    contentDescription = "Unique DL",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(17.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = greetingTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Paste a video link to download, enter any phone number to look it up, or chat in Bangla & English.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 310.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            modifier = Modifier.widthIn(max = 332.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SuggestionPill(
                icon = Icons.Rounded.ContentPaste,
                tint = BrandCobalt,
                label = "Paste video link or phone number",
                onClick = onPasteLink
            )
            SuggestionPill(
                icon = Icons.Rounded.PhoneInTalk,
                tint = BrandMint,
                label = "Check a phone number (e.g. 017XXXXXXXX)",
                onClick = onFocusNumber
            )
            SuggestionPill(
                icon = Icons.Rounded.ChatBubbleOutline,
                tint = BrandCobalt,
                label = "Write 5 Bangla Reels captions & hashtags",
                onClick = { onPromptClick("টিকটক ও রিলস ভিডিওর জন্য ৫টি আকর্ষণীয় বাংলা ক্যাপশন ও হ্যাশট্যাগ লিখে দাও।") }
            )
        }
    }
}

@Composable
private fun SuggestionPill(
    icon: ImageVector,
    tint: Color,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun UserMessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 295.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 6.dp
            ),
            color = BrandCobalt
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)
            )
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    message: ChatMessage,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onOpenAiSetup: () -> Unit,
    onVideoCaptionAction: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_udl_brand),
                contentDescription = "Assistant",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
            )
        }

        Spacer(modifier = Modifier.width(11.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (message.isFetchingMedia) {
                val isNumberLookup = message.detectedToolId == ApiToolId.NUMBER_INFO
                val statusLabel = if (isNumberLookup) {
                    "Looking up phone number…"
                } else {
                    val platformName = message.detectedToolId?.let { ApiToolCatalog.getSpec(it).shortTitle } ?: "video"
                    "Fetching $platformName media…"
                }
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = if (isNumberLookup) BrandMint else BrandCobalt
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (message.text.isNotBlank() || (message.isStreaming && !message.isFetchingMedia)) {
                if (message.text.isBlank()) {
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = BrandCobalt
                        )
                        Text(
                            text = "Thinking…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val context = LocalContext.current
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 2.dp, end = 6.dp)
                        )
                        if (!message.isStreaming && message.text.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        MediaSaver.copyToClipboard(context, "Reply", message.text)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy reply",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Copy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            message.mediaResult?.let { result ->
                if (result.toolId == ApiToolId.NUMBER_INFO) {
                    ChatNumberInfoCard(result = result)
                } else {
                    ChatMediaResultCard(
                        result = result,
                        enableCaptionChips = !isBusy,
                        onCaptionAction = onVideoCaptionAction
                    )
                }
            }

            if (!message.errorMessage.isNullOrBlank()) {
                SaasCard(cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = message.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val showFixSetup = message.errorMessage.contains("app check", ignoreCase = true) ||
                            message.errorMessage.contains("403")
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onRetry,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Try again",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (showFixSetup) {
                                Surface(
                                    onClick = onOpenAiSetup,
                                    shape = RoundedCornerShape(10.dp),
                                    color = BrandCobalt.copy(alpha = 0.16f),
                                    border = BorderStroke(0.8.dp, BrandCobalt.copy(alpha = 0.55f)),
                                    modifier = Modifier.testTag("chat_fix_ai_setup_button")
                                ) {
                                    Text(
                                        text = "Fix AI Setup",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandCobalt,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Embedded Phone Number Lookup card rendered directly inside AI Chat messages.
 */
@Composable
private fun ChatNumberInfoCard(result: ToolResponseResult) {
    val context = LocalContext.current
    val callerName = result.headline?.takeIf { it.isNotBlank() } ?: "Unknown Caller"
    val simCompany = result.heroMetricValue ?: "Mobile Network"
    val phone = result.resolvedPhoneNumber.orEmpty()
    val initials = remember(callerName) {
        callerName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "?" }
    }

    SaasCard(
        cornerRadius = 20.dp,
        modifier = Modifier.testTag("chat_number_info_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(BrandMint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BrandMint
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = callerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = BrandMint.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SimCard,
                                contentDescription = null,
                                tint = BrandMint,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = simCompany,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandMint
                            )
                        }
                    }
                }
            }

            if (result.infoFields.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        result.infoFields.forEachIndexed { idx, field ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = field.key,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(0.38f)
                                )
                                Text(
                                    text = field.value,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (field.isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.62f)
                                )
                            }
                            if (idx < result.infoFields.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }

            if (phone.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ChatContactAction(
                        drawableRes = R.drawable.ic_brand_whatsapp,
                        label = "WhatsApp",
                        containerColor = Color(0xFF25D366),
                        iconTint = Color.White,
                        onClick = { MediaSaver.openWhatsAppChat(context, phone) }
                    )
                    ChatContactAction(
                        drawableRes = R.drawable.ic_brand_telegram,
                        label = "Telegram",
                        containerColor = Color(0xFF26A5E4),
                        iconTint = Color.White,
                        onClick = { MediaSaver.openTelegramByNumber(context, phone) }
                    )
                    ChatContactAction(
                        icon = Icons.Rounded.Call,
                        label = "Call",
                        containerColor = BrandCobalt.copy(alpha = 0.14f),
                        iconTint = BrandCobalt,
                        onClick = { MediaSaver.dialNumber(context, phone) }
                    )
                    ChatContactAction(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { MediaSaver.copyToClipboard(context, "Phone Number", phone) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatContactAction(
    label: String,
    containerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    drawableRes: Int? = null
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            when {
                drawableRes != null -> Icon(
                    painter = painterResource(id = drawableRes),
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class ChatStatPill(
    val icon: ImageVector,
    val value: String,
    val label: String,
    val tint: Color
)

@Composable
private fun ChatMediaResultCard(
    result: ToolResponseResult,
    enableCaptionChips: Boolean = true,
    onCaptionAction: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val previewImage = result.imageUrls.firstOrNull()
    val downloadableLinks = remember(result.mediaLinks) {
        result.mediaLinks.filter { it.type != MediaType.IMAGE }
    }
    val primaryVideoUrl = remember(downloadableLinks) {
        downloadableLinks.firstOrNull { it.type == MediaType.VIDEO }?.url
    }
    val stats = remember(result) {
        buildList {
            result.likesCount?.let { add(ChatStatPill(Icons.Rounded.FavoriteBorder, it, "Likes", Color(0xFFF43F5E))) }
            result.commentsCount?.let { add(ChatStatPill(Icons.Rounded.ChatBubbleOutline, it, "Comments", Color(0xFF3B82F6))) }
            result.sharesCount?.let { add(ChatStatPill(Icons.Rounded.Share, it, "Shares", Color(0xFF10B981))) }
            result.viewsCount?.let { add(ChatStatPill(Icons.Rounded.Visibility, it, "Views", Color(0xFF8B5CF6))) }
        }
    }

    SaasCard(
        cornerRadius = 20.dp,
        modifier = Modifier.testTag("chat_media_result_card")
    ) {
        if (primaryVideoUrl != null) {
            InlineVideoPreviewPlayer(
                videoUrl = primaryVideoUrl,
                posterUrl = previewImage,
                durationText = result.durationText,
                serverLabel = result.serverLabel,
                titleHint = result.headline,
                cornerRadius = 20.dp
            )
        } else if (!previewImage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                AsyncImage(
                    model = previewImage,
                    contentDescription = result.headline ?: "Video thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (!result.durationText.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(7.dp),
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        Text(
                            text = result.durationText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!result.headline.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = result.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { MediaSaver.copyToClipboard(context, "Title", result.headline) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy title",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (!result.authorName.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = result.authorName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (stats.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        stats.forEach { stat ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = stat.icon,
                                    contentDescription = stat.label,
                                    tint = stat.tint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stat.value,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = stat.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (!result.captionText.isNullOrBlank()) {
                var expanded by remember(result.captionText) { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Caption",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { MediaSaver.copyToClipboard(context, "Caption", result.captionText) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text(
                            text = result.captionText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (result.captionText.length > 100) {
                            Text(
                                text = if (expanded) "Show less" else "Read more",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { expanded = !expanded }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (downloadableLinks.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    downloadableLinks.take(5).forEach { media ->
                        ChatDownloadRow(
                            media = media,
                            onDownload = { MediaSaver.downloadViaChrome(context, media.url) },
                            onCopy = { MediaSaver.copyToClipboard(context, media.label, media.url) }
                        )
                    }
                }
            } else if (result.imageUrls.isNotEmpty()) {
                Button(
                    onClick = { MediaSaver.downloadViaChrome(context, result.imageUrls.first()) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandCobalt,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save Image in Chrome",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 1-Tap AI Caption & Hashtag Studio Chips for this video
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = BrandCobalt,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "AI Caption Studio",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val captionChips = remember {
                    listOf(
                        "bangla_caption" to "বাংলা ক্যাপশন",
                        "viral_hashtags" to "ভাইরাল হ্যাশট্যাগ",
                        "short_title" to "শর্ট টাইটেল",
                        "english_caption" to "English Caption"
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(captionChips, key = { it.first }) { (actionId, label) ->
                        Surface(
                            onClick = { if (enableCaptionChips) onCaptionAction(actionId) },
                            enabled = enableCaptionChips,
                            shape = RoundedCornerShape(99.dp),
                            color = BrandCobalt.copy(alpha = 0.11f),
                            border = BorderStroke(0.75.dp, BrandCobalt.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("chat_caption_chip_$actionId")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandCobalt,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatDownloadRow(
    media: MediaLink,
    onDownload: () -> Unit,
    onCopy: () -> Unit
) {
    val isAudio = media.type == MediaType.AUDIO
    val icon = if (isAudio) Icons.Rounded.MusicNote else Icons.Rounded.Movie
    val tint = if (isAudio) Color(0xFF7C3AED) else BrandCobalt

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = media.label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (media.quality.isNotBlank()) {
                Text(
                    text = media.quality,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onCopy,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy link",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(
            onClick = onDownload,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandCobalt,
                contentColor = Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .height(34.dp)
                .testTag("chat_download_chrome_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Save",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun readClipboard(context: Context): String {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = cm?.primaryClip
    if (clip != null && clip.itemCount > 0) {
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
    }
    return ""
}
