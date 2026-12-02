package com.example.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ApiToolId
import com.example.data.model.ApiToolSpec

/**
 * Authentic rounded squircle brand badge using original platform vector logos.
 */
@Composable
fun BrandIconBadge(
    toolId: ApiToolId,
    accentColor: Color,
    sizeDp: Int = 44,
    iconSizeDp: Int = 24,
    cornerDp: Int = 14,
    modifier: Modifier = Modifier
) {
    val bgBrush = remember(toolId, accentColor) {
        when (toolId) {
            ApiToolId.INSTAGRAM_DL -> Brush.linearGradient(
                listOf(
                    Color(0xFFFFDC80),
                    Color(0xFFF56040),
                    Color(0xFFE1306C),
                    Color(0xFF833AB4),
                    Color(0xFF405DE6)
                )
            )
            ApiToolId.TIKTOK_DL -> Brush.linearGradient(
                listOf(Color(0xFF0A0A0E), Color(0xFF14141C))
            )
            ApiToolId.FACEBOOK_DL -> Brush.linearGradient(
                listOf(Color(0xFF1877F2), Color(0xFF1464D1))
            )
            ApiToolId.YT_VIDEO_DL, ApiToolId.YT_THUMBNAIL, ApiToolId.YT_BANNER,
            ApiToolId.YT_LIVE_SUBS, ApiToolId.YT_MONETIZATION, ApiToolId.YT_TITLE_DESC -> Brush.linearGradient(
                listOf(Color(0xFFFF0000), Color(0xFFDC0000))
            )
            ApiToolId.PINTEREST_DL -> Brush.linearGradient(
                listOf(Color(0xFFE60023), Color(0xFFBD081C))
            )
            ApiToolId.X_TWITTER_DL -> Brush.linearGradient(
                listOf(Color(0xFF0A0A0D), Color(0xFF181A20))
            )
            ApiToolId.NUMBER_INFO -> Brush.linearGradient(
                listOf(Color(0xFF10B981), Color(0xFF047857))
            )
        }
    }

    val brandDrawableRes = when (toolId) {
        ApiToolId.YT_VIDEO_DL, ApiToolId.YT_THUMBNAIL, ApiToolId.YT_BANNER,
        ApiToolId.YT_LIVE_SUBS, ApiToolId.YT_MONETIZATION, ApiToolId.YT_TITLE_DESC -> R.drawable.ic_brand_youtube
        ApiToolId.TIKTOK_DL -> R.drawable.ic_brand_tiktok
        ApiToolId.INSTAGRAM_DL -> R.drawable.ic_brand_instagram
        ApiToolId.FACEBOOK_DL -> R.drawable.ic_brand_facebook
        ApiToolId.PINTEREST_DL -> R.drawable.ic_brand_pinterest
        ApiToolId.X_TWITTER_DL -> R.drawable.ic_brand_x
        ApiToolId.NUMBER_INFO -> null
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        if (brandDrawableRes != null) {
            Icon(
                painter = painterResource(id = brandDrawableRes),
                contentDescription = null,
                tint = if (toolId == ApiToolId.TIKTOK_DL) Color.Unspecified else Color.White,
                modifier = Modifier.size((iconSizeDp + 2).dp)
            )
        } else {
            Icon(
                imageVector = toolIconFor(toolId),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSizeDp.dp)
            )
        }
    }
}

/**
 * Clean 3-column App-Icon Launcher Tile (iOS / Revolut / OneUI flagship launcher style).
 */
@Composable
fun PlatformLauncherIcon(
    spec: ApiToolSpec,
    label: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .bouncyClickable(scaleDown = 0.94f, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag("platform_tile_${spec.id.routeKey}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        BrandIconBadge(
            toolId = spec.id,
            accentColor = spec.accentColor,
            sizeDp = 52,
            iconSizeDp = 25,
            cornerDp = 17
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean grouped list card with inset hairline dividers.
 */
@Composable
fun GroupedToolSection(
    tools: List<ApiToolSpec>,
    onToolClick: (ApiToolSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    SaasCard(modifier = modifier, cornerRadius = 22.dp) {
        tools.forEachIndexed { index, spec ->
            GroupedToolRow(
                spec = spec,
                onClick = { onToolClick(spec) }
            )
            if (index < tools.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/**
 * Clean list row with squircle brand badge and subtle chevron.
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
            sizeDp = 42,
            iconSizeDp = 20,
            cornerDp = 13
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp)
        )
    }
}
