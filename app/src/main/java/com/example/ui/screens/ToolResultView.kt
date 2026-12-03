package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ApiToolId
import com.example.data.model.KeyValueInfo
import com.example.data.model.MediaLink
import com.example.data.model.MediaType
import com.example.data.model.ToolExecutionState
import com.example.data.model.ToolResponseResult
import com.example.ui.components.InlineVideoPreviewPlayer
import com.example.ui.components.SaasCard
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.AccentNumberInfo
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.UdlRed
import com.example.util.MediaSaver

@Composable
fun ToolResultView(
    toolId: ApiToolId,
    state: ToolExecutionState,
    accentColor: Color,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (state) {
        is ToolExecutionState.Idle -> Unit

        is ToolExecutionState.Loading -> {
            SaasLoadingSkeleton(
                isNumberTool = toolId == ApiToolId.NUMBER_INFO,
                modifier = modifier
            )
        }

        is ToolExecutionState.Error -> {
            SaasCard(modifier = modifier.testTag("result_error")) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Could not complete request",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("result_retry_button")
                    ) {
                        Text("Try Again")
                    }
                }
            }
        }

        is ToolExecutionState.Success -> {
            val result = state.result
            when (toolId) {
                ApiToolId.NUMBER_INFO -> NumberInfoResultCard(result = result, modifier = modifier)
                ApiToolId.YT_THUMBNAIL, ApiToolId.YT_BANNER -> ImageDownloadResultCard(result = result, modifier = modifier)
                ApiToolId.YT_LIVE_SUBS -> LiveSubsResultCard(result = result, modifier = modifier)
                ApiToolId.YT_MONETIZATION -> MonetizationResultCard(result = result, modifier = modifier)
                ApiToolId.YT_TITLE_DESC -> TitleDescResultCard(result = result, modifier = modifier)
                else -> VideoDownloadResultCard(result = result, modifier = modifier)
            }
        }
    }
}

@Composable
private fun SaasLoadingSkeleton(
    isNumberTool: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("result_loading"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isNumberTool) {
            SaasCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShimmerBox(modifier = Modifier.size(64.dp), shape = CircleShape)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(20.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.32f).height(26.dp), shape = RoundedCornerShape(8.dp))
                }
            }
        } else {
            SaasCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.85f).height(16.dp))
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp))
                    }
                }
            }

            SaasCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    repeat(2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ShimmerBox(modifier = Modifier.size(40.dp), shape = RoundedCornerShape(11.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f).height(14.dp))
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.35f).height(12.dp))
                            }
                            ShimmerBox(modifier = Modifier.width(74.dp).height(36.dp), shape = RoundedCornerShape(10.dp))
                        }
                    }
                }
            }
        }
    }
}

private data class VideoStatItem(
    val icon: ImageVector,
    val value: String,
    val label: String,
    val tint: Color
)

