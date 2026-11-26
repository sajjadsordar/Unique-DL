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
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.RecentRunItem
import com.example.data.network.ResponseParser
import com.example.ui.components.GroupedToolSection
import com.example.ui.components.PlatformShortcutTile
import com.example.ui.components.SaasCard
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bounceClick
import com.example.ui.components.toolIconFor
import com.example.ui.theme.AccentNumberInfo
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.UdlRed
import com.example.ui.theme.UdlRedDark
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

    val platformItems = remember {
        listOf(
            PlatformGridItem(ApiToolId.YT_VIDEO_DL, "YouTube", "HD MP4"),
            PlatformGridItem(ApiToolId.TIKTOK_DL, "TikTok", "No WM"),
            PlatformGridItem(ApiToolId.FACEBOOK_DL, "Facebook", "Reels & HD"),
            PlatformGridItem(ApiToolId.INSTAGRAM_DL, "Instagram", "Reels"),
            PlatformGridItem(ApiToolId.PINTEREST_DL, "Pinterest", "Pins"),
            PlatformGridItem(ApiToolId.X_TWITTER_DL, "X / Twitter", "MP4")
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Flagship Hero Quick-Download Dock
            item(key = "hero_dock") {
                StaggeredEntrance(index = 0) {
                    SaasCard(animateSize = true) {
                        // Crisp signature top brand hairline
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(UdlRed, Color(0xFFFF6B5B), UdlRedDark)
                                    )
                                )
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            UdlRed.copy(alpha = 0.06f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Quick Download",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "Paste any video URL to save in Chrome",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = UdlRed.copy(alpha = 0.13f),
                                        border = BorderStroke(1.dp, UdlRed.copy(alpha = 0.25f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Bolt,
                                                contentDescription = null,
                                                tint = UdlRed,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Auto",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = UdlRed
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = quickUrl,
                                    onValueChange = {
                                        quickUrl = it
                                        inlineError = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quick_link_input"),
                                    placeholder = {
                                        Text(
                                            text = "Paste YouTube, TikTok, FB or IG link...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingIcon = {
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
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            IconButton(
                                                onClick = {
                                                    val clip = MediaSaver.readClipboard(context)
                                                    if (!clip.isNullOrBlank()) {
                                                        quickUrl = clip
                                                        inlineError = null
                                                    }
                                                },
                                                modifier = Modifier.testTag("quick_link_paste_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentPaste,
                                                    contentDescription = "Paste link",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = { submitQuickUrl() }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )

                                AnimatedVisibility(
                                    visible = detectedTool != null || inlineError != null,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    if (detectedTool != null) {
                                        val spec = ApiToolCatalog.getSpec(detectedTool)
                                        Row(
                                            modifier = Modifier.padding(top = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = toolIconFor(detectedTool),
                                                contentDescription = null,
                                                tint = spec.accentColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${spec.title} detected",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = EmeraldSuccess
                                            )
                                        }
                                    } else if (inlineError != null) {
                                        Text(
                                            text = inlineError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ErrorRed,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .bounceClick(scaleDown = 0.97f, onClick = { submitQuickUrl() })
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(UdlRed, UdlRedDark)
                                            )
                                        )
                                        .testTag("quick_download_button"),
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
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Download Now",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Refined 3x2 SaaS Bento Platform Grid
            item(key = "platforms_grid") {
                StaggeredEntrance(index = 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Video Platforms")
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            platformItems.chunked(3).forEach { rowItems ->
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
            }

            // 3. Number Info Spotlight Banner
            item(key = "number_spotlight") {
                StaggeredEntrance(index = 2) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick(scaleDown = 0.97f, onClick = onOpenNumberTab)
                            .testTag("home_number_lookup_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    AccentNumberInfo.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                )
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            AccentNumberInfo.copy(alpha = 0.10f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(AccentNumberInfo.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneInTalk,
                                    contentDescription = null,
                                    tint = AccentNumberInfo,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Number Info Lookup",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Caller name, SIM operator, WhatsApp & Telegram",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AccentNumberInfo,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 4. YouTube Studio Utilities
            item(key = "yt_utilities") {
                StaggeredEntrance(index = 3) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "YouTube Studio")
                        GroupedToolSection(
                            tools = youtubeUtilities,
                            onToolClick = { spec -> onToolClick(spec.id) }
                        )
                    }
                }
            }

            // 5. Recent Activity
            if (uiState.recentRuns.isNotEmpty()) {
                item(key = "recent_runs") {
                    StaggeredEntrance(index = 4) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionLabel(text = "Recent")
                            RecentActivityList(
                                items = uiState.recentRuns.take(5),
                                onItemClick = { onToolClick(it.toolId) }
                            )
                        }
                    }
                }
            }

            // 6. Quiet Developer Footer
            item(key = "footer") {
                Text(
                    text = "Unique DL  •  Developed by Sajjad Sordar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 10.dp)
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
        fontWeight = FontWeight.SemiBold,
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
