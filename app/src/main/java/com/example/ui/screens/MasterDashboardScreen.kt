package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.MasterUiState
import com.example.util.MediaSaver

@Composable
fun MasterDashboardScreen(
    uiState: MasterUiState,
    onToolClick: (ApiToolId) -> Unit,
    onQuickDownload: (ApiToolId, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    var quickUrl by rememberSaveable { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    val detectedTool = remember(quickUrl) {
        if (quickUrl.isBlank()) null else ResponseParser.detectToolFromUrl(quickUrl)
    }

    val platformShortcuts = remember {
        listOf(
            ApiToolCatalog.getSpec(ApiToolId.YT_VIDEO_DL) to "YouTube",
            ApiToolCatalog.getSpec(ApiToolId.TIKTOK_DL) to "TikTok",
            ApiToolCatalog.getSpec(ApiToolId.FACEBOOK_DL) to "Facebook",
            ApiToolCatalog.getSpec(ApiToolId.INSTAGRAM_DL) to "Instagram",
            ApiToolCatalog.getSpec(ApiToolId.PINTEREST_DL) to "Pinterest",
            ApiToolCatalog.getSpec(ApiToolId.X_TWITTER_DL) to "X / Twitter"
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
            inlineError = "Link not recognized. Choose a platform below."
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Direct Universal Link Downloader Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Paste video link",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "YouTube, TikTok, Facebook, Instagram, Pinterest, or X",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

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
                                    text = "https://...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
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
                                            contentDescription = "Paste from clipboard",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { submitQuickUrl() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )

                        if (detectedTool != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Detected: ${ApiToolCatalog.getSpec(detectedTool).title}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = EmeraldSuccess
                            )
                        } else if (inlineError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = inlineError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { submitQuickUrl() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_download_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Download",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 2. Supported Video Platforms (Clean 3x2 native icon grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = "Platforms")
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            platformShortcuts.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    rowItems.forEach { (spec, shortName) ->
                                        PlatformShortcutTile(
                                            spec = spec,
                                            label = shortName,
                                            onClick = { onToolClick(spec.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. YouTube Utilities (Grouped native list)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = "YouTube Utilities")
                    GroupedToolSection(
                        tools = youtubeUtilities,
                        onToolClick = { spec -> onToolClick(spec.id) }
                    )
                }
            }

            // 4. Recent Activity (Only appears once user has run something)
            if (uiState.recentRuns.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Recent")
                        RecentActivityList(
                            items = uiState.recentRuns.take(5),
                            onItemClick = { onToolClick(it.toolId) }
                        )
                    }
                }
            }

            // 5. Quiet native developer credit footer
            item {
                Text(
                    text = "Unique DL  •  Developed by Sajjad Sordar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp)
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}