@Composable
private fun VideoDownloadResultCard(
    result: ToolResponseResult,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewImage = result.imageUrls.firstOrNull()
    val downloadableLinks = remember(result.mediaLinks) {
        result.mediaLinks.filter { it.type != MediaType.IMAGE }
    }
    val primaryVideoUrl = remember(downloadableLinks) {
        downloadableLinks.firstOrNull { it.type == MediaType.VIDEO }?.url
    }

    val statsItems = remember(result) {
        buildList {
            result.likesCount?.let {
                add(VideoStatItem(Icons.Rounded.FavoriteBorder, it, "Likes", Color(0xFFF43F5E)))
            }
            result.commentsCount?.let {
                add(VideoStatItem(Icons.Rounded.ChatBubbleOutline, it, "Comments", Color(0xFF3B82F6)))
            }
            result.sharesCount?.let {
                add(VideoStatItem(Icons.Rounded.Share, it, "Shares", Color(0xFF10B981)))
            }
            result.viewsCount?.let {
                add(VideoStatItem(Icons.Rounded.Visibility, it, "Views", Color(0xFF8B5CF6)))
            }
        }
    }

    val hasMetadataBlock = !result.headline.isNullOrBlank() ||
        !result.authorName.isNullOrBlank() ||
        !result.captionText.isNullOrBlank() ||
        statsItems.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_download_result"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Inline Playable Video Preview + Title + Author + Engagement Stats + Caption Card
        if (primaryVideoUrl != null || !previewImage.isNullOrBlank() || hasMetadataBlock) {
            SaasCard(cornerRadius = 20.dp) {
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
                            contentDescription = result.headline ?: "Video preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!result.durationText.isNullOrBlank()) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = result.durationText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (hasMetadataBlock) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Title + Author
                        if (!result.headline.isNullOrBlank() || !result.authorName.isNullOrBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!result.headline.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = result.headline,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                MediaSaver.copyToClipboard(context, "Title", result.headline)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy title",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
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
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = result.authorName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Engagement Stats Row (Likes, Comments, Shares, Views — only if returned by API)
                        if (statsItems.isNotEmpty()) {
                            VideoStatsRow(stats = statsItems)
                        }

                        // Caption / Description (only if returned & distinct from title)
                        if (!result.captionText.isNullOrBlank()) {
                            CaptionBlock(
                                caption = result.captionText,
                                onCopy = { MediaSaver.copyToClipboard(context, "Caption", result.captionText) }
                            )
                        }
                    }
                }
            }
        }

        // 2. Download Options Card
        if (downloadableLinks.isNotEmpty()) {
            SaasCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Download Options",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val latencyLabel = remember(result.latencyMs) {
                        if (result.latencyMs >= 1000L) {
                            String.format(java.util.Locale.US, "%.1fs", result.latencyMs / 1000.0)
                        } else if (result.latencyMs > 0L) {
                            "${result.latencyMs}ms"
                        } else {
                            ""
                        }
                    }
                    val badgeText = remember(result.serverLabel, latencyLabel) {
                        listOfNotNull(
                            result.serverLabel?.takeIf { it.isNotBlank() },
                            latencyLabel.takeIf { it.isNotBlank() }
                        ).joinToString(" • ").ifBlank { "Chrome" }
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!result.serverLabel.isNullOrBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                downloadableLinks.forEachIndexed { index, media ->
                    DownloadOptionRow(
                        media = media,
                        onDownload = { MediaSaver.downloadViaChrome(context, media.url) },
                        onCopy = { MediaSaver.copyToClipboard(context, media.label, media.url) }
                    )
                    if (index < downloadableLinks.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        } else if (result.imageUrls.isNotEmpty()) {
            ImageDownloadResultCard(result = result)
        } else {
            SaasCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No downloadable video link found",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = result.descriptionText
                            ?: "Make sure the video is public and the full link was pasted correctly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (result.showRawInspector && result.rawResponse.isNotBlank()) {
            RawResponseAccordion(rawText = result.rawResponse)
        }
    }
}

