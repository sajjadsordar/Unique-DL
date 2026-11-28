package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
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
import androidx.compose.ui.draw.drawBehind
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
import com.example.ui.components.BrandIconBadge
import com.example.ui.components.GroupedToolSection
import com.example.ui.components.PlatformShortcutTile
import com.example.ui.components.SaasCard
import com.example.ui.components.toolIconFor
import com.example.ui.theme.AccentNumberInfo
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.UdlRed
import com.example.ui.theme.UdlRedDark
import com.example.ui.theme.UdlRoseGlow
import com.example.ui.viewmodel.MasterUiState
import com.example.util.MediaSaver

private data class PlatformGridItem(
    val toolId: ApiToolId,
    val label: String,
    val caption: String
)

@Composable
fun MasterDashboardScreen(
    uiState: MasterUiState,
    onToolClick: (ApiToolId) -> Unit,
    onQuickDownload: (ApiToolId, String) -> Unit,
    onOpenNumberTab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    var quickUrl by rememberSaveable { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    val detectedTool = remember(quickUrl) {
        if (quickUrl.isBlank()) null else ResponseParser.detectToolFromUrl(quickUrl)
    }

    val ctaBrush = remember {
        Brush.horizontalGradient(listOf(UdlRed, UdlRedDark))
    }

    val platformItems = remember {
        listOf(
            PlatformGridItem(ApiToolId.YT_VIDEO_DL, "YouTube", "HD MP4 & MP3"),
            PlatformGridItem(ApiToolId.TIKTOK_DL, "TikTok", "No Watermark"),
            PlatformGridItem(ApiToolId.FACEBOOK_DL, "Facebook", "Reels & HD"),
            PlatformGridItem(ApiToolId.INSTAGRAM_DL, "Instagram", "Reels & Posts"),
            PlatformGridItem(ApiToolId.PINTEREST_DL, "Pinterest", "Pins & Video"),
            PlatformGridItem(ApiToolId.X_TWITTER_DL, "X / Twitter", "HD Video")
        )
    }

    val youtubeUtilities = remember {
        listOf(
            ApiToolCatalog.getSpec(ApiToolId.YT_THUMBNAIL),
            ApiToolCatalog.getSpec(ApiToolId.YT_BANNER),
            ApiToolCatalog.getSpec(ApiToolId.YT_LIVE_SUBS),
            ApiToolCatalog.getSpec(ApiToolId.YT_MONETIZATION),
            ApiToolCatalog.getSpec(ApiToolId.YT_TITLE_DESC)
        )
    }

    fun submitQuickUrl() {
        val trimmed = quickUrl.trim()
        if (trimmed.isEmpty()) {
            inlineError = "Paste a video link first."
            return
        }
        val target = ResponseParser.detectToolFromUrl(trimmed)
        if (target == null) {
            inlineError = "Unsupported link. Pick a platform below."
            return
        }
        inlineError = null
        keyboard?.hide()
        onQuickDownload(target, trimmed)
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // 1. Bespoke Atmospheric Studio Hero Quick-Download Card
            item(key = "hero_dock") {
                val primaryColor = MaterialTheme.colorScheme.primary
                val surfaceColor = MaterialTheme.colorScheme.surface
                val borderBrush = remember(primaryColor) {
                    Brush.linearGradient(
                        listOf(
                            primaryColor.copy(alpha = 0.55f),
                            UdlRoseGlow.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = surfaceColor,
                    border = BorderStroke(1.dp, borderBrush)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            UdlRed.copy(alpha = 0.18f),
                                            UdlRedDark.copy(alpha = 0.05f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.92f, 0f),
                                        radius = size.width * 0.95f
                                    )
                                )
                            }
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = UdlRed.copy(alpha = 0.13f),
                                border = BorderStroke(1.dp, UdlRed.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = UdlRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "AUTO-DETECT • CHROME",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = UdlRed
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Paste Link & Save Instantly",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "YouTube, TikTok, Facebook, Instagram, Pinterest & X",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Recessed Elevated Studio URL Capsule
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (detectedTool != null) EmeraldSuccess.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .padding(start = 14.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = if (detectedTool != null) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (quickUrl.isEmpty()) {
                                        Text(
                                            text = "Paste any video URL here...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = quickUrl,
                                        onValueChange = {
                                            quickUrl = it
                                            inlineError = null
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = PlusJakartaSansFamily,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(UdlRed),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(onGo = { submitQuickUrl() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("quick_link_input")
                                    )
                                }

                                if (quickUrl.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            quickUrl = ""
                                            inlineError = null
                                        },
                                        modifier = Modifier.testTag("quick_link_clear_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Clear link",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        onClick = {
                                            val clip = MediaSaver.readClipboard(context)
                                            if (!clip.isNullOrBlank()) {
                                                quickUrl = clip
                                                inlineError = null
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = UdlRed.copy(alpha = 0.13f),
                                        modifier = Modifier.testTag("quick_link_paste_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = "Paste link",
                                                tint = UdlRed,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Paste",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = UdlRed
                                            )
                                        }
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
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${spec.title} detected — ready to fetch",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                            }
                        } else if (inlineError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = inlineError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = ErrorRed
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Bold Gradient Primary Action Pill
                        Surface(
                            onClick = { submitQuickUrl() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("quick_download_button"),
                            shape = RoundedCornerShape(15.dp),
                            color = Color.Transparent
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ctaBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Download Now",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Spacious 2-Column Bento Platform Grid (2x3)
            item(key = "platforms_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = "Video Platforms")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        platformItems.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { item ->
                                    val spec = remember(item.toolId) { ApiToolCatalog.getSpec(item.toolId) }
                                    PlatformShortcutTile(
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

            // 3. Number Info Spotlight Banner
            item(key = "number_spotlight") {
                Surface(
                    onClick = onOpenNumberTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_number_lookup_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, AccentNumberInfo.copy(alpha = 0.36f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            AccentNumberInfo.copy(alpha = 0.16f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.08f, size.height * 0.5f),
                                        radius = size.width * 0.6f
                                    )
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandIconBadge(
                            toolId = ApiToolId.NUMBER_INFO,
                            accentColor = AccentNumberInfo,
                            sizeDp = 46,
                            iconSizeDp = 23,
                            cornerDp = 14
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Number Info Lookup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Caller name, BD SIM operator, WhatsApp & Telegram",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = AccentNumberInfo.copy(alpha = 0.14f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AccentNumberInfo,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }
            }

            // 4. YouTube Studio Utilities
            item(key = "yt_utilities") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = "YouTube Studio")
                    GroupedToolSection(
                        tools = youtubeUtilities,
                        onToolClick = { spec -> onToolClick(spec.id) }
                    )
                }
            }

            // 5. Recent Activity
            if (uiState.recentRuns.isNotEmpty()) {
                item(key = "recent_runs") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Recent Activity")
                        RecentActivityList(
                            items = uiState.recentRuns.take(5),
                            onItemClick = { onToolClick(it.toolId) }
                        )
                    }
                }
            }

            // 6. Clean Developer Footer
            item(key = "footer") {
                Text(
                    text = "Unique DL  •  Developed by Sajjad Sordar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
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
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
internal fun RecentActivityList(
    items: List<RecentRunItem>,
    onItemClick: (RecentRunItem) -> Unit
) {
    SaasCard {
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
                        fontWeight = FontWeight.Medium,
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
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}
