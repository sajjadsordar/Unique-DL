package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Panorama
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.ApiToolId

fun toolIconFor(toolId: ApiToolId): ImageVector = when (toolId) {
    ApiToolId.YT_BANNER -> Icons.Rounded.Panorama
    ApiToolId.YT_THUMBNAIL -> Icons.Rounded.Image
    ApiToolId.YT_LIVE_SUBS -> Icons.Rounded.Group
    ApiToolId.YT_VIDEO_DL -> Icons.Rounded.DownloadForOffline
    ApiToolId.YT_MONETIZATION -> Icons.Rounded.MonetizationOn
    ApiToolId.YT_TITLE_DESC -> Icons.Rounded.Description
    ApiToolId.TIKTOK_DL -> Icons.Rounded.MusicNote
    ApiToolId.INSTAGRAM_DL -> Icons.Rounded.CameraAlt
    ApiToolId.FACEBOOK_DL -> Icons.Rounded.Public
    ApiToolId.PINTEREST_DL -> Icons.Rounded.PushPin
    ApiToolId.X_TWITTER_DL -> Icons.Rounded.AlternateEmail
    ApiToolId.NUMBER_INFO -> Icons.Rounded.PhoneInTalk
}