@Composable
private fun VideoStatsRow(stats: List<VideoStatItem>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_stats_row"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            stats.forEach { stat ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = stat.icon,
                        contentDescription = stat.label,
                        tint = stat.tint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stat.value,
                        style = MaterialTheme.typography.titleSmall,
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

@Composable
private fun CaptionBlock(
    caption: String,
    onCopy: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val isLong = caption.length > 130

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_caption_block"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Caption",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Copy",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp)
            )
            if (isLong) {
                Text(
                    text = if (expanded) "Show less" else "Read more",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { expanded = !expanded }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun DownloadOptionRow(
    media: MediaLink,
    onDownload: () -> Unit,
    onCopy: () -> Unit
) {
    val isAudio = media.type == MediaType.AUDIO
    val icon = if (isAudio) Icons.Rounded.MusicNote else Icons.Rounded.Movie
    val iconAccent = if (isAudio) Color(0xFF8B5CF6) else UdlRed

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconAccent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconAccent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = media.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (media.quality.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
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
            modifier = Modifier.testTag("copy_media_url_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy download URL",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        Button(
            onClick = onDownload,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = UdlRed,
                contentColor = Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .height(38.dp)
                .testTag("download_media_chrome_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Save",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ImageDownloadResultCard(
    result: ToolResponseResult,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("image_download_result"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (result.imageUrls.isEmpty()) {
            SaasCard {
                Text(
                    text = result.descriptionText ?: "No images found for this link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            result.imageUrls.forEachIndexed { idx, url ->
                SaasCard(cornerRadius = 20.dp) {
                    AsyncImage(
                        model = url,
                        contentDescription = "Image ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { MediaSaver.downloadViaChrome(context, url) },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("download_image_chrome_$idx"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UdlRed,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Download in Chrome",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { MediaSaver.copyToClipboard(context, "Image URL", url) }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy image link",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (result.showRawInspector && result.rawResponse.isNotBlank()) {
            RawResponseAccordion(rawText = result.rawResponse)
        }
    }
}

@Composable
private fun LiveSubsResultCard(
    result: ToolResponseResult,
    modifier: Modifier = Modifier
) {
    SaasCard(modifier = modifier.testTag("live_subs_result"), cornerRadius = 20.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = result.headline ?: "YouTube Channel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = result.heroMetricValue ?: "—",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = result.heroMetricLabel ?: "Live Subscribers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonetizationResultCard(
    result: ToolResponseResult,
    modifier: Modifier = Modifier
) {
    val isMonetized = result.badgePositive == true
    val statusColor = if (isMonetized) EmeraldSuccess else ErrorRed

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monetization_result"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SaasCard(cornerRadius = 20.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isMonetized) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.headline ?: (result.badgeStatus ?: "Checked"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    if (!result.descriptionText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = result.descriptionText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (result.infoFields.isNotEmpty()) {
            InfoKeyValueCard(fields = result.infoFields)
        }
    }
}

@Composable
private fun TitleDescResultCard(
    result: ToolResponseResult,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statsItems = remember(result) {
        buildList {
            result.likesCount?.let {
                add(VideoStatItem(Icons.Rounded.FavoriteBorder, it, "Likes", Color(0xFFF43F5E)))
            }
            result.commentsCount?.let {
                add(VideoStatItem(Icons.Rounded.ChatBubbleOutline, it, "Comments", Color(0xFF3B82F6)))
            }
            result.sharesCount?.let {
                add(VideoStatItem(Icons.Rounded.Share, it, "Shares", Color(0xFF10B981)))
            }
            result.viewsCount?.let {
                add(VideoStatItem(Icons.Rounded.Visibility, it, "Views", Color(0xFF8B5CF6)))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("title_desc_result"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (statsItems.isNotEmpty()) {
            SaasCard(cornerRadius = 20.dp) {
                Box(modifier = Modifier.padding(12.dp)) {
                    VideoStatsRow(stats = statsItems)
                }
            }
        }

        if (!result.headline.isNullOrBlank()) {
            SaasCard(cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Video Title",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { MediaSaver.copyToClipboard(context, "Title", result.headline) }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                    Text(
                        text = result.headline,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!result.authorName.isNullOrBlank()) {
                        Text(
                            text = result.authorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!result.descriptionText.isNullOrBlank()) {
            SaasCard(cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Description",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(
                                onClick = { MediaSaver.copyToClipboard(context, "Description", result.descriptionText) }
                            ) {
                                Text("Copy")
                            }
                            IconButton(
                                onClick = {
                                    MediaSaver.shareText(
                                        context,
                                        result.headline ?: "YouTube Video",
                                        "${result.headline.orEmpty()}\n\n${result.descriptionText}".trim()
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = result.descriptionText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (result.headline.isNullOrBlank() && result.descriptionText.isNullOrBlank() && result.infoFields.isNotEmpty()) {
            InfoKeyValueCard(fields = result.infoFields)
        }
    }
}

@Composable
private fun NumberInfoResultCard(
    result: ToolResponseResult,
    modifier: Modifier = Modifier
) {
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("number_info_result"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(AccentNumberInfo.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AccentNumberInfo
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = callerName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = AccentNumberInfo.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SimCard,
                            contentDescription = null,
                            tint = AccentNumberInfo,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = simCompany,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentNumberInfo
                        )
                    }
                }

                if (phone.isNotBlank()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ContactQuickAction(
                            drawableRes = R.drawable.ic_brand_whatsapp,
                            label = "WhatsApp",
                            containerColor = Color(0xFF25D366),
                            iconTint = Color.White,
                            testTag = "number_whatsapp_button",
                            onClick = { MediaSaver.openWhatsAppChat(context, phone) }
                        )
                        ContactQuickAction(
                            drawableRes = R.drawable.ic_brand_telegram,
                            label = "Telegram",
                            containerColor = Color(0xFF26A5E4),
                            iconTint = Color.White,
                            testTag = "number_telegram_button",
                            onClick = { MediaSaver.openTelegramByNumber(context, phone) }
                        )
                        ContactQuickAction(
                            icon = Icons.Rounded.Call,
                            label = "Call",
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            iconTint = MaterialTheme.colorScheme.primary,
                            testTag = "number_call_button",
                            onClick = { MediaSaver.dialNumber(context, phone) }
                        )
                        ContactQuickAction(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            testTag = "number_copy_button",
                            onClick = { MediaSaver.copyToClipboard(context, "Phone Number", phone) }
                        )
                    }
                }
            }
        }

        if (result.infoFields.isNotEmpty()) {
            InfoKeyValueCard(fields = result.infoFields)
        }
    }
}

@Composable
private fun ContactQuickAction(
    label: String,
    containerColor: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    drawableRes: Int? = null
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            when {
                drawableRes != null -> Icon(
                    painter = painterResource(id = drawableRes),
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoKeyValueCard(
    fields: List<KeyValueInfo>,
    modifier: Modifier = Modifier
) {
    SaasCard(modifier = modifier, cornerRadius = 20.dp) {
        fields.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.key,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.38f)
                )
                Text(
                    text = item.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (item.isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.62f)
                )
            }
            if (index < fields.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun RawResponseAccordion(rawText: String) {
    var expanded by remember { mutableStateOf(false) }

    SaasCard(cornerRadius = 14.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Server Response Details",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Toggle details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            Text(
                text = rawText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            )
        }
    }
}
