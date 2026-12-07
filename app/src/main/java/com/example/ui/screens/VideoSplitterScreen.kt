package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.BannerBgStyle
import com.example.data.model.FrameDividerStyle
import com.example.data.model.PartExportState
import com.example.data.model.VideoFramePreset
import com.example.data.model.VideoFrameRatio
import com.example.data.model.VideoPartPlan
import com.example.data.model.VideoSplitMode
import com.example.data.model.ViralBengaliHooks
import com.example.data.model.WatermarkCorner
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandCrimsonDeep
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.VideoSplitterUiState
import com.example.util.MediaSaver
import com.example.util.NewsCardFontStyle
import com.example.util.VideoPartEngine
import java.io.File

@Composable
fun VideoSplitterScreen(
    uiState: VideoSplitterUiState,
    onBack: () -> Unit,
    onPickVideoUri: (Uri) -> Unit,
    onSelectPart: (Int) -> Unit,
    onSelectSplitMode: (VideoSplitMode) -> Unit,
    onCustomMinutesChange: (Float) -> Unit,
    onToggleSilenceCut: (Boolean) -> Unit,
    onToggleGlobalHook: (Boolean) -> Unit,
    onSelectHookDuration: (Int) -> Unit,
    onTogglePartHook: (Int, Boolean) -> Unit,
    onUpdatePartHookStart: (Int, Long) -> Unit,
    onSelectRatio: (VideoFrameRatio) -> Unit,
    onApplyPreset: (VideoFramePreset) -> Unit,
    onSelectFont: (NewsCardFontStyle) -> Unit,
    onImportCustomFontUri: (Uri) -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    onSetTopBarColor: (Int) -> Unit,
    onSetBottomBarColor: (Int) -> Unit,
    onSetTopTextColor: (Int) -> Unit,
    onSetBottomTextColor: (Int) -> Unit,
    onSetBgStyle: (BannerBgStyle) -> Unit,
    onSetDividerStyle: (FrameDividerStyle) -> Unit,
    onToggleOutline: (Boolean) -> Unit,
    onTogglePartBadge: (Boolean) -> Unit,
    onSetPartBadgePosition: (Float, Float) -> Unit,
    onSetBarHeightScale: (Float) -> Unit,
    onSetTextScale: (Float) -> Unit,
    onSetVideoZoom: (Float) -> Unit,
    onSetWatermark: (String) -> Unit,
    onSetWatermarkCorner: (WatermarkCorner) -> Unit,
    onSetWatermarkColor: (Int) -> Unit,
    onSetWatermarkAlpha: (Float) -> Unit,
    onToggleSyncText: (Boolean) -> Unit,
    onUpdateTopText: (String) -> Unit,
    onUpdateBottomText: (String) -> Unit,
    onApplyViralHookTemplate: (String, String) -> Unit,
    onUpdateBaseName: (String) -> Unit,
    onSetPreviewPlayback: (Boolean, Boolean) -> Unit,
    onAnalyzeActivePartAi: () -> Unit,
    onAnalyzeAllPartsAi: () -> Unit,
    onExportSinglePart: (Int) -> Unit,
    onExportAllParts: () -> Unit,
    onCancelExport: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) }

    // Instant zero-permission Local Video Picker (SAF OpenDocument with EXTRA_LOCAL_ONLY)
    // Avoids Google Photo Picker's "Preparing your selected media (0 of 1 ready)" stall on large/cloud videos.
    val localVideoPicker = rememberLauncherForActivityResult(
        contract = object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: Context, input: Array<String>): Intent {
                return super.createIntent(context, input).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onPickVideoUri(uri)
        }
    }

    fun launchVideoPicker() {
        localVideoPicker.launch(arrayOf("video/*"))
    }

    // Zero-permission local .TTF / .OTF Bengali Font Picker
    val customFontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCustomFontUri(uri)
        }
    }

    fun launchCustomFontPicker() {
        customFontPicker.launch(
            arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream", "*/*")
        )
    }

    fun shareSavedPart(part: VideoPartPlan) {
        val saved = part.exportState as? PartExportState.Saved ?: return
        val caption = buildString {
            if (part.topText.isNotBlank()) append(part.topText.trim())
            if (part.bottomText.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append(part.bottomText.trim())
            }
            append(" (Part ${part.partIndex})")
        }
        MediaSaver.shareVideoUri(context, saved.uri, caption)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            val stickyPreviewMaxHeight = (maxHeight * 0.34f).coerceIn(145.dp, 260.dp)

            Column(modifier = Modifier.fillMaxSize()) {
                // Top Studio Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            onSetPreviewPlayback(false, false)
                            onBack()
                        },
                        modifier = Modifier.testTag("video_splitter_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FB Movie Frame & Part Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.sourceVideo?.let {
                                "${it.displayName} • ${VideoPartEngine.formatTimecode(it.durationMs)} • ${uiState.parts.size} পার্ট"
                            } ?: "৩–৪ মিনিট পার্ট + বাংলা ফ্রেম + হুক টিজার",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = { launchVideoPicker() },
                        shape = RoundedCornerShape(12.dp),
                        color = BrandCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, BrandCrimson.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("pick_video_top_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Pick video", tint = BrandCrimson, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (uiState.sourceVideo == null) "Video" else "Change",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BrandCrimson
                            )
                        }
                    }
                }

                // STICKY / FIXED LIVE VIDEO PREVIEW STAGE (Always visible at top while scrolling controls below!)
                if (uiState.sourceVideo != null && !uiState.isAnalyzingVideo) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sticky_video_preview_stage")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LiveFacebookFramePreviewStage(
                                uiState = uiState,
                                maxPreviewHeight = stickyPreviewMaxHeight,
                                onSelectPart = onSelectPart,
                                onTogglePlay = { play, hookOnly ->
                                    onSetPreviewPlayback(play, hookOnly)
                                },
                                onMovePartBadge = onSetPartBadgePosition
                            )
                            HorizontalDivider(
                                thickness = 0.8.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            )
                        }
                    }
                }

                // Scrollable Studio Controls below the sticky preview
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("video_splitter_scroll"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Error banner
                    if (uiState.errorMessage != null) {
                        item(key = "error_banner") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ErrorRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = uiState.errorMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ErrorRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = ErrorRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Analyzing spinner banner
                    if (uiState.isAnalyzingVideo) {
                        item(key = "analyzing_card") {
                            SaasCard(cornerRadius = 22.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(color = BrandCrimson, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                    Column {
                                        Text("ভিডিও প্রসেসিং চলছে…", fontWeight = FontWeight.Bold)
                                        Text(
                                            uiState.analysisStatusText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Empty State Hero Card if no video selected yet
                    if (uiState.sourceVideo == null && !uiState.isAnalyzingVideo) {
                        item(key = "empty_picker_hero") {
                            EmptyVideoPickerHero(
                                previewOverlayBitmap = uiState.previewOverlayBitmap,
                                onPickVideo = { launchVideoPicker() }
                            )
                        }
                    } else if (uiState.sourceVideo != null) {
                        // 1. BENGALI TOP & BOTTOM HEADLINE EDITOR + 1-TAP AI HOOK BUTTON
                    item(key = "bengali_headline_editor") {
                        val active = uiState.activePart
                        SaasCard(cornerRadius = 22.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "উপর ও নিচের বাংলা লেখা (Part ${active?.partIndex ?: 1})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (uiState.syncTextAcrossAllParts) {
                                                "একই লেখা সব পার্টে সেট থাকবে"
                                            } else {
                                                "প্রতিটি পার্টে আলাদা বাংলা হুক লেখা যাবে"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("সব পার্ট", style = MaterialTheme.typography.labelSmall)
                                        Switch(
                                            checked = uiState.syncTextAcrossAllParts,
                                            onCheckedChange = onToggleSyncText
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = active?.topText ?: uiState.globalTopText,
                                    onValueChange = onUpdateTopText,
                                    label = { Text("উপরের লাইন (Top Bengali Headline)") },
                                    placeholder = { Text("যেমন: রহস্যময় এই শহরে একবার ঢুকলে") },
                                    maxLines = 2,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("top_bengali_text_input")
                                )

                                OutlinedTextField(
                                    value = active?.bottomText ?: uiState.globalBottomText,
                                    onValueChange = onUpdateBottomText,
                                    label = { Text("নিচের লাইন (Bottom Bengali Hook)") },
                                    placeholder = { Text("যেমন: জীবন নিয়ে বের হওয়া অসম্ভব!") },
                                    maxLines = 2,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bottom_bengali_text_input")
                                )

                                // Quick 1-Tap Viral Bengali Hook Templates
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ViralBengaliHooks.templates.forEachIndexed { idx, (topLine, bottomLine) ->
                                        Surface(
                                            onClick = { onApplyViralHookTemplate(topLine, bottomLine) },
                                            shape = RoundedCornerShape(99.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.testTag("viral_hook_chip_$idx")
                                        ) {
                                            Text(
                                                text = topLine.take(22) + "…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = onAnalyzeActivePartAi,
                                    enabled = !uiState.isAiAnalyzingHooks,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandAmber,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("ai_hook_active_part_btn")
                                ) {
                                    if (uiState.isAiAnalyzingHooks) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.Black
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = uiState.aiStatusText ?: "AI সিন খুঁজছে…",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "AI দিয়ে এই পার্টের সেরা হুক সিন ও বাংলা লেখা সাজান",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (uiState.aiStatusText != null && !uiState.isAiAnalyzingHooks) {
                                    Text(
                                        text = uiState.aiStatusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSuccess,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // 3. STUDIO 3-TAB NAVIGATION PILL
                    item(key = "studio_tab_bar") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val tabs = listOf(
                                    Triple(0, "ফ্রেম ও কালার", Icons.Rounded.Palette),
                                    Triple(1, "পার্ট ও হুক (${uiState.parts.size})", Icons.Rounded.ContentCut),
                                    Triple(2, "এক্সপোর্ট", Icons.Rounded.Download)
                                )
                                tabs.forEach { (idx, label, icon) ->
                                    val sel = activeTab == idx
                                    Surface(
                                        onClick = { activeTab = idx },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (sel) BrandCrimson else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .testTag("studio_tab_$idx")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. ACTIVE TAB CONTENT
                    item(key = "tab_content_$activeTab") {
                        when (activeTab) {
                            0 -> FrameAndStyleTabContent(
                                uiState = uiState,
                                onSelectRatio = onSelectRatio,
                                onApplyPreset = onApplyPreset,
                                onSelectFont = onSelectFont,
                                onImportCustomFontClick = { launchCustomFontPicker() },
                                onSelectCustomFont = onSelectCustomFont,
                                onDeleteCustomFont = onDeleteCustomFont,
                                onSetTopBarColor = onSetTopBarColor,
                                onSetBottomBarColor = onSetBottomBarColor,
                                onSetTopTextColor = onSetTopTextColor,
                                onSetBottomTextColor = onSetBottomTextColor,
                                onSetBgStyle = onSetBgStyle,
                                onSetDividerStyle = onSetDividerStyle,
                                onToggleOutline = onToggleOutline,
                                onTogglePartBadge = onTogglePartBadge,
                                onSetPartBadgePosition = onSetPartBadgePosition,
                                onSetBarHeightScale = onSetBarHeightScale,
                                onSetTextScale = onSetTextScale,
                                onSetVideoZoom = onSetVideoZoom,
                                onSetWatermark = onSetWatermark,
                                onSetWatermarkCorner = onSetWatermarkCorner,
                                onSetWatermarkColor = onSetWatermarkColor,
                                onSetWatermarkAlpha = onSetWatermarkAlpha
                            )
                            1 -> PartsAndHooksTabContent(
                                uiState = uiState,
                                onSelectSplitMode = onSelectSplitMode,
                                onCustomMinutesChange = onCustomMinutesChange,
                                onToggleSilenceCut = onToggleSilenceCut,
                                onToggleGlobalHook = onToggleGlobalHook,
                                onSelectHookDuration = onSelectHookDuration,
                                onAnalyzeAllHooksAi = onAnalyzeAllPartsAi,
                                onSelectPart = onSelectPart,
                                onTogglePartHook = onTogglePartHook,
                                onUpdatePartHookStart = onUpdatePartHookStart,
                                onPreviewHookClip = { idx ->
                                    onSelectPart(idx)
                                    onSetPreviewPlayback(true, true)
                                },
                                onExportSinglePart = onExportSinglePart,
                                onSharePart = ::shareSavedPart
                            )
                            else -> BatchExportTabContent(
                                uiState = uiState,
                                onBaseNameChange = onUpdateBaseName,
                                onExportAll = onExportAllParts,
                                onCancelExport = onCancelExport,
                                onExportSingle = onExportSinglePart,
                                onSharePart = ::shareSavedPart
                            )
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(22.dp))
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun EmptyVideoPickerHero(
    previewOverlayBitmap: android.graphics.Bitmap?,
    onPickVideo: () -> Unit
) {
    SaasCard(cornerRadius = 26.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            BrandCrimson.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live sample preview of the Facebook Movie Explanation Framed Card
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1080f / 864f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF141824))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MovieCreation,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(46.dp)
                    )
                    Text(
                        text = "Your Movie Video Here",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                if (previewOverlayBitmap != null) {
                    Image(
                        bitmap = previewOverlayBitmap.asImageBitmap(),
                        contentDescription = "Sample Facebook Frame",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "গ্যালারি থেকে বড় মুভি ভিডিও দিন",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "অটো ৩–৪ মিনিটের পার্ট কাট • প্রতিটি পার্টে সেরা সাসপেন্স হুক টিজার • উপর-নিচে বাংলা ফন্ট ও রঙিন ফেসবুক ফ্রেম — এক ক্লিকে গ্যালারিতে সেভ!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = onPickVideo,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandCrimson,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_pick_video_button")
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("গ্যালারি থেকে ভিডিও সিলেক্ট করুন", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveFacebookFramePreviewStage(
    uiState: VideoSplitterUiState,
    maxPreviewHeight: Dp,
    onSelectPart: (Int) -> Unit,
    onTogglePlay: (Boolean, Boolean) -> Unit,
    onMovePartBadge: (Float, Float) -> Unit
) {
    val activePart = uiState.activePart ?: return
    val sourceUri = uiState.sourceVideo?.uri ?: return
    val style = uiState.frameStyle

    var isBadgeDragMode by rememberSaveable { mutableStateOf(false) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    val canDragBadge = style.showPartBadge && style.ratio != VideoFrameRatio.ORIGINAL_NO_FRAME
    if (!canDragBadge && isBadgeDragMode) {
        isBadgeDragMode = false
    }

    val previewAspect = when (style.ratio) {
        VideoFrameRatio.VIRAL_FB_5_4 -> 1080f / 864f
        VideoFrameRatio.SQUARE_1_1 -> 1f
        VideoFrameRatio.PORTRAIT_4_5 -> 0.8f
        VideoFrameRatio.REELS_9_16 -> 0.5625f
        VideoFrameRatio.ORIGINAL_NO_FRAME -> uiState.effectiveSourceAspect
    }

    // Mathematically ensures preview NEVER exceeds maxPreviewHeight for ANY aspect ratio (5:4, 1:1, 4:5, 9:16)
    val maxWidthForHeight = (maxPreviewHeight * previewAspect).coerceAtLeast(110.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Live Framed Preview Box — matches Media3 Presentation(LAYOUT_SCALE_TO_FIT) + Flush Slim Bars
        Box(
            modifier = Modifier
                .widthIn(max = maxWidthForHeight)
                .fillMaxWidth(0.95f)
                .aspectRatio(previewAspect)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .then(
                    if (isBadgeDragMode) {
                        Modifier.border(2.dp, BrandAmber, RoundedCornerShape(14.dp))
                    } else {
                        Modifier.border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    }
                )
                .onSizeChanged { previewSize = it }
                .pointerInput(isBadgeDragMode, previewSize) {
                    if (isBadgeDragMode && previewSize.width > 0 && previewSize.height > 0) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / previewSize.width.toFloat()).coerceIn(0f, 1f)
                            val ny = (offset.y / previewSize.height.toFloat()).coerceIn(0f, 1f)
                            onMovePartBadge(nx, ny)
                        }
                    }
                }
                .pointerInput(isBadgeDragMode, previewSize) {
                    if (isBadgeDragMode && previewSize.width > 0 && previewSize.height > 0) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val nx = (change.position.x / previewSize.width.toFloat()).coerceIn(0f, 1f)
                            val ny = (change.position.y / previewSize.height.toFloat()).coerceIn(0f, 1f)
                            onMovePartBadge(nx, ny)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Exact centered video viewport box so zoomed video stays neatly clipped behind the flush slim bars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(uiState.effectiveSourceAspect)
                    .clip(RoundedCornerShape(0.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isPreviewPlaying) {
                    val clipStart = if (uiState.previewPlayHookOnly && activePart.hookEnabled) {
                        activePart.hookStartMs
                    } else {
                        activePart.startMs
                    }
                    val clipEnd = if (uiState.previewPlayHookOnly && activePart.hookEnabled) {
                        (activePart.hookStartMs + activePart.hookDurationMs).coerceAtMost(activePart.endMs)
                    } else {
                        activePart.endMs
                    }
                    ClipPreviewExoPlayer(
                        uri = sourceUri,
                        startMs = clipStart,
                        endMs = clipEnd,
                        zoom = if (style.ratio == VideoFrameRatio.ORIGINAL_NO_FRAME) 1f else style.videoZoom,
                        onEnded = { onTogglePlay(false, false) },
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    if (!activePart.thumbnailPath.isNullOrBlank()) {
                        AsyncImage(
                            model = File(activePart.thumbnailPath),
                            contentDescription = "Active part preview frame",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val z = if (style.ratio == VideoFrameRatio.ORIGINAL_NO_FRAME) 1f else style.videoZoom
                                    scaleX = z
                                    scaleY = z
                                }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            // Exact Pixel-Identical Bengali Top/Bottom Frame Overlay
            val overlayBmp = uiState.previewOverlayBitmap
            if (overlayBmp != null && style.ratio != VideoFrameRatio.ORIGINAL_NO_FRAME) {
                Image(
                    bitmap = overlayBmp.asImageBitmap(),
                    contentDescription = "Live Facebook Frame Overlay",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.matchParentSize()
                )
            }

            if (isBadgeDragMode) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.Black.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, BrandAmber),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = "স্ক্রিনে টাচ বা ড্র্যাগ করে \"পর্ব\" ব্যাজ সরান",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BrandAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                // Subtle center Play/Pause pill
                Surface(
                    onClick = {
                        onTogglePlay(!uiState.isPreviewPlaying, false)
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("preview_play_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPreviewPlaying) "Pause preview" else "Play preview",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // Compact Playback Info + Drag Badge Mode Toggle + Hook Play button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Part ${activePart.partIndex} • ${VideoPartEngine.formatTimecode(activePart.startMs)}–${VideoPartEngine.formatTimecode(activePart.endMs)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (canDragBadge) {
                Surface(
                    onClick = { isBadgeDragMode = !isBadgeDragMode },
                    shape = RoundedCornerShape(99.dp),
                    color = if (isBadgeDragMode) BrandAmber else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (isBadgeDragMode) BrandAmber else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("toggle_badge_drag_mode_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenWith,
                            contentDescription = "Move Part Badge",
                            tint = if (isBadgeDragMode) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isBadgeDragMode) "ডান ✓" else "ব্যাজ সরান",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isBadgeDragMode) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (activePart.hookEnabled) {
                Surface(
                    onClick = {
                        if (uiState.isPreviewPlaying && uiState.previewPlayHookOnly) {
                            onTogglePlay(false, false)
                        } else {
                            onTogglePlay(true, true)
                        }
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = BrandAmber.copy(alpha = 0.18f),
                    modifier = Modifier.testTag("preview_hook_clip_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isPreviewPlaying && uiState.previewPlayHookOnly) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play Hook",
                            tint = BrandAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "হুক (${VideoPartEngine.formatTimecode(activePart.hookStartMs)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BrandAmber
                        )
                    }
                }
            }
        }

        // Compact Interactive Part Switcher Strip (stays sticky with preview!)
        if (uiState.parts.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                uiState.parts.forEachIndexed { idx, part ->
                    val selected = idx == uiState.selectedPartIndex
                    Surface(
                        onClick = { onSelectPart(idx) },
                        shape = RoundedCornerShape(99.dp),
                        color = if (selected) BrandCrimson else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selected) BrandCrimson else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("select_part_chip_${part.partIndex}")
                    ) {
                        Text(
                            text = "Part ${part.partIndex} (${VideoPartEngine.formatTimecode(part.mainDurationMs)})",
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ClipPreviewExoPlayer(
    uri: Uri,
    startMs: Long,
    endMs: Long,
    zoom: Float,
    onEnded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(uri, startMs, endMs) {
        val clipped = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs.coerceAtLeast(0L))
                    .setEndPositionMs(endMs.coerceAtLeast(startMs + 1_000L))
                    .build()
            )
            .build()
        player.setMediaItem(clipped)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onEnded()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                this.player = player
            }
        },
        update = { view ->
            view.player = player
        },
        modifier = modifier.graphicsLayer {
            scaleX = zoom
            scaleY = zoom
        }
    )
}
