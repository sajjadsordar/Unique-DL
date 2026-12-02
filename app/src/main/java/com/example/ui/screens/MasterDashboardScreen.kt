package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.components.PlatformLauncherIcon
import com.example.ui.components.SaasCard
import com.example.ui.components.toolIconFor
import com.example.ui.theme.BrandCobalt
import com.example.ui.theme.BrandCobaltDeep
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandMint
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
    onToolClick: (ApiToolId) -> Unit,
    onQuickDownload: (ApiToolId, String) -> Unit,
    onOpenAiChat: () -> Unit = {},
    onOpenNumberTab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    var quickInput by rememberSaveable { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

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
            colors = listOf(BrandCobalt, BrandCobaltDeep, BrandIndigo)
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Signature Royal Cobalt Hero Command Card with Pure White Embedded Omnibox
            item(key = "cobalt_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = BrandCobalt,
                    shadowElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                    ) {
                        // Subtle geometric light arcs
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.width * 0.42f,
                                center = Offset(size.width * 0.92f, size.height * 0.08f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.05f),
                                radius = size.width * 0.28f,
                                center = Offset(size.width * 0.05f, size.height * 0.95f)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp)
                        ) {
                            Text(
                                text = "Download videos &\nlookup any number.",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = "Paste a video link or mobile number below",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            // Crisp pure-white floating omnibox inside the Cobalt card
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White,
                                shadowElevation = 2.dp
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
                                        tint = if (detectedTool != null) BrandCobalt else Color(0xFF64748B),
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
                                                color = Color(0xFF94A3B8),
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
                                                color = Color(0xFF0F172A),
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            cursorBrush = SolidColor(BrandCobalt),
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
                                                tint = Color(0xFF64748B),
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
                                            color = Color(0xFFEBF2FF),
                                            modifier = Modifier.testTag("quick_link_paste_button")
                                        ) {
                                            Text(
                                                text = "Paste",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = BrandCobalt,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Surface(
                                        onClick = { submitQuickInput() },
                                        shape = RoundedCornerShape(13.dp),
                                        color = BrandCobalt,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .testTag("quick_download_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = "Go",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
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
                                        tint = Color(0xFFA7F3D0),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${spec.shortTitle} detected — tap arrow to continue",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFA7F3D0)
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

            // 2. Clean 3x2 App-Icon Launcher Dock for All 6 Platforms
            item(key = "platforms_dock") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = "Video Platforms")
                    SaasCard(cornerRadius = 24.dp) {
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

            // 3. Dual-Column Smart Shortcuts: AI Chat & Number Lookup
            item(key = "smart_shortcuts") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = "Smart Tools")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmartShortcutCard(
                            title = "AI Chat",
                            subtitle = "Save videos & check numbers via chat",
                            icon = Icons.Rounded.ChatBubbleOutline,
                            accent = BrandCobalt,
                            onClick = onOpenAiChat,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_open_chat_banner")
                        )
                        SmartShortcutCard(
                            title = "Number Info",
                            subtitle = "Caller name, SIM & WhatsApp",
                            icon = Icons.Rounded.PhoneInTalk,
                            accent = BrandMint,
                            onClick = onOpenNumberTab,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_open_number_banner")
                        )
                    }
                }
            }

            // 4. Recent Activity (shown cleanly once used)
            if (uiState.recentRuns.isNotEmpty()) {
                item(key = "recent_runs") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Recent Activity")
                        RecentActivityList(
                            items = uiState.recentRuns.take(3),
                            onItemClick = { onToolClick(it.toolId) }
                        )
                    }
                }
            }

            // 5. Minimal Signature Credit
            item(key = "footer") {
                Text(
                    text = "Unique DL  •  Developed by Sajjad Sordar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
        modifier = modifier.clickable(onClick = onClick),
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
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
    SaasCard(cornerRadius = 22.dp) {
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
