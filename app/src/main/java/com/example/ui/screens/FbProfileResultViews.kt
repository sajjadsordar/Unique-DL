package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.widget.Toast
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.FbAccountType
import com.example.data.model.FbBatchResultItem
import com.example.data.model.FbInputValidator
import com.example.data.model.FbProfileData
import com.example.data.model.FbProfileResponse
import com.example.data.network.FbImageLoaderHelper
import com.example.ui.components.SaasCard
import com.example.ui.theme.AccentFacebook
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.util.MediaSaver
import kotlinx.coroutines.launch

/**
 * Renders either:
 * - STATE A: Public Profile card (header, stats, non-null About rows, >10 / ≤10 Photo Grid)
 * - STATE B: Restricted / Limited Info card (amber notice banner + only public fields, no unlock CTA)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FbProfileResultCard(
    response: FbProfileResponse,
    onOpenPhoto: (url: String, label: String) -> Unit,
    onRefresh: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val data = response.data ?: return
    val context = LocalContext.current
    val fbImageLoader = remember(context) { FbImageLoaderHelper.getImageLoader(context) }
    var showPrivateFields by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // STATE B Banner when account_type is restricted OR >60% of About fields are null
        if (response.isLimitedInfoState) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BrandAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fb_limited_info_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Limited public info",
                        tint = BrandAmber,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (response.accountType == FbAccountType.RESTRICTED) {
                                "Restricted Profile"
                            } else {
                                "Limited Public Information"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "This account has limited public information. Only the information shown below is publicly available.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 1. Hero Header Card (Cover Photo + Overlapping HD Profile Pic + Identity + Stats)
        SaasCard(cornerRadius = 24.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                ) {
                    // Cover Photo (HD)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(138.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0F172A), AccentFacebook.copy(alpha = 0.65f))
                                )
                            )
                            .then(
                                if (!data.coverPhoto.isNullOrBlank()) {
                                    Modifier.clickable { onOpenPhoto(data.coverPhoto, "Cover Photo (HD)") }
                                } else Modifier
                            )
                    ) {
                        if (!data.coverPhoto.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = FbImageLoaderHelper.buildRequest(context, data.coverPhoto),
                                imageLoader = fbImageLoader,
                                contentDescription = "Facebook Cover Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                loading = {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                error = {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Cover unavailable",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                            )
                        }
                        // Status pills overlay on top-right
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FbMetaPill(
                                text = if (response.accountType == FbAccountType.PUBLIC) "Public" else "Restricted",
                                bg = if (response.accountType == FbAccountType.PUBLIC) EmeraldSuccess else BrandAmber
                            )
                            if (response.meta.cached) {
                                FbMetaPill(text = "Cached", bg = Color(0xFF334155))
                            }
                            if (response.meta.usedCookie) {
                                FbMetaPill(text = "Cookie", bg = AccentFacebook)
                            }
                        }
                    }

                    // Circular overlapping HD Profile Picture
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp)
                            .size(86.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .then(
                                if (!data.profilePic.isNullOrBlank()) {
                                    Modifier.clickable { onOpenPhoto(data.profilePic, "Profile Picture (HD)") }
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!data.profilePic.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = FbImageLoaderHelper.buildRequest(context, data.profilePic),
                                imageLoader = fbImageLoader,
                                contentDescription = "Facebook Profile Picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                loading = {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            color = AccentFacebook,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                error = {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = "Profile picture unavailable",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                }
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "No profile picture",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    if (onRefresh != null) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp)
                                .testTag("fb_profile_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh profile",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Identity Info Block
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = data.name ?: "Name Not Public",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!data.username.isNullOrBlank()) {
                            FbIdentityChip(
                                icon = Icons.Rounded.AlternateEmail,
                                label = data.username,
                                onClick = { MediaSaver.copyToClipboard(context, "Username", data.username) }
                            )
                        }
                        if (!data.userId.isNullOrBlank()) {
                            FbIdentityChip(
                                icon = Icons.Rounded.ContentCopy,
                                label = "ID: ${data.userId}",
                                onClick = { MediaSaver.copyToClipboard(context, "Facebook ID", data.userId) }
                            )
                        }
                        if (!data.category.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = AccentFacebook.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = data.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentFacebook,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (!data.bio.isNullOrBlank()) {
                        Text(
                            text = data.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    // Stats Row (hide any null stat!)
                    if (data.hasAnyStats()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            data.followers?.takeIf { it.isNotBlank() }?.let {
                                FbStatCell(value = it, label = "Followers")
                            }
                            data.following?.takeIf { it.isNotBlank() }?.let {
                                FbStatCell(value = it, label = "Following")
                            }
                            data.likes?.takeIf { it.isNotBlank() }?.let {
                                FbStatCell(value = it, label = "Likes")
                            }
                            data.talkingAbout?.takeIf { it.isNotBlank() }?.let {
                                FbStatCell(value = it, label = "Talking")
                            }
                        }
                    }

                    // Source Indicator
                    Text(
                        text = when (response.meta.source) {
                            "direct_multi_source" -> "Source: Direct multi-source (on-device, ${if (response.meta.usedCookie) "with saved cookie" else "public guest"})"
                            "public_og_preview" -> "Source: Public OpenGraph preview"
                            else -> "Source: HTTPS backend (${if (response.meta.usedCookie) "with session cookie" else "guest mode"})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        // 2. About Section — ONLY non-null fields shown!
        val aboutRows = remember(data) { buildAboutRows(data) }
        if (aboutRows.isNotEmpty()) {
            SaasCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = AccentFacebook,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Public About Information",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    aboutRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = row.icon,
                                contentDescription = row.label,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = row.value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (idx < aboutRows.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        }
                    }

                    val favEntries = data.favorites.nonNullEntries()
                    if (favEntries.isNotEmpty()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                        Text(
                            text = "Favorites",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            favEntries.forEach { (k, v) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "$k: $v",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Photos Grid (Exact >10 / ≤10 rule + HD profile pic & cover always first)
        if (data.hasAnyPhotos()) {
            FbPhotosSectionCard(data = data, onOpenPhoto = onOpenPhoto)
        }

        // 4. Collapsible Private / Not Set note (NO empty rows, NO unlock button!)
        if (response.restrictedFields.isNotEmpty()) {
            SaasCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPrivateFields = !showPrivateFields }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("fb_restricted_fields_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Private fields",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Private or not set (${response.restrictedFields.size} fields)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showPrivateFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showPrivateFields) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = showPrivateFields) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            response.restrictedFields.forEach { field ->
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = "🔒 ${FbInputValidator.prettifyRestrictedField(field)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
private fun FbPhotosSectionCard(
    data: FbProfileData,
    onOpenPhoto: (url: String, label: String) -> Unit
) {
    val leadPhotos = remember(data.profilePic, data.coverPhoto) {
        buildList {
            data.profilePic?.takeIf { it.isNotBlank() }?.let { add(it to "Profile HD") }
            data.coverPhoto?.takeIf { it.isNotBlank() }?.let { add(it to "Cover HD") }
        }
    }

    SaasCard(cornerRadius = 22.dp) {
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
                Text(
                    text = "Public Photos",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (data.totalUploadedFound > 0) {
                    Text(
                        text = "${data.totalUploadedFound} uploaded found",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentFacebook
                    )
                }
            }

            if (leadPhotos.isNotEmpty()) {
                FbPhotoRowGrid(
                    items = leadPhotos,
                    columns = 2,
                    aspectRatio = 1.45f,
                    onOpenPhoto = onOpenPhoto
                )
            }

            // Spec rule: if total > 10 -> show Latest 5 & First 5 groups; else -> all selected_uploaded_photos
            if (data.totalUploadedFound > 10 &&
                (data.latest5Uploaded.isNotEmpty() || data.first5Uploaded.isNotEmpty())
            ) {
                if (data.latest5Uploaded.isNotEmpty()) {
                    Text(
                        text = "Latest ${data.latest5Uploaded.size} Uploaded",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FbPhotoRowGrid(
                        items = data.latest5Uploaded.mapIndexed { i, url -> url to "Latest #${i + 1}" },
                        columns = 3,
                        aspectRatio = 1f,
                        onOpenPhoto = onOpenPhoto
                    )
                }
                if (data.first5Uploaded.isNotEmpty()) {
                    Text(
                        text = "First ${data.first5Uploaded.size} Uploaded",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FbPhotoRowGrid(
                        items = data.first5Uploaded.mapIndexed { i, url -> url to "First #${i + 1}" },
                        columns = 3,
                        aspectRatio = 1f,
                        onOpenPhoto = onOpenPhoto
                    )
                }
            } else if (data.selectedUploadedPhotos.isNotEmpty()) {
                Text(
                    text = "Uploaded Photos (${data.selectedUploadedPhotos.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FbPhotoRowGrid(
                    items = data.selectedUploadedPhotos.mapIndexed { i, url -> url to "Photo #${i + 1}" },
                    columns = 3,
                    aspectRatio = 1f,
                    onOpenPhoto = onOpenPhoto
                )
            }
        }
    }
}

@Composable
private fun FbPhotoRowGrid(
    items: List<Pair<String, String>>,
    columns: Int,
    aspectRatio: Float,
    onOpenPhoto: (url: String, label: String) -> Unit
) {
    val context = LocalContext.current
    val fbImageLoader = remember(context) { FbImageLoaderHelper.getImageLoader(context) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (url, label) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(aspectRatio)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onOpenPhoto(url, label) }
                    ) {
                        SubcomposeAsyncImage(
                            model = FbImageLoaderHelper.buildRequest(context, url),
                            imageLoader = fbImageLoader,
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = AccentFacebook,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            error = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Failed to load image",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun FbBatchItemCard(
    item: FbBatchResultItem,
    onClick: () -> Unit
) {
    val ok = item.result.success && item.result.data != null
    val data = item.result.data
    SaasCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = ok, onClick = onClick),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (ok && !data?.profilePic.isNullOrBlank()) {
                    val context = LocalContext.current
                    val fbImageLoader = remember(context) { FbImageLoaderHelper.getImageLoader(context) }
                    SubcomposeAsyncImage(
                        model = FbImageLoaderHelper.buildRequest(context, data?.profilePic!!),
                        imageLoader = fbImageLoader,
                        contentDescription = data.name ?: "Profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = AccentFacebook,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    )
                } else {
                    Icon(
                        imageVector = if (ok) Icons.Rounded.Person else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) AccentFacebook else ErrorRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (ok) (data?.name ?: "Public Profile") else (item.result.errorReason?.userTitle ?: "Failed"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (ok) item.url else (item.result.errorMessage ?: item.url),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (ok) {
                FbMetaPill(
                    text = if (item.result.accountType == FbAccountType.PUBLIC) "Public" else "Limited",
                    bg = if (item.result.accountType == FbAccountType.PUBLIC) EmeraldSuccess else BrandAmber
                )
            } else {
                FbMetaPill(text = "Error", bg = ErrorRed)
            }
        }
    }
}

@Composable
fun FbFullscreenPhotoDialog(
    url: String,
    label: String,
    optionalCookie: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fbImageLoader = remember(context) { FbImageLoaderHelper.getImageLoader(context) }
    var isDownloading by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clickable(onClick = onDismiss)
        ) {
            SubcomposeAsyncImage(
                model = FbImageLoaderHelper.buildRequest(context, url),
                imageLoader = fbImageLoader,
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 72.dp),
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                },
                error = {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Failed to load",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Could not load full photo preview",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("fb_photo_viewer_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo viewer",
                        tint = Color.White
                    )
                }
            }

            // Bottom Action Bar: Download HD + Copy Link
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (isDownloading) return@Button
                        isDownloading = true
                        scope.launch {
                            val bmp = FbImageLoaderHelper.downloadBitmap(url, optionalCookie)
                            val uri = if (bmp != null) {
                                val safePrefix = label.lowercase(java.util.Locale.US)
                                    .replace(Regex("[^a-z0-9]+"), "_")
                                    .trim('_')
                                    .ifBlank { "fb_photo" }
                                MediaSaver.saveBitmapToGallery(
                                    context = context,
                                    bitmap = bmp,
                                    filenamePrefix = "FB_$safePrefix"
                                )
                            } else null
                            isDownloading = false
                            val msg = if (uri != null) {
                                "Saved HD photo to Gallery (Pictures/UniqueDL)"
                            } else {
                                "Could not download photo — link may be expired"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("fb_photo_download_btn")
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download HD photo",
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download HD", fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { MediaSaver.copyToClipboard(context, "Photo URL", url) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("fb_photo_copy_url_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy image link",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FbServerSettingsDialog(
    currentUrl: String,
    urlError: String?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(currentUrl) { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Dns,
                contentDescription = null,
                tint = AccentFacebook
            )
        },
        title = { Text("HTTPS Backend Server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Point to your deployed Python FastAPI backend (HTTPS only) for /api/fb/profile, /api/fb/batch, and /api/fb/health. Leave empty to use Guest Public OpenGraph Preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Backend Base URL") },
                    placeholder = { Text("https://your-fb-api.example.com") },
                    singleLine = true,
                    isError = urlError != null,
                    supportingText = urlError?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fb_backend_url_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                modifier = Modifier.testTag("fb_save_backend_url_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun FbDisclaimerDialog(
    onClearCache: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = BrandAmber
            )
        },
        title = { Text("Public Data & Privacy Notice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "This app only shows publicly available information. It does not bypass privacy settings, does not scrape friends-only content of non-friends, and does not provide any unlock mechanism.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Optional cookies (c_user, xs) are never saved to disk or logged. They are held only in memory for your current request and sent strictly over HTTPS. Never share your xs session key.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "If you believe a profile link or result is being misused, please discontinue lookup and clear your local cache below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got it")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    onClearCache()
                    onDismiss()
                }
            ) {
                Text("Clear Cache")
            }
        }
    )
}

private data class AboutDisplayRow(
    val icon: ImageVector,
    val label: String,
    val value: String
)

private fun buildAboutRows(data: FbProfileData): List<AboutDisplayRow> = buildList {
    if (data.work.isNotEmpty()) {
        val text = data.work.joinToString("\n") { w ->
            listOf(w.position, w.employer).filter { it.isNotBlank() }.joinToString(" at ")
        }
        add(AboutDisplayRow(Icons.Rounded.Work, "Work", text))
    }
    if (data.education.isNotEmpty()) {
        val text = data.education.joinToString("\n") { e ->
            listOf(e.degree, e.concentration, e.school).filter { it.isNotBlank() }.joinToString(" • ")
        }
        add(AboutDisplayRow(Icons.Rounded.School, "Education", text))
    }
    data.currentCity?.let { add(AboutDisplayRow(Icons.Rounded.LocationCity, "Current City", it)) }
    data.hometown?.let { add(AboutDisplayRow(Icons.Rounded.Home, "Hometown", it)) }
    data.address?.let { add(AboutDisplayRow(Icons.Rounded.Home, "Address", it)) }
    data.birthday?.let { add(AboutDisplayRow(Icons.Rounded.Cake, "Birthday", it)) }
    data.gender?.let { add(AboutDisplayRow(Icons.Rounded.Person, "Gender", it)) }
    data.relationshipStatus?.let { add(AboutDisplayRow(Icons.Rounded.Favorite, "Relationship", it)) }
    data.religion?.let { add(AboutDisplayRow(Icons.Rounded.Public, "Religion", it)) }
    data.politicalViews?.let { add(AboutDisplayRow(Icons.Rounded.Public, "Political Views", it)) }
    if (data.languages.isNotEmpty()) {
        add(AboutDisplayRow(Icons.Rounded.Language, "Languages", data.languages.joinToString(", ")))
    }
    if (data.otherNames.isNotEmpty()) {
        add(AboutDisplayRow(Icons.Rounded.Person, "Other Names", data.otherNames.joinToString(", ")))
    }
    data.quotes?.let { add(AboutDisplayRow(Icons.Rounded.FormatQuote, "Favorite Quotes", it)) }
    data.website?.let { add(AboutDisplayRow(Icons.Rounded.Link, "Website", it)) }
    data.email?.let { add(AboutDisplayRow(Icons.Rounded.Email, "Email", it)) }
    data.phone?.let { add(AboutDisplayRow(Icons.Rounded.Phone, "Phone", it)) }
}

@Composable
private fun FbIdentityChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FbStatCell(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FbMetaPill(text: String, bg: Color) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bg.copy(alpha = 0.92f)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
