package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiToolId
import com.example.data.model.ApiToolSpec

/**
 * Authentic brand icon badge (vibrant brand gradient fill + crisp symbol)
 * for instant visual recognition and flagship consumer polish.
 */
@Composable
fun BrandIconBadge(
    toolId: ApiToolId,
    accentColor: Color,
    sizeDp: Int = 44,
    iconSizeDp: Int = 22,
    cornerDp: Int = 13,
    modifier: Modifier = Modifier
) {
    val bgBrush = remember(toolId, accentColor) {
        when (toolId) {
            ApiToolId.INSTAGRAM_DL -> Brush.linearGradient(
                listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
            )
            ApiToolId.TIKTOK_DL -> Brush.linearGradient(
                listOf(Color(0xFF101828), Color(0xFF1E293B))
            )
            ApiToolId.FACEBOOK_DL -> Brush.linearGradient(
                listOf(Color(0xFF2585FF), Color(0xFF1360D1))
            )
            ApiToolId.YT_VIDEO_DL, ApiToolId.YT_THUMBNAIL, ApiToolId.YT_BANNER,
            ApiToolId.YT_LIVE_SUBS, ApiToolId.YT_MONETIZATION, ApiToolId.YT_TITLE_DESC -> Brush.linearGradient(
                listOf(Color(0xFFFF2626), Color(0xFFCC0000))
            )
            ApiToolId.PINTEREST_DL -> Brush.linearGradient(
                listOf(Color(0xFFEF1A3B), Color(0xFFB8001C))
            )
            ApiToolId.X_TWITTER_DL -> Brush.linearGradient(
                listOf(Color(0xFF1F2937), Color(0xFF0F172A))
            )
            ApiToolId.NUMBER_INFO -> Brush.linearGradient(
                listOf(Color(0xFF10B981), Color(0xFF059669))
            )
        }
    }
    val iconTint = if (toolId == ApiToolId.TIKTOK_DL) Color(0xFF25F4EE) else Color.White

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = toolIconFor(toolId),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

/**
 * Spacious 2-column Bento platform card with subtle GPU brand glow,
 * vibrant icon badge, clear label, and format caption (zero lag).
 */
@Composable
fun PlatformShortcutTile(
    spec: ApiToolSpec,
    label: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glowColor = spec.accentColor
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("platform_tile_${spec.id.routeKey}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.13f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.14f, size.height * 0.5f),
                            radius = size.width * 0.65f
                        )
                    )
                }
                .padding(horizontal = 13.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandIconBadge(
                toolId = spec.id,
                accentColor = spec.accentColor,
                sizeDp = 42,
                iconSizeDp = 21,
                cornerDp = 12
            )
            Spacer(modifier = Modifier.width(11.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean grouped studio list card with hairline border and inset dividers.
 */
@Composable
fun GroupedToolSection(
    tools: List<ApiToolSpec>,
    onToolClick: (ApiToolSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(modifier = modifier) {
        tools.forEachIndexed { index, spec ->
            GroupedToolRow(
                spec = spec,
                onClick = { onToolClick(spec) }
            )
            if (index < tools.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

/**
 * Clean studio tool row with vibrant brand icon badge and native ripple.
 */
@Composable
fun GroupedToolRow(
    spec: ApiToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("tool_row_${spec.id.routeKey}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandIconBadge(
            toolId = spec.id,
            accentColor = spec.accentColor,
            sizeDp = 40,
            iconSizeDp = 20,
            cornerDp = 12
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = spec.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}
