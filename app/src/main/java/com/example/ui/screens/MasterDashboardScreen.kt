package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PhotoSizeSelectActual
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.RecentRunItem
import com.example.data.network.ResponseParser
import com.example.ui.components.AnimatedSectionReveal
import com.example.ui.components.PlatformLauncherIcon
import com.example.ui.components.SaasCard
import com.example.ui.components.bouncyClickable
import com.example.ui.components.toolIconFor
import com.example.ui.theme.AccentFacebook
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandAmberLight
import com.example.ui.theme.BrandAurora
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.BrandEmeraldDeep
import com.example.ui.theme.BrandEmeraldNight
import com.example.ui.theme.BrandEmeraldSoftLight
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.viewmodel.MasterUiState
import com.example.util.MediaSaver

private data class LauncherPlatform(
    val toolId: ApiToolId,
    val label: String,
    val caption: String
)

@Composable
fun MasterDashboardScreen(
    uiState: MasterUiState,
    userDisplayName: String? = null,
    onToolClick: (ApiToolId) -> Unit,
    onQuickDownload: (ApiToolId, String) -> Unit,
    onOpenAiChat: () -> Unit = {},
    onOpenNumberTab: () -> Unit = {},
    onOpenNewsCardStudio: () -> Unit = {},
    onOpenAudioGapCutter: () -> Unit = {},
    onOpenVideoSplitter: () -> Unit = {},
    onOpenScriptSplitter: () -> Unit = {},
    onOpenThumbnailStudio: () -> Unit = {},
    onOpenFbProfileViewer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var quickInput by rememberSaveable { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    // Smart Clipboard Auto-Detect Pill state (checks clipboard on foreground resume)
    var clipboardPayload by remember { mutableStateOf<String?>(null) }
    var clipboardTool by remember { mutableStateOf<ApiToolId?>(null) }
    var dismissedClipboardText by rememberSaveable { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        fun inspectClipboard() {
            val raw = MediaSaver.readClipboard(context)?.trim().orEmpty()
            if (raw.isBlank() || raw == dismissedClipboardText) {
                clipboardPayload = null
                clipboardTool = null
                return
            }
            val url = ResponseParser.extractFirstUrl(raw)
            val detected = ResponseParser.detectToolFromUrl(url ?: raw)
            if (detected != null) {
                val payload = if (detected == ApiToolId.NUMBER_INFO) {
                    ResponseParser.extractPhoneNumber(raw) ?: raw
                } else {
                    url ?: raw
                }
                clipboardPayload = payload
                clipboardTool = detected
            } else {
                clipboardPayload = null
                clipboardTool = null
            }
        }

        inspectClipboard()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                inspectClipboard()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val detectedTool = remember(quickInput) {
        if (quickInput.isBlank()) null else ResponseParser.detectToolFromUrl(quickInput)
    }

    val platforms = remember {
        listOf(
            LauncherPlatform(ApiToolId.TIKTOK_DL, "TikTok", "No WM"),
            LauncherPlatform(ApiToolId.YT_VIDEO_DL, "YouTube", "HD & MP3"),
            LauncherPlatform(ApiToolId.INSTAGRAM_DL, "Instagram", "Reels"),
            LauncherPlatform(ApiToolId.FACEBOOK_DL, "Facebook", "HD Reels"),
            LauncherPlatform(ApiToolId.PINTEREST_DL, "Pinterest", "Pins"),
            LauncherPlatform(ApiToolId.X_TWITTER_DL, "X / Twitter", "Clips")
        )
    }

    val heroBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFF14161C), Color(0xFF3D0912), BrandEmeraldDeep, BrandEmerald)
        )
    }

    fun submitQuickInput() {
        val trimmed = quickInput.trim()
        if (trimmed.isEmpty()) {
            inlineError = "Paste a video link or phone number first."
            return
        }
        val target = ResponseParser.detectToolFromUrl(trimmed)
        if (target == null) {
            inlineError = "Unsupported input. Choose a platform below."
            return
        }
        inlineError = null
        keyboard?.hide()
        val payload = if (target == ApiToolId.NUMBER_INFO) {
            ResponseParser.extractPhoneNumber(trimmed) ?: trimmed
        } else {
            trimmed
        }
        onQuickDownload(target, payload)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val clipTool = clipboardTool
        val clipText = clipboardPayload
        val showClipPill = clipTool != null &&
            !clipText.isNullOrBlank() &&
            clipText != dismissedClipboardText &&
            clipText != quickInput.trim()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 0. Smart Clipboard Auto-Detect Floating Pill (only when supported link/number is copied)
            if (showClipPill && clipTool != null && !clipText.isNullOrBlank()) {
                item(key = "smart_clipboard_pill") {
                    val clipSpec = remember(clipTool) { ApiToolCatalog.getSpec(clipTool) }
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smart_clipboard_pill"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            ),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = toolIconFor(clipTool),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${clipSpec.shortTitle} copied",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = clipText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    onClick = {
                                        dismissedClipboardText = clipText
                                        onQuickDownload(clipTool, clipText)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = BrandEmerald,
                                    modifier = Modifier.testTag("clipboard_pill_fetch")
                                ) {
                                    Text(
                                        text = "Fetch",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        dismissedClipboardText = clipText
                                        clipboardPayload = null
                                        clipboardTool = null
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("clipboard_pill_dismiss")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss clipboard banner",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1. Signature Obsidian-Emerald Hero Command Card
            item(key = "emerald_hero") {
                AnimatedSectionReveal(delayMillis = 0) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(30.dp),
                        color = BrandEmeraldDeep,
                        shadowElevation = 6.dp,
                        border = BorderStroke(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.20f),
                                    BrandAurora.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(heroBrush)
                                .drawWithCache {
                                    val topRightCenter = Offset(size.width * 0.92f, size.height * 0.08f)
                                    val topRightRadius = (size.width * 0.52f).coerceAtLeast(1f)
                                    val topRightBrush = Brush.radialGradient(
                                        colors = listOf(BrandAurora.copy(alpha = 0.25f), Color.Transparent),
                                        center = topRightCenter,
                                        radius = topRightRadius
                                    )
                                    val bottomLeftCenter = Offset(size.width * 0.06f, size.height * 0.94f)
                                    val bottomLeftRadius = (size.width * 0.36f).coerceAtLeast(1f)
                                    val bottomLeftBrush = Brush.radialGradient(
                                        colors = listOf(BrandAmberLight.copy(alpha = 0.16f), Color.Transparent),
                                        center = bottomLeftCenter,
                                        radius = bottomLeftRadius
                                    )
                                    onDrawBehind {
                                        drawCircle(
                                            brush = topRightBrush,
                                            radius = topRightRadius,
                                            center = topRightCenter
                                        )
                                        drawCircle(
                                            brush = bottomLeftBrush,
                                            radius = bottomLeftRadius,
                                            center = bottomLeftCenter
                                        )
                                    }
                                }
                        ) {

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(BrandAurora)
                                        )
                                        Text(
                                            text = if (!userDisplayName.isNullOrBlank()) {
                                                "Welcome, $userDisplayName"
                                            } else {
                                                "All-in-One Media Studio"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFFD6DA),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = "Save HD videos &\nlookup any number.",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = "Drop any social link or BD mobile number below",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.80f)
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // Theme-adaptive floating omnibox inside the Emerald card
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 3.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .padding(start = 14.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (detectedTool == ApiToolId.NUMBER_INFO) {
                                                Icons.Rounded.PhoneInTalk
                                            } else {
                                                Icons.Rounded.Link
                                            },
                                            contentDescription = null,
                                            tint = if (detectedTool != null) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (quickInput.isEmpty()) {
                                                Text(
                                                    text = "Link or 017XXXXXXXX…",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            BasicTextField(
                                                value = quickInput,
                                                onValueChange = {
                                                    quickInput = it
                                                    inlineError = null
                                                },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontFamily = PlusJakartaSansFamily,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                                keyboardActions = KeyboardActions(onGo = { submitQuickInput() }),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("quick_link_input")
                                            )
                                        }

                                        if (quickInput.isNotEmpty()) {
                                            IconButton(
                                                onClick = {
                                                    quickInput = ""
                                                    inlineError = null
                                                },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("quick_link_clear_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Clear,
                                                    contentDescription = "Clear",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else {
                                            Surface(
                                                onClick = {
                                                    val clip = MediaSaver.readClipboard(context)
                                                    if (!clip.isNullOrBlank()) {
                                                        quickInput = clip
                                                        inlineError = null
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.testTag("quick_link_paste_button")
                                            ) {
                                                Text(
                                                    text = "Paste",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(6.dp))

                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDeep))
                                                )
                                                .bouncyClickable(onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    submitQuickInput()
                                                })
                                                .testTag("quick_download_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = "Go",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                if (detectedTool != null) {
                                    val spec = ApiToolCatalog.getSpec(detectedTool)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = toolIconFor(detectedTool),
                                            contentDescription = null,
                                            tint = Color(0xFFFFD6DA),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${spec.shortTitle} detected — tap arrow to continue",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFFFD6DA)
                                        )
                                    }
                                } else if (inlineError != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = inlineError.orEmpty(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFFECACA)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Clean 3x2 App-Icon Launcher Dock for All 6 Platforms
            item(key = "platforms_dock") {
                AnimatedSectionReveal(delayMillis = 70) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Video Platforms")
                        SaasCard(cornerRadius = 26.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                platforms.chunked(3).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        rowItems.forEach { item ->
                                            val spec = remember(item.toolId) { ApiToolCatalog.getSpec(item.toolId) }
                                            PlatformLauncherIcon(
                                                spec = spec,
                                                label = item.label,
                                                caption = item.caption,
                                                onClick = { onToolClick(item.toolId) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Dual-Column Bento Shortcuts: AI Chat & Number Lookup
            item(key = "smart_shortcuts") {
                AnimatedSectionReveal(delayMillis = 140) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Smart Tools")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SmartShortcutCard(
                                title = "AI Chat",
                                subtitle = "Chat, save videos & check numbers",
                                icon = Icons.Rounded.AutoAwesome,
                                accent = BrandEmerald,
                                onClick = onOpenAiChat,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_open_chat_banner")
                            )
                            SmartShortcutCard(
                                title = "Number Info",
                                subtitle = "Caller name, SIM & WhatsApp",
                                icon = Icons.Rounded.PhoneInTalk,
                                accent = BrandAmber,
                                onClick = onOpenNumberTab,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_open_number_banner")
                            )
                        }

                        // Featured News Card Studio Banner for "Jodi Sotti Hoto – যদি সত্যি হতো"
                        NewsCardStudioPromoCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenNewsCardStudio()
                            },
                            modifier = Modifier.testTag("home_open_news_card_studio")
                        )

                        // Featured Audio Gap Cutter Banner for YouTube AI Voice Narration
                        AudioGapCutterPromoCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenAudioGapCutter()
                            },
                            modifier = Modifier.testTag("home_open_audio_gap_cutter")
                        )

                        // Featured YouTube Thumbnail Studio (16:9 HD Bengali Fonts & Viral Frames)
                        ThumbnailStudioPromoCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenThumbnailStudio()
                            },
                            modifier = Modifier.testTag("home_open_thumbnail_studio")
                        )

                        // Featured FB Movie Frame & Part Splitter Studio Card
                        VideoSplitterPromoCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenVideoSplitter()
                            },
                            modifier = Modifier.testTag("home_open_video_splitter")
                        )

                        // Featured Voice Script Splitter (2-2.5m Smart Scene-Cut for Notepad & AI Studio)
                        ScriptSplitterPromoCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenScriptSplitter()
                            },
                            modifier = Modifier.testTag("home_open_script_splitter")
                        )

                        // Featured Facebook Profile Info Viewer (Public-only + optional FastAPI backend)
                        FbProfileViewerPromoCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenFbProfileViewer()
                            },
                            modifier = Modifier.testTag("home_open_fb_profile_viewer")
                        )
                    }
                }
            }

            // 4. Minimal Signature Credit
            item(key = "footer") {
                Text(
                    text = "Unique DL  •  Crafted by Sajjad Sordar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SmartShortcutCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NewsCardStudioPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            BrandEmerald.copy(alpha = 0.14f),
                            BrandAmber.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDeep))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Newspaper,
                    contentDescription = "News Card Studio",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Islamic Postcard Studio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = BrandEmerald.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "8 Themes • 6 Fonts",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BrandEmerald,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Jodi Sotti Hoto – যদি সত্যি হতো • Scenic Islamic Postcards",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open News Card Studio",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioGapCutterPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            EmeraldSuccess.copy(alpha = 0.14f),
                            BrandEmerald.copy(alpha = 0.07f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(listOf(EmeraldSuccess, Color(0xFF047857)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Audio Gap Cutter",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Audio Gap Cutter",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = EmeraldSuccess.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Offline",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "WAV/MP3 অডিওর গ্যাপ ও নিঃশ্বাস অটো কাটুন • Downloads সেভ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open Audio Gap Cutter",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoSplitterPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFB80F5E).copy(alpha = 0.16f),
                            BrandAmber.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFB80F5E), Color(0xFF0B5A52)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = "FB Movie Frame & Part Studio",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "FB Movie Frame & Splitter",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFFB80F5E).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "3–4m • Hook",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEC4899),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "বড় ভিডিও ৩–৪ মি. পার্ট + সেরা হুক টিজার + উপর-নিচে বাংলা ফ্রেম",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open FB Movie Frame & Part Studio",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ScriptSplitterPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF0EA5E9).copy(alpha = 0.16f),
                            EmeraldSuccess.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF0284C7), EmeraldSuccess))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Splitscreen,
                    contentDescription = "Voice Script Splitter",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Voice Script Splitter",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "2m • Notepad",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "স্ক্রিপ্ট ২–২.৫ মি. স্মার্ট সিন-কাট ('এরপর/কিছুক্ষণ পর') • ১ ক্লিকে নোটপ্যাড কপি",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open Voice Script Splitter",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ThumbnailStudioPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFEAB308).copy(alpha = 0.18f),
                            BrandEmerald.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFEAB308), Color(0xFFDC2626)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoSizeSelectActual,
                    contentDescription = "YT Thumbnail Studio",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "YT Thumbnail Studio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFFEAB308).copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = "16:9 HD • ২৬+ ফন্ট",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEAB308),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "ছবি আপলোড করে হুবহু ভাইরাল স্প্লিট বার, ২-লাইন ও হরর বাংলা থাম্বনেইল বানান",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open YT Thumbnail Studio",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun FbProfileViewerPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .bouncyClickable(onClick = onClick),
        cornerRadius = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            AccentFacebook.copy(alpha = 0.16f),
                            BrandEmerald.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(listOf(AccentFacebook, Color(0xFF0D47A1)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonSearch,
                    contentDescription = "FB Profile Info Viewer",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "FB Profile Info Viewer",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = AccentFacebook.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Public • Beta",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AccentFacebook,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "পাবলিক প্রোফাইল লিংক থেকে বায়ো, অ্যাবাউট, ফটো গ্রিড ও ব্যাচ (≤২০) দেখুন",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open FB Profile Info Viewer",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(horizontal = 2.dp)
    )
}

@Composable
internal fun RecentActivityList(
    items: List<RecentRunItem>,
    onItemClick: (RecentRunItem) -> Unit
) {
    SaasCard(cornerRadius = 24.dp) {
        items.forEachIndexed { index, item ->
            val spec = ApiToolCatalog.getSpec(item.toolId)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onItemClick(item) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.shortTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.inputPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (item.isSuccess) EmeraldSuccess else ErrorRed)
                )
            }
            if (index < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 46.dp, end = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}
