package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OnlineBanglaFontItem
import com.example.data.model.ThumbnailBanglaFont
import com.example.data.model.ThumbnailExtraTextLayer
import com.example.data.model.ThumbnailLayoutStyle
import com.example.data.model.ThumbnailPreset
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.ThumbnailStudioUiState
import com.example.util.MediaSaver

/**
 * YouTube Thumbnail Studio (16:9 HD 1280x720) with a sticky/fixed live preview at the top,
 * direct finger drag-to-position mode, instant local gallery photo picker, 9 viral presets,
 * 16+ Bengali fonts (+ custom .TTF/.OTF), full color & border customization, and 1-tap HD save.
 */
@Composable
fun ThumbnailStudioScreen(
    uiState: ThumbnailStudioUiState,
    onBack: () -> Unit,
    onPickPhotoUri: (Uri) -> Unit,
    onApplyPreset: (ThumbnailPreset) -> Unit,
    onSelectLayout: (ThumbnailLayoutStyle) -> Unit,
    onPrimaryTextChange: (String) -> Unit,
    onSecondaryTextChange: (String) -> Unit,
    onApplySampleTexts: (String, String) -> Unit,
    onAddExtraLayer: (String) -> Unit,
    onSelectExtraLayer: (String?) -> Unit,
    onUpdateExtraLayer: (String, (ThumbnailExtraTextLayer) -> ThumbnailExtraTextLayer) -> Unit,
    onMoveExtraLayer: (String, Float, Float) -> Unit,
    onDuplicateExtraLayer: (String) -> Unit,
    onDeleteExtraLayer: (String) -> Unit,
    onSwapColors: () -> Unit,
    onSelectFont: (ThumbnailBanglaFont) -> Unit,
    onSelectKickerFont: (ThumbnailBanglaFont) -> Unit,
    onImportCustomFontUri: (Uri) -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    onDownloadOnlineFont: (OnlineBanglaFontItem) -> Unit,
    onSetBox1Bg: (Int) -> Unit,
    onSetBox1Text: (Int) -> Unit,
    onSetBox2Bg: (Int) -> Unit,
    onSetBox2Text: (Int) -> Unit,
    onToggleBorder: (Boolean) -> Unit,
    onSetBorderColor: (Int) -> Unit,
    onSetBorderThickness: (Float) -> Unit,
    onToggleOutline: (Boolean) -> Unit,
    onSetOutlineColor: (Int) -> Unit,
    onToggleGlossy3D: (Boolean) -> Unit,
    onSetShadowIntensity: (Float) -> Unit,
    onSetTextScale: (Float) -> Unit,
    onSetHeroWordScale: (Float) -> Unit,
    onToggleBoxAutoFit: (Boolean) -> Unit,
    onSetManualBoxWidth: (Float) -> Unit,
    onSetBoxHeightScale: (Float) -> Unit,
    onSetBoxPaddingScale: (Float) -> Unit,
    onSetBoxCornerRadius: (Float) -> Unit,
    onSetTextPosition: (Float, Float) -> Unit,
    onToggleCornerBadge: (Boolean) -> Unit,
    onCornerBadgeTopChange: (String) -> Unit,
    onCornerBadgeBottomChange: (String) -> Unit,
    onCornerBadgeTopColorChange: (Int) -> Unit,
    onSetPhotoZoom: (Float) -> Unit,
    onSetPhotoOffset: (Float, Float) -> Unit,
    onSetPhotoContrast: (Float) -> Unit,
    onSetPhotoSaturation: (Float) -> Unit,
    onSetVignette: (Float) -> Unit,
    onSetWatermarkText: (String) -> Unit,
    onSetWatermarkColor: (Int) -> Unit,
    onSetWatermarkAlpha: (Float) -> Unit,
    onProjectTitleChange: (String) -> Unit,
    onSaveProject: (Boolean) -> Unit,
    onLoadProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onExportProjectFileToDownloads: () -> Unit,
    onExportSavedProjectToDownloads: (String) -> Unit,
    onImportProjectFileUri: (Uri) -> Unit,
    onSaveHd: (((Uri) -> Unit)?) -> Unit,
    onDismissMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var isDragMode by rememberSaveable { mutableStateOf(false) }

    // Zero-permission instant local image picker (bypasses slow cloud Photo Picker stalls)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        onPickPhotoUri(uri)
    }

    val openLocalPhotoPicker: () -> Unit = {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        }
        photoPickerLauncher.launch(intent)
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        onImportCustomFontUri(uri)
    }

    val openFontPicker: () -> Unit = {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream")
            )
        }
        fontPickerLauncher.launch(intent)
    }

    val projectFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        onImportProjectFileUri(uri)
    }

    val openProjectFilePicker: () -> Unit = {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        }
        projectFilePickerLauncher.launch(intent)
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
                    onClick = onBack,
                    modifier = Modifier.testTag("thumb_studio_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YT Thumbnail Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "16:9 HD (1280×720) • বাংলা ফন্ট ও ফ্রেম ডিজাইনার",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Quick 1-tap HD Save button in header
                Surface(
                    onClick = { onSaveHd(null) },
                    enabled = !uiState.isSaving,
                    shape = RoundedCornerShape(11.dp),
                    color = BrandEmerald,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("thumb_header_save_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Save HD",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Save HD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 2. STICKY / FIXED 16:9 LIVE THUMBNAIL PREVIEW STAGE (Always visible while scrolling!)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StickyThumbnailPreviewCanvas(
                    uiState = uiState,
                    isDragMode = isDragMode,
                    onDragMainPosition = onSetTextPosition,
                    onDragExtraLayerPosition = onMoveExtraLayer,
                    onSelectMainTarget = { onSelectExtraLayer(null) },
                    onPickPhoto = openLocalPhotoPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                )

                // Quick action toolbar right under the sticky preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = openLocalPhotoPicker,
                        shape = RoundedCornerShape(10.dp),
                        color = if (!uiState.hasPhoto) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (!uiState.hasPhoto) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thumb_pick_photo_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (uiState.hasPhoto) Icons.Rounded.PhotoLibrary else Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = if (!uiState.hasPhoto) Color.White else BrandEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.hasPhoto) "ছবি বদলান" else "থাম্বনেইল ছবি দিন",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (!uiState.hasPhoto) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = { isDragMode = !isDragMode },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDragMode) EmeraldSuccess else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (isDragMode) EmeraldSuccess else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thumb_drag_mode_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenWith,
                                contentDescription = null,
                                tint = if (isDragMode) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isDragMode) "সরানো চালু ✓" else "লেখা সরান",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDragMode) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 4-Tab Studio Switcher (pinned right beneath sticky preview for instant access!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    StudioTabPill(
                        label = "লেখা",
                        icon = Icons.Rounded.TextFields,
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thumb_tab_text")
                    )
                    StudioTabPill(
                        label = "কালার",
                        icon = Icons.Rounded.Palette,
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thumb_tab_colors")
                    )
                    StudioTabPill(
                        label = "ফটো",
                        icon = Icons.Rounded.Tune,
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thumb_tab_position")
                    )
                    StudioTabPill(
                        label = if (uiState.savedProjects.isEmpty()) "প্রজেক্ট" else "ফাইল (${uiState.savedProjects.size})",
                        icon = Icons.Rounded.FolderSpecial,
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thumb_tab_projects")
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.7.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )

        // 3. SCROLLABLE STUDIO CONTROLS (Sticky preview stays permanently visible above!)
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
                    .testTag("thumb_controls_list"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status / Error Banner
                if (!uiState.statusBanner.isNullOrBlank() || !uiState.errorMessage.isNullOrBlank()) {
                    item(key = "status_banner") {
                        val isError = !uiState.errorMessage.isNullOrBlank()
                        val msg = uiState.errorMessage ?: uiState.statusBanner.orEmpty()
                        val accent = if (isError) ErrorRed else EmeraldSuccess
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accent.copy(alpha = 0.13f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissMessages,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "active_tab_$activeTab") {
                    when (activeTab) {
                        0 -> ThumbnailTextStyleTab(
                            config = uiState.config,
                            customFonts = uiState.customFonts,
                            downloadingFontId = uiState.downloadingFontId,
                            selectedExtraLayerId = uiState.selectedExtraLayerId,
                            onApplyPreset = onApplyPreset,
                            onSelectLayout = onSelectLayout,
                            onPrimaryTextChange = onPrimaryTextChange,
                            onSecondaryTextChange = onSecondaryTextChange,
                            onApplySampleTexts = onApplySampleTexts,
                            onAddExtraLayer = onAddExtraLayer,
                            onSelectExtraLayer = onSelectExtraLayer,
                            onUpdateExtraLayer = onUpdateExtraLayer,
                            onDuplicateExtraLayer = onDuplicateExtraLayer,
                            onDeleteExtraLayer = onDeleteExtraLayer,
                            onActivateDragForLayer = { layerId ->
                                onSelectExtraLayer(layerId)
                                isDragMode = true
                            },
                            onSelectFont = onSelectFont,
                            onSelectKickerFont = onSelectKickerFont,
                            onPickCustomFont = openFontPicker,
                            onSelectCustomFont = onSelectCustomFont,
                            onDeleteCustomFont = onDeleteCustomFont,
                            onDownloadOnlineFont = onDownloadOnlineFont,
                            onToggleCornerBadge = onToggleCornerBadge,
                            onCornerBadgeTopChange = onCornerBadgeTopChange,
                            onCornerBadgeBottomChange = onCornerBadgeBottomChange,
                            onCornerBadgeTopColorChange = onCornerBadgeTopColorChange
                        )

                        1 -> ThumbnailColorsBorderTab(
                            config = uiState.config,
                            onSetBox1Bg = onSetBox1Bg,
                            onSetBox1Text = onSetBox1Text,
                            onSetBox2Bg = onSetBox2Bg,
                            onSetBox2Text = onSetBox2Text,
                            onSwapColors = onSwapColors,
                            onToggleBorder = onToggleBorder,
                            onSetBorderColor = onSetBorderColor,
                            onSetBorderThickness = onSetBorderThickness,
                            onToggleOutline = onToggleOutline,
                            onSetOutlineColor = onSetOutlineColor,
                            onToggleGlossy3D = onToggleGlossy3D,
                            onSetShadowIntensity = onSetShadowIntensity,
                            onSetTextScale = onSetTextScale,
                            onSetHeroWordScale = onSetHeroWordScale,
                            onToggleBoxAutoFit = onToggleBoxAutoFit,
                            onSetManualBoxWidth = onSetManualBoxWidth,
                            onSetBoxHeightScale = onSetBoxHeightScale,
                            onSetBoxPaddingScale = onSetBoxPaddingScale,
                            onSetBoxCornerRadius = onSetBoxCornerRadius
                        )

                        2 -> ThumbnailPositionPhotoTab(
                            config = uiState.config,
                            isSaving = uiState.isSaving,
                            onSetTextPosition = onSetTextPosition,
                            onSetPhotoZoom = onSetPhotoZoom,
                            onSetPhotoOffset = onSetPhotoOffset,
                            onSetPhotoContrast = onSetPhotoContrast,
                            onSetPhotoSaturation = onSetPhotoSaturation,
                            onSetVignette = onSetVignette,
                            onSetWatermarkText = onSetWatermarkText,
                            onSetWatermarkColor = onSetWatermarkColor,
                            onSetWatermarkAlpha = onSetWatermarkAlpha,
                            onSaveHd = { onSaveHd(null) },
                            onShareHd = {
                                val existing = uiState.savedUri
                                if (existing != null) {
                                    MediaSaver.shareImageUri(context, existing)
                                } else {
                                    onSaveHd { uri -> MediaSaver.shareImageUri(context, uri) }
                                }
                            }
                        )

                        else -> ThumbnailProjectsTab(
                            activeProjectId = uiState.activeProjectId,
                            activeProjectTitle = uiState.activeProjectTitle,
                            defaultTitleHint = uiState.config.primaryText.replace('\n', ' ').trim(),
                            savedProjects = uiState.savedProjects,
                            isSavingProject = uiState.isSavingProject,
                            onProjectTitleChange = onProjectTitleChange,
                            onSaveProject = onSaveProject,
                            onExportProjectFileToDownloads = onExportProjectFileToDownloads,
                            onPickProjectFileToImport = openProjectFilePicker,
                            onLoadProject = { pid ->
                                onLoadProject(pid)
                                activeTab = 0
                            },
                            onExportSavedProject = onExportSavedProjectToDownloads,
                            onDeleteProject = onDeleteProject
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun StickyThumbnailPreviewCanvas(
    uiState: ThumbnailStudioUiState,
    isDragMode: Boolean,
    onDragMainPosition: (Float, Float) -> Unit,
    onDragExtraLayerPosition: (String, Float, Float) -> Unit,
    onSelectMainTarget: () -> Unit,
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val selectedExtra = remember(uiState.config.extraTextLayers, uiState.selectedExtraLayerId) {
        uiState.config.extraTextLayers.firstOrNull { it.id == uiState.selectedExtraLayerId }
    }
    val latestSelectedExtra by rememberUpdatedState(selectedExtra)
    val latestMainX by rememberUpdatedState(uiState.config.textBlockX)
    val latestMainY by rememberUpdatedState(uiState.config.textBlockY)
    val latestOnDragMain by rememberUpdatedState(onDragMainPosition)
    val latestOnDragExtra by rememberUpdatedState(onDragExtraLayerPosition)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0A0B0E),
        border = BorderStroke(
            width = if (isDragMode) 2.dp else 1.dp,
            color = if (isDragMode) EmeraldSuccess else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = 4.dp,
        modifier = modifier.aspectRatio(16f / 9f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { boxSize = it }
                .then(
                    if (isDragMode) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (boxSize.width > 0 && boxSize.height > 0) {
                                    val extra = latestSelectedExtra
                                    if (extra != null) {
                                        val nx = (extra.x + dragAmount.x / boxSize.width.toFloat()).coerceIn(0.05f, 0.95f)
                                        val ny = (extra.y + dragAmount.y / boxSize.height.toFloat()).coerceIn(0.06f, 0.94f)
                                        latestOnDragExtra(extra.id, nx, ny)
                                    } else {
                                        val nx = (latestMainX + dragAmount.x / boxSize.width.toFloat()).coerceIn(0.02f, 0.96f)
                                        val ny = (latestMainY + dragAmount.y / boxSize.height.toFloat()).coerceIn(0.08f, 0.94f)
                                        latestOnDragMain(nx, ny)
                                    }
                                }
                            }
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            val bmp = uiState.previewBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "YouTube Thumbnail Live Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Helpful tap-to-upload pill when user hasn't picked a gallery photo yet
            AnimatedVisibility(
                visible = !uiState.hasPhoto && !uiState.isLoadingPhoto,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Surface(
                    onClick = onPickPhoto,
                    shape = RoundedCornerShape(99.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color(0xFFFFE600).copy(alpha = 0.8f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = Color(0xFFFFE600),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "গ্যালারি থেকে ছবি দিন",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            if (isDragMode) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = EmeraldSuccess.copy(alpha = 0.92f)
                    ) {
                        val targetName = selectedExtra?.text?.replace('\n', ' ')?.trim()?.take(14)?.ifBlank { "লেয়ার" }
                        Text(
                            text = if (targetName != null) "টেনে সরান: $targetName" else "আঙুল দিয়ে টেনে মূল লেখা সরান",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (selectedExtra != null) {
                        Surface(
                            onClick = onSelectMainTarget,
                            shape = RoundedCornerShape(99.dp),
                            color = Color.Black.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "মূল লেখা",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingPhoto) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFFFFE600), strokeWidth = 3.dp)
                }
            }
        }
    }
}

@Composable
private fun StudioTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BrandEmerald else Color.Transparent,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
