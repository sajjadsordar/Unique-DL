package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FbBatchResultItem
import com.example.data.model.FbErrorReason
import com.example.ui.components.SaasCard
import com.example.ui.theme.AccentFacebook
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.FbBatchState
import com.example.ui.viewmodel.FbLookupState
import com.example.ui.viewmodel.FbProfileUiState
import com.example.ui.viewmodel.FbViewerMode
import com.example.util.MediaSaver

/**
 * Facebook Profile Info Viewer screen:
 * - Single profile lookup & Batch (≤20 URLs) mode
 * - Optional HTTPS Python FastAPI backend integration (/api/fb/profile, /api/fb/batch, /api/fb/health)
 * - Direct Guest Public OpenGraph preview fallback when backend URL isn't set
 * - Optional strictly in-memory user cookie with clear `xs` security warning & masking
 * - State A (Public Profile) & State B (Restricted / Limited Info) views
 * - Compliance disclaimer & report-abuse footer
 */
@Composable
fun FbProfileViewerScreen(
    uiState: FbProfileUiState,
    onBack: () -> Unit,
    onSetMode: (FbViewerMode) -> Unit,
    onSingleUrlChange: (String) -> Unit,
    onBatchUrlsChange: (String) -> Unit,
    onToggleCookiePanel: () -> Unit,
    onCookieChange: (String) -> Unit,
    onSaveCookie: () -> Unit,
    onClearCookie: () -> Unit,
    onOpenServerDialog: () -> Unit,
    onCloseServerDialog: () -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onCheckHealth: () -> Unit,
    onOpenDisclaimer: () -> Unit,
    onCloseDisclaimer: () -> Unit,
    onClearCache: () -> Unit,
    onDismissNotice: () -> Unit,
    onFetchSingle: (forceRefresh: Boolean) -> Unit,
    onFetchPublicPreview: () -> Unit,
    onFetchBatch: () -> Unit,
    onOpenBatchDetail: (FbBatchResultItem) -> Unit,
    onCloseBatchDetail: () -> Unit,
    onOpenPhoto: (url: String, label: String) -> Unit,
    onClosePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    BackHandler(enabled = uiState.selectedBatchDetail != null) {
        onCloseBatchDetail()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 1. Compact Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (uiState.selectedBatchDetail != null) onCloseBatchDetail() else onBack()
                    },
                    modifier = Modifier.testTag("fb_viewer_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (uiState.selectedBatchDetail != null) "Batch Profile Detail" else "FB Profile Info Viewer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Public info only • Respects privacy settings",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onOpenServerDialog,
                    modifier = Modifier.testTag("fb_server_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = "Backend server settings",
                        tint = if (uiState.backendBaseUrl.isNotBlank()) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )

        // 2. Scrollable Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .testTag("fb_viewer_list"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val detailItem = uiState.selectedBatchDetail
                if (detailItem != null) {
                    item(key = "batch_detail_view") {
                        FbProfileResultCard(
                            response = detailItem.result,
                            onOpenPhoto = onOpenPhoto
                        )
                    }
                    item(key = "batch_detail_back") {
                        OutlinedButton(
                            onClick = onCloseBatchDetail,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Back to Batch Results")
                        }
                    }
                } else {
                    // Compliance disclaimer banner (always visible as requested)
                    item(key = "compliance_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AccentFacebook.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, AccentFacebook.copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Privacy notice",
                                    tint = AccentFacebook,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "This app only shows publicly available information. It does not bypass privacy settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Backend Server Status Strip
                    item(key = "server_status_strip") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenServerDialog)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val hasBackend = uiState.backendBaseUrl.isNotBlank()
                                val healthy = uiState.healthResult?.isHealthy == true
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                healthy -> EmeraldSuccess
                                                hasBackend -> BrandAmber
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            }
                                        )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (hasBackend) "Custom HTTPS Backend" else "Guest Public Preview Mode",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = uiState.healthResult?.message
                                            ?: if (hasBackend) uiState.backendBaseUrl else "Tap to connect your FastAPI backend URL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (hasBackend) {
                                    Surface(
                                        onClick = onCheckHealth,
                                        enabled = !uiState.isCheckingHealth,
                                        shape = RoundedCornerShape(9.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.testTag("fb_health_check_btn")
                                    ) {
                                        if (uiState.isCheckingHealth) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = AccentFacebook,
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                                    .size(14.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "Ping",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = AccentFacebook,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Mode Switcher (Single | Batch ≤20)
                    item(key = "mode_switcher") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FbModeTab(
                                label = "Single Profile",
                                icon = Icons.Rounded.PersonSearch,
                                selected = uiState.mode == FbViewerMode.SINGLE,
                                onClick = { onSetMode(FbViewerMode.SINGLE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fb_mode_single")
                            )
                            FbModeTab(
                                label = "Batch (≤20)",
                                icon = Icons.Rounded.FormatListBulleted,
                                selected = uiState.mode == FbViewerMode.BATCH,
                                onClick = { onSetMode(FbViewerMode.BATCH) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fb_mode_batch")
                            )
                        }
                    }

                    // Input Card
                    item(key = "input_card") {
                        SaasCard(cornerRadius = 22.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (uiState.mode == FbViewerMode.SINGLE) {
                                    Text(
                                        text = "Facebook Profile Link or User ID",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    OutlinedTextField(
                                        value = uiState.singleUrlInput,
                                        onValueChange = onSingleUrlChange,
                                        placeholder = { Text("https://facebook.com/username or profile.php?id=...") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        trailingIcon = {
                                            if (uiState.singleUrlInput.isNotEmpty()) {
                                                IconButton(onClick = { onSingleUrlChange("") }) {
                                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear URL")
                                                }
                                            } else {
                                                IconButton(onClick = {
                                                    val clip = MediaSaver.readClipboard(context)
                                                    if (!clip.isNullOrBlank()) onSingleUrlChange(clip)
                                                }) {
                                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL")
                                                }
                                            }
                                        },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = {
                                            keyboard?.hide()
                                            onFetchSingle(false)
                                        }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fb_single_url_input")
                                    )
                                    Button(
                                        onClick = {
                                            keyboard?.hide()
                                            onFetchSingle(false)
                                        },
                                        enabled = uiState.singleState !is FbLookupState.Loading,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentFacebook),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("fb_fetch_profile_btn")
                                    ) {
                                        if (uiState.singleState is FbLookupState.Loading) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Fetching public info…", fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (uiState.backendBaseUrl.isNotBlank()) "Extract Profile Info" else "Fetch Public Preview",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Batch Profile URLs (one per line, max 20)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    OutlinedTextField(
                                        value = uiState.batchUrlsInput,
                                        onValueChange = onBatchUrlsChange,
                                        placeholder = { Text("https://facebook.com/page1\nhttps://facebook.com/profile.php?id=100001") },
                                        minLines = 4,
                                        maxLines = 8,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fb_batch_urls_input")
                                    )
                                    Button(
                                        onClick = {
                                            keyboard?.hide()
                                            onFetchBatch()
                                        },
                                        enabled = uiState.batchState !is FbBatchState.Loading,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentFacebook),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("fb_fetch_batch_btn")
                                    ) {
                                        if (uiState.batchState is FbBatchState.Loading) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Processing batch…", fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Run Batch Lookup", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Text(
                                    text = "Supports /share/ links, usernames, profile.php?id= links, and numeric IDs. Tracking params (rdid, share_url, mibextid) are stripped automatically.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Collapsible Optional Session Cookie Card (Guest by default, strictly in-memory)
                    item(key = "cookie_card") {
                        SaasCard(cornerRadius = 18.dp) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onToggleCookiePanel)
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("fb_cookie_panel_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val serverCookieOn = uiState.healthResult?.serverCookieConfigured == true
                                    Icon(
                                        imageVector = Icons.Rounded.Cookie,
                                        contentDescription = "Session cookie",
                                        tint = when {
                                            serverCookieOn || uiState.isCookieSavedOnDevice -> EmeraldSuccess
                                            uiState.sessionCookieInput.isNotBlank() -> BrandAmber
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when {
                                                serverCookieOn -> "Server Cookie Active (Always On)"
                                                uiState.isCookieSavedOnDevice -> "Cookie Saved on Phone (Encrypted)"
                                                else -> "Optional Cookie (Save Once)"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (serverCookieOn && uiState.sessionCookieInput.isBlank()) {
                                                "Managed on backend .env — no cookie needed here"
                                            } else {
                                                uiState.maskedCookiePreview
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (uiState.showCookiePanel) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(visible = uiState.showCookiePanel) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = BrandAmber.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.4f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.WarningAmber,
                                                    contentDescription = "Cookie warning",
                                                    tint = BrandAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Your 'xs' cookie is a private session key — NEVER share it. Best option: set FB_COOKIE in your backend .env so you never need it on the phone. If saved here, it is encrypted with Android Keystore, excluded from cloud backups, never logged, and sent only over HTTPS.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = uiState.sessionCookieInput,
                                            onValueChange = onCookieChange,
                                            label = { Text("Your own cookie (c_user=...; xs=...)") },
                                            placeholder = { Text("Paste once & save, or keep FB_COOKIE on backend") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("fb_cookie_input")
                                        )
                                        if (uiState.sessionCookieInput.isNotBlank()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = onSaveCookie,
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("fb_save_cookie_btn")
                                                ) {
                                                    Text(
                                                        text = if (uiState.isCookieSavedOnDevice) "Update Saved" else "Save Always",
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = onClearCookie,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("fb_clear_cookie_btn")
                                                ) {
                                                    Text("Clear")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Transient status notice
                    if (!uiState.statusNotice.isNullOrBlank()) {
                        item(key = "status_notice") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EmeraldSuccess.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = uiState.statusNotice,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onDismissNotice,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Results Section
                    if (uiState.mode == FbViewerMode.SINGLE) {
                        when (val s = uiState.singleState) {
                            FbLookupState.Idle -> {
                                item(key = "single_empty") {
                                    FbEmptyStateCard(
                                        icon = Icons.Rounded.Public,
                                        title = "Ready to View Public Info",
                                        body = "Paste any public Facebook profile or page link above. Only publicly visible fields will be returned; private fields stay locked."
                                    )
                                }
                            }

                            FbLookupState.Loading -> {
                                item(key = "single_loading") {
                                    SaasCard(cornerRadius = 20.dp) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 32.dp, horizontal = 16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(color = AccentFacebook)
                                            Text(
                                                text = "Extracting publicly available info…",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            is FbLookupState.Success -> {
                                item(key = "single_result") {
                                    FbProfileResultCard(
                                        response = s.response,
                                        onOpenPhoto = onOpenPhoto,
                                        onRefresh = { onFetchSingle(true) }
                                    )
                                }
                            }

                            is FbLookupState.Error -> {
                                item(key = "single_error") {
                                    FbErrorStateCard(
                                        reason = s.reason,
                                        message = s.message,
                                        showCookieAction = s.reason == FbErrorReason.COOKIE_INVALID || s.reason == FbErrorReason.LOGIN_REQUIRED,
                                        showServerAction = s.reason == FbErrorReason.BACKEND_UNCONFIGURED,
                                        onCookieAction = onToggleCookiePanel,
                                        onServerAction = onOpenServerDialog,
                                        onDirectPreviewAction = if (uiState.backendBaseUrl.isNotBlank()) onFetchPublicPreview else null,
                                        onRetry = { onFetchSingle(true) }
                                    )
                                }
                            }
                        }
                    } else {
                        when (val b = uiState.batchState) {
                            FbBatchState.Idle -> {
                                item(key = "batch_empty") {
                                    FbEmptyStateCard(
                                        icon = Icons.Rounded.FormatListBulleted,
                                        title = "Batch Mode (Up to 20 URLs)",
                                        body = "Connect your deployed HTTPS FastAPI backend in Server Settings to fetch up to 20 public Facebook profile URLs in one request."
                                    )
                                }
                            }

                            FbBatchState.Loading -> {
                                item(key = "batch_loading") {
                                    SaasCard(cornerRadius = 20.dp) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(color = AccentFacebook)
                                            Text("Processing batch request…", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            is FbBatchState.Error -> {
                                item(key = "batch_error") {
                                    FbErrorStateCard(
                                        reason = b.reason,
                                        message = b.message,
                                        showCookieAction = b.reason == FbErrorReason.COOKIE_INVALID,
                                        showServerAction = b.reason == FbErrorReason.BACKEND_UNCONFIGURED,
                                        onCookieAction = onToggleCookiePanel,
                                        onServerAction = onOpenServerDialog,
                                        onDirectPreviewAction = null,
                                        onRetry = onFetchBatch
                                    )
                                }
                            }

                            is FbBatchState.Success -> {
                                item(key = "batch_summary") {
                                    val okCount = b.response.results.count { it.result.success }
                                    Text(
                                        text = "Batch Results: $okCount / ${b.response.total} succeeded (tap a profile to inspect)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                items(b.response.results, key = { it.url }) { item ->
                                    FbBatchItemCard(
                                        item = item,
                                        onClick = { onOpenBatchDetail(item) }
                                    )
                                }
                            }
                        }
                    }

                    // Compliance & Report Abuse Footer
                    item(key = "compliance_footer") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "This data is public  •  ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Privacy / Report abuse",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AccentFacebook,
                                modifier = Modifier
                                    .clickable(onClick = onOpenDisclaimer)
                                    .testTag("fb_report_abuse_footer")
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogs & Fullscreen Photo Viewer
    if (uiState.showServerDialog) {
        FbServerSettingsDialog(
            currentUrl = uiState.backendBaseUrl,
            urlError = uiState.backendUrlError,
            onSave = onSaveBackendUrl,
            onDismiss = onCloseServerDialog
        )
    }

    if (uiState.showDisclaimerDialog) {
        FbDisclaimerDialog(
            onClearCache = onClearCache,
            onDismiss = onCloseDisclaimer
        )
    }

    uiState.fullscreenPhotoUrl?.let { photoUrl ->
        FbFullscreenPhotoDialog(
            url = photoUrl,
            label = uiState.fullscreenPhotoLabel,
            optionalCookie = uiState.sessionCookieInput.takeIf { it.isNotBlank() },
            onDismiss = onClosePhoto
        )
    }
}

@Composable
private fun FbModeTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) AccentFacebook else Color.Transparent,
        modifier = modifier.height(40.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FbEmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    SaasCard(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(AccentFacebook.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AccentFacebook,
                    modifier = Modifier.size(25.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FbErrorStateCard(
    reason: FbErrorReason,
    message: String,
    showCookieAction: Boolean,
    showServerAction: Boolean,
    onCookieAction: () -> Unit,
    onServerAction: () -> Unit,
    onDirectPreviewAction: (() -> Unit)?,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ErrorRed.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fb_error_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = reason.userTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
                if (showCookieAction) {
                    OutlinedButton(onClick = onCookieAction, shape = RoundedCornerShape(10.dp)) {
                        Text("Cookie Option")
                    }
                }
                if (showServerAction) {
                    OutlinedButton(onClick = onServerAction, shape = RoundedCornerShape(10.dp)) {
                        Text("Server Settings")
                    }
                }
                if (onDirectPreviewAction != null) {
                    OutlinedButton(onClick = onDirectPreviewAction, shape = RoundedCornerShape(10.dp)) {
                        Text("Public Preview")
                    }
                }
            }
        }
    }
}
