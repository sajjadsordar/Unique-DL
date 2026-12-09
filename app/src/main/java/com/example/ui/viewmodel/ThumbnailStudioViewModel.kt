package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CustomFontItem
import com.example.data.model.OnlineBanglaFontItem
import com.example.data.model.SavedThumbnailProject
import com.example.data.model.ThumbnailBanglaFont
import com.example.data.model.ThumbnailExtraTextLayer
import com.example.data.model.ThumbnailLayoutStyle
import com.example.data.model.ThumbnailPreset
import com.example.data.model.ThumbnailStudioConfig
import com.example.util.MediaSaver
import com.example.util.ThumbnailProjectStore
import com.example.util.ThumbnailStudioRenderer
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ThumbnailStudioUiState(
    val config: ThumbnailStudioConfig = ThumbnailStudioConfig(),
    val hasPhoto: Boolean = false,
    val photoDisplayName: String = "",
    val previewBitmap: Bitmap? = null,
    val customFonts: List<CustomFontItem> = emptyList(),
    val downloadingFontId: String? = null,
    val selectedExtraLayerId: String? = null,
    val activeProjectId: String? = null,
    val activeProjectTitle: String = "",
    val savedProjects: List<SavedThumbnailProject> = emptyList(),
    val isSavingProject: Boolean = false,
    val isLoadingPhoto: Boolean = false,
    val isSaving: Boolean = false,
    val savedUri: Uri? = null,
    val statusBanner: String? = null,
    val errorMessage: String? = null
)

class ThumbnailStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    private val _uiState = MutableStateFlow(ThumbnailStudioUiState())
    val uiState: StateFlow<ThumbnailStudioUiState> = _uiState.asStateFlow()

    private var sourcePhotoBitmap: Bitmap? = null
    private var hasUserEditedText: Boolean = false
    private var renderJob: Job? = null

    init {
        refreshSavedCustomFonts()
        refreshSavedProjects()
        schedulePreviewRender(immediate = true)
    }

    private fun customFontsDir(): File = File(appContext.filesDir, "custom_fonts").apply { mkdirs() }

    fun refreshSavedCustomFonts() {
        viewModelScope.launch(Dispatchers.IO) {
            val items = customFontsDir()
                .listFiles { f ->
                    f.isFile && (f.name.endsWith(".ttf", ignoreCase = true) || f.name.endsWith(".otf", ignoreCase = true))
                }
                ?.sortedBy { it.name.lowercase() }
                ?.map { file ->
                    val label = file.nameWithoutExtension
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                        .take(22)
                        .ifEmpty { "Custom Font" }
                    CustomFontItem(displayName = label, filePath = file.absolutePath)
                } ?: emptyList()
            _uiState.update { it.copy(customFonts = items) }
        }
    }

    fun loadPhotoUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPhoto = true, errorMessage = null, statusBanner = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    var displayName = "Thumbnail Photo"
                    runCatching {
                        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { c ->
                                if (c.moveToFirst()) {
                                    val name = c.getString(0)?.trim().orEmpty()
                                    if (name.isNotEmpty()) displayName = name.substringBeforeLast('.')
                                }
                            }
                    }

                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, boundsOpts)
                    }
                    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                        throw IllegalStateException("ছবিটি পড়া যায়নি।")
                    }

                    val maxEdge = 1800
                    var sample = 1
                    while (boundsOpts.outWidth / sample > maxEdge || boundsOpts.outHeight / sample > maxEdge) {
                        sample *= 2
                    }

                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val rawBmp = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    } ?: throw IllegalStateException("ছবিটি লোড করা যায়নি।")

                    val oriented = applyExifOrientation(uri, rawBmp)
                    displayName to oriented
                }
            }

            result.onSuccess { (name, bitmap) ->
                sourcePhotoBitmap = bitmap
                _uiState.update { state ->
                    state.copy(
                        hasPhoto = true,
                        photoDisplayName = name,
                        isLoadingPhoto = false,
                        savedUri = null,
                        config = state.config.copy(
                            photoZoom = 1.0f,
                            photoOffsetX = 0.5f,
                            photoOffsetY = 0.5f
                        ),
                        statusBanner = "ছবি যুক্ত হয়েছে — এখন লেখা, ফন্ট ও কালার সাজিয়ে নিন!"
                    )
                }
                schedulePreviewRender(immediate = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingPhoto = false,
                        errorMessage = err.localizedMessage ?: "ছবি লোড করতে সমস্যা হয়েছে।"
                    )
                }
            }
        }
    }

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }

    fun applyPreset(preset: ThumbnailPreset) {
        updateConfig { current ->
            val keepUserText = hasUserEditedText &&
                (current.primaryText.isNotBlank() || current.secondaryText.isNotBlank())
            current.copy(
                preset = preset,
                layout = preset.layout,
                primaryText = if (keepUserText) current.primaryText else preset.sampleLine1,
                secondaryText = if (keepUserText) current.secondaryText else preset.sampleLine2,
                box1BgColor = preset.box1BgColor,
                box1TextColor = preset.box1TextColor,
                box2BgColor = preset.box2BgColor,
                box2TextColor = preset.box2TextColor,
                borderEnabled = preset.borderEnabled,
                borderColor = preset.borderColor,
                borderThickness = preset.borderThickness,
                font = preset.font,
                kickerFont = preset.kickerFont,
                customFontPath = current.customFontPath,
                textScale = preset.defaultTextScale,
                heroWordScale = preset.defaultHeroScale,
                boxAutoFit = true,
                manualBoxWidthRatio = 0.78f,
                boxHeightScale = 1.0f,
                boxCornerRadius = 0f,
                boxPaddingScale = 1.0f,
                textOutlineEnabled = preset.textOutlineEnabled,
                textOutlineColor = preset.textOutlineColor,
                glossy3DEffect = preset.glossy3DEffect,
                shadowIntensity = preset.shadowIntensity,
                textBlockX = preset.defaultX,
                textBlockY = preset.defaultY,
                showCornerBadge = preset.showCornerBadge,
                cornerBadgeTop = preset.cornerBadgeTop,
                cornerBadgeBottom = preset.cornerBadgeBottom,
                vignetteIntensity = preset.vignetteIntensity
            )
        }
    }

    fun selectLayout(layout: ThumbnailLayoutStyle) {
        updateConfig { current ->
            val ensureBoxBg1 = if (layout.usesSolidBoxes && android.graphics.Color.alpha(current.box1BgColor) == 0) {
                android.graphics.Color.parseColor("#FFE600")
            } else {
                current.box1BgColor
            }
            val ensureBoxBg2 = if (layout.usesSolidBoxes && android.graphics.Color.alpha(current.box2BgColor) == 0) {
                android.graphics.Color.parseColor("#0D47A1")
            } else {
                current.box2BgColor
            }
            val ensureText1 = if (layout.usesSolidBoxes && current.box1BgColor == android.graphics.Color.TRANSPARENT) {
                android.graphics.Color.parseColor("#0A0A0A")
            } else {
                current.box1TextColor
            }
            val ensureText2 = if (layout.usesSolidBoxes && current.box2BgColor == android.graphics.Color.TRANSPARENT) {
                android.graphics.Color.WHITE
            } else {
                current.box2TextColor
            }
            current.copy(
                layout = layout,
                box1BgColor = if (layout.usesSolidBoxes) ensureBoxBg1 else android.graphics.Color.TRANSPARENT,
                box2BgColor = if (layout.usesSolidBoxes) ensureBoxBg2 else android.graphics.Color.TRANSPARENT,
                box1TextColor = ensureText1,
                box2TextColor = ensureText2,
                textBlockX = layout.defaultX,
                textBlockY = layout.defaultY
            )
        }
    }

    fun updatePrimaryText(text: String) {
        hasUserEditedText = true
        updateConfig { it.copy(primaryText = text) }
    }

    fun updateSecondaryText(text: String) {
        hasUserEditedText = true
        updateConfig { it.copy(secondaryText = text) }
    }

    fun applySampleTexts(line1: String, line2: String) {
        hasUserEditedText = true
        updateConfig { it.copy(primaryText = line1, secondaryText = line2) }
    }

    fun swapPrimarySecondaryColors() {
        updateConfig {
            it.copy(
                box1BgColor = it.box2BgColor,
                box2BgColor = it.box1BgColor,
                box1TextColor = it.box2TextColor,
                box2TextColor = it.box1TextColor
            )
        }
    }

    fun selectFont(font: ThumbnailBanglaFont) {
        updateConfig { it.copy(font = font, customFontPath = null) }
    }

    fun selectKickerFont(font: ThumbnailBanglaFont) {
        updateConfig { it.copy(kickerFont = font, customFontPath = null) }
    }

    fun selectCustomFont(filePath: String) {
        updateConfig { it.copy(customFontPath = filePath) }
    }

    fun downloadOnlineFont(item: OnlineBanglaFontItem) {
        if (_uiState.value.downloadingFontId != null) return
        val destFile = File(customFontsDir(), item.fileName)
        if (destFile.exists() && destFile.length() > 1024L) {
            selectCustomFont(destFile.absolutePath)
            _uiState.update { it.copy(statusBanner = "'${item.bengaliName}' ফন্ট চালু করা হয়েছে!") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    downloadingFontId = item.id,
                    errorMessage = null,
                    statusBanner = null
                )
            }
            try {
                val conn = (URL(item.downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "UniqueDL-Android/1.0")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("সার্ভার রেসপন্স $code")
                }
                conn.inputStream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                conn.disconnect()

                val parsed = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
                if (parsed == null) {
                    destFile.delete()
                    throw IllegalStateException("ফন্ট ফাইলটি লোড করা যায়নি।")
                }

                _uiState.update { state ->
                    state.copy(
                        downloadingFontId = null,
                        config = state.config.copy(customFontPath = destFile.absolutePath),
                        statusBanner = "'${item.bengaliName}' ডাউনলোড হয়ে থাম্বনেইলে যুক্ত হয়েছে!",
                        errorMessage = null
                    )
                }
                refreshSavedCustomFonts()
                schedulePreviewRender(immediate = true)
            } catch (t: Throwable) {
                runCatching { destFile.delete() }
                _uiState.update {
                    it.copy(
                        downloadingFontId = null,
                        errorMessage = "অনলাইন ফন্ট ডাউনলোড ব্যর্থ: ইন্টারনেট চেক করে আবার চেষ্টা করুন।"
                    )
                }
            }
        }
    }

    fun importCustomFontUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                var rawName = "MyBanglaFont.ttf"
                runCatching {
                    appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val queried = cursor.getString(0)?.trim().orEmpty()
                                if (queried.isNotEmpty()) rawName = queried
                            }
                        }
                }
                val ext = if (rawName.endsWith(".otf", ignoreCase = true)) ".otf" else ".ttf"
                val safeBase = rawName.substringBeforeLast('.')
                    .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
                    .replace(Regex("\\s+"), "_")
                    .take(28)
                    .ifBlank { "BanglaFont_${System.currentTimeMillis() % 10000}" }
                val destFile = File(customFontsDir(), "$safeBase$ext")

                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                } ?: throw IllegalStateException("ফন্ট ফাইলটি পড়া যায়নি।")

                val parsed = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
                if (parsed == null) {
                    destFile.delete()
                    _uiState.update { it.copy(errorMessage = "সঠিক .ttf বা .otf বাংলা ফন্ট ফাইল সিলেক্ট করুন।") }
                    return@launch
                }

                _uiState.update { state ->
                    state.copy(
                        config = state.config.copy(customFontPath = destFile.absolutePath),
                        statusBanner = "কাস্টম ফন্ট '$safeBase' যুক্ত হয়েছে!",
                        errorMessage = null
                    )
                }
                refreshSavedCustomFonts()
                schedulePreviewRender(immediate = true)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(errorMessage = "ফন্ট ইমপোর্ট ব্যর্থ: ${t.localizedMessage ?: "সঠিক .ttf/.otf ফাইল দিন"}")
                }
            }
        }
    }

    fun deleteCustomFont(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(filePath).delete() }
            _uiState.update { state ->
                val resetPath = if (state.config.customFontPath == filePath) null else state.config.customFontPath
                state.copy(config = state.config.copy(customFontPath = resetPath))
            }
            refreshSavedCustomFonts()
            schedulePreviewRender(immediate = true)
        }
    }

    fun setBox1BgColor(color: Int) = updateConfig { it.copy(box1BgColor = color) }
    fun setBox1TextColor(color: Int) = updateConfig { it.copy(box1TextColor = color) }
    fun setBox2BgColor(color: Int) = updateConfig { it.copy(box2BgColor = color) }
    fun setBox2TextColor(color: Int) = updateConfig { it.copy(box2TextColor = color) }

    fun toggleBorder(enabled: Boolean) = updateConfig { it.copy(borderEnabled = enabled) }
    fun setBorderColor(color: Int) = updateConfig { it.copy(borderColor = color, borderEnabled = true) }
    fun setBorderThickness(value: Float) = updateConfig { it.copy(borderThickness = value.coerceIn(0.05f, 1f)) }

    fun toggleTextOutline(enabled: Boolean) = updateConfig { it.copy(textOutlineEnabled = enabled) }
    fun setTextOutlineColor(color: Int) = updateConfig { it.copy(textOutlineColor = color, textOutlineEnabled = true) }
    fun toggleGlossy3D(enabled: Boolean) = updateConfig { it.copy(glossy3DEffect = enabled) }
    fun setShadowIntensity(value: Float) = updateConfig { it.copy(shadowIntensity = value.coerceIn(0f, 1f)) }

    fun setTextScale(scale: Float) = updateConfig { it.copy(textScale = scale.coerceIn(0.65f, 1.45f)) }
    fun setHeroWordScale(scale: Float) = updateConfig { it.copy(heroWordScale = scale.coerceIn(1.5f, 3.4f)) }
    fun toggleBoxAutoFit(enabled: Boolean) = updateConfig { it.copy(boxAutoFit = enabled) }
    fun setManualBoxWidthRatio(ratio: Float) = updateConfig {
        it.copy(manualBoxWidthRatio = ratio.coerceIn(0.30f, 0.98f), boxAutoFit = false)
    }
    fun setBoxHeightScale(scale: Float) = updateConfig { it.copy(boxHeightScale = scale.coerceIn(0.72f, 1.55f)) }
    fun setBoxCornerRadius(radius: Float) = updateConfig { it.copy(boxCornerRadius = radius.coerceIn(0f, 22f)) }
    fun setBoxPaddingScale(scale: Float) = updateConfig { it.copy(boxPaddingScale = scale.coerceIn(0.55f, 1.85f)) }

    fun setTextPosition(x: Float, y: Float) = updateConfig(immediate = true) {
        it.copy(textBlockX = x.coerceIn(0.02f, 0.96f), textBlockY = y.coerceIn(0.08f, 0.94f))
    }

    // --- EXTRA CUSTOM TEXT LAYERS (Horror & Any Template) ---
    fun addExtraTextLayer(initialText: String = "ভয়ংকর সত্য ঘটনা!") {
        val current = _uiState.value.config
        val idx = current.extraTextLayers.size
        val defaultY = (0.20f + (idx % 4) * 0.14f).coerceIn(0.14f, 0.82f)
        val defaultX = if (current.layout == ThumbnailLayoutStyle.HORROR_HERO_LEFT) 0.72f else 0.50f
        val newLayer = ThumbnailExtraTextLayer(
            text = initialText,
            x = defaultX,
            y = defaultY,
            font = if (!current.layout.usesSolidBoxes) ThumbnailBanglaFont.SHORIF_ADOR else current.font,
            customFontPath = current.customFontPath,
            sizeScale = 1.0f,
            textColor = android.graphics.Color.parseColor("#FFEB00"),
            bgColor = android.graphics.Color.TRANSPARENT,
            outlineEnabled = true,
            outlineColor = android.graphics.Color.BLACK,
            shadowIntensity = 0.70f,
            rotationDeg = 0f
        )
        _uiState.update { state ->
            state.copy(
                selectedExtraLayerId = newLayer.id,
                config = state.config.copy(extraTextLayers = state.config.extraTextLayers + newLayer),
                savedUri = null,
                statusBanner = "নতুন টেক্সট লেয়ার যোগ হয়েছে — প্রিভিউতে টেনে যেকোনো জায়গায় বসান!"
            )
        }
        schedulePreviewRender(immediate = true)
    }

    fun selectExtraTextLayer(layerId: String?) {
        _uiState.update { it.copy(selectedExtraLayerId = layerId) }
    }

    fun updateExtraTextLayer(layerId: String, transform: (ThumbnailExtraTextLayer) -> ThumbnailExtraTextLayer) {
        updateConfig(immediate = false) { cfg ->
            cfg.copy(
                extraTextLayers = cfg.extraTextLayers.map { layer ->
                    if (layer.id == layerId) transform(layer) else layer
                }
            )
        }
    }

    fun moveExtraTextLayer(layerId: String, x: Float, y: Float) {
        updateConfig(immediate = true) { cfg ->
            cfg.copy(
                extraTextLayers = cfg.extraTextLayers.map { layer ->
                    if (layer.id == layerId) {
                        layer.copy(x = x.coerceIn(0.05f, 0.95f), y = y.coerceIn(0.06f, 0.94f))
                    } else layer
                }
            )
        }
    }

    fun duplicateExtraTextLayer(layerId: String) {
        val original = _uiState.value.config.extraTextLayers.firstOrNull { it.id == layerId } ?: return
        val copy = original.copy(
            id = java.util.UUID.randomUUID().toString(),
            y = (original.y + 0.10f).coerceAtMost(0.90f)
        )
        _uiState.update { state ->
            state.copy(
                selectedExtraLayerId = copy.id,
                config = state.config.copy(extraTextLayers = state.config.extraTextLayers + copy),
                savedUri = null
            )
        }
        schedulePreviewRender(immediate = true)
    }

    fun deleteExtraTextLayer(layerId: String) {
        _uiState.update { state ->
            val updated = state.config.extraTextLayers.filterNot { it.id == layerId }
            val nextSelected = if (state.selectedExtraLayerId == layerId) updated.lastOrNull()?.id else state.selectedExtraLayerId
            state.copy(
                selectedExtraLayerId = nextSelected,
                config = state.config.copy(extraTextLayers = updated),
                savedUri = null
            )
        }
        schedulePreviewRender(immediate = true)
    }

    // --- PERMANENT ON-DEVICE PROJECT FILES (.json + photo + Downloads .udlthumb export/import) ---
    fun refreshSavedProjects() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = ThumbnailProjectStore.listProjects(appContext)
            _uiState.update { it.copy(savedProjects = list) }
        }
    }

    fun updateActiveProjectTitle(title: String) {
        _uiState.update { it.copy(activeProjectTitle = title) }
    }

    fun saveCurrentProject(customTitle: String? = null, saveAsNewCopy: Boolean = false) {
        if (_uiState.value.isSavingProject) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProject = true, errorMessage = null, statusBanner = null) }
            val snap = _uiState.value
            val titleToUse = (customTitle ?: snap.activeProjectTitle).trim()
            val targetId = if (saveAsNewCopy) null else snap.activeProjectId
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ThumbnailProjectStore.saveProject(
                        context = appContext,
                        existingId = targetId,
                        title = titleToUse,
                        config = snap.config,
                        sourcePhoto = sourcePhotoBitmap,
                        photoDisplayName = snap.photoDisplayName,
                        previewBitmap = snap.previewBitmap
                    )
                }
            }
            result.onSuccess { saved ->
                val list = withContext(Dispatchers.IO) { ThumbnailProjectStore.listProjects(appContext) }
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        activeProjectId = saved.id,
                        activeProjectTitle = saved.title,
                        savedProjects = list,
                        statusBanner = "'${saved.title}' প্রজেক্ট ফাইল হিসেবে স্থায়ীভাবে সেভ হয়েছে!"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        errorMessage = err.localizedMessage ?: "প্রজেক্ট সেভ করা যায়নি।"
                    )
                }
            }
        }
    }

    fun loadSavedProject(projectId: String) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                ThumbnailProjectStore.loadProject(appContext, projectId)
            }
            if (loaded == null) {
                _uiState.update { it.copy(errorMessage = "প্রজেক্ট ফাইলটি খোলা যায়নি।") }
                return@launch
            }
            sourcePhotoBitmap = loaded.sourcePhoto
            hasUserEditedText = true
            _uiState.update {
                it.copy(
                    config = loaded.config,
                    hasPhoto = loaded.sourcePhoto != null,
                    photoDisplayName = loaded.photoDisplayName,
                    activeProjectId = loaded.id,
                    activeProjectTitle = loaded.title,
                    selectedExtraLayerId = null,
                    savedUri = null,
                    errorMessage = null,
                    statusBanner = "'${loaded.title}' প্রজেক্ট লোড হয়েছে — এখন ইচ্ছামতো এডিট করুন!"
                )
            }
            schedulePreviewRender(immediate = true)
        }
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            ThumbnailProjectStore.deleteProject(appContext, projectId)
            val list = ThumbnailProjectStore.listProjects(appContext)
            _uiState.update { state ->
                state.copy(
                    savedProjects = list,
                    activeProjectId = if (state.activeProjectId == projectId) null else state.activeProjectId,
                    statusBanner = "সেভ করা প্রজেক্ট মুছে ফেলা হয়েছে।"
                )
            }
        }
    }

    fun exportCurrentProjectFileToPhone(customTitle: String? = null) {
        if (_uiState.value.isSavingProject) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProject = true, errorMessage = null, statusBanner = null) }
            val snap = _uiState.value
            val title = (customTitle ?: snap.activeProjectTitle).trim()
                .ifBlank { snap.config.primaryText.replace('\n', ' ').trim().ifBlank { "My_Thumbnail" } }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // Save in internal permanent library too so it appears in the list immediately
                    val saved = ThumbnailProjectStore.saveProject(
                        context = appContext,
                        existingId = snap.activeProjectId,
                        title = title,
                        config = snap.config,
                        sourcePhoto = sourcePhotoBitmap,
                        photoDisplayName = snap.photoDisplayName,
                        previewBitmap = snap.previewBitmap
                    )
                    val (uri, fileName) = ThumbnailProjectStore.exportProjectFileToDownloads(
                        context = appContext,
                        title = saved.title,
                        config = snap.config,
                        sourcePhoto = sourcePhotoBitmap,
                        photoDisplayName = snap.photoDisplayName
                    )
                    Triple(saved, uri, fileName)
                }
            }
            result.onSuccess { (saved, uri, fileName) ->
                val list = withContext(Dispatchers.IO) { ThumbnailProjectStore.listProjects(appContext) }
                if (uri != null) {
                    _uiState.update {
                        it.copy(
                            isSavingProject = false,
                            activeProjectId = saved.id,
                            activeProjectTitle = saved.title,
                            savedProjects = list,
                            statusBanner = "ফাইল সেভ হয়েছে: Downloads/UniqueDL_Projects/$fileName"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isSavingProject = false,
                            savedProjects = list,
                            errorMessage = "ডাউনলোড ফোল্ডারে ফাইল এক্সপোর্ট করা যায়নি।"
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        errorMessage = err.localizedMessage ?: "প্রজেক্ট ফাইল এক্সপোর্ট ব্যর্থ হয়েছে।"
                    )
                }
            }
        }
    }

    fun exportSavedProjectToPhone(projectId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProject = true, errorMessage = null, statusBanner = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val loaded = ThumbnailProjectStore.loadProject(appContext, projectId)
                        ?: throw IllegalStateException("প্রজেক্ট পাওয়া যায়নি।")
                    val (uri, fileName) = ThumbnailProjectStore.exportProjectFileToDownloads(
                        context = appContext,
                        title = loaded.title,
                        config = loaded.config,
                        sourcePhoto = loaded.sourcePhoto,
                        photoDisplayName = loaded.photoDisplayName
                    )
                    loaded.sourcePhoto?.recycle()
                    uri to fileName
                }
            }
            result.onSuccess { (uri, fileName) ->
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        statusBanner = if (uri != null) "ডাউনলোডে ফাইল সেভ হয়েছে: UniqueDL_Projects/$fileName" else null,
                        errorMessage = if (uri == null) "ফাইল এক্সপোর্ট করা যায়নি।" else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        errorMessage = err.localizedMessage ?: "ফাইল এক্সপোর্ট ব্যর্থ হয়েছে।"
                    )
                }
            }
        }
    }

    fun importProjectFileUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProject = true, errorMessage = null, statusBanner = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val loaded = ThumbnailProjectStore.importProjectFromUri(appContext, uri)
                        ?: throw IllegalStateException("সঠিক .udlthumb প্রজেক্ট ফাইল সিলেক্ট করুন।")
                    val saved = ThumbnailProjectStore.saveProject(
                        context = appContext,
                        existingId = null,
                        title = loaded.title,
                        config = loaded.config,
                        sourcePhoto = loaded.sourcePhoto,
                        photoDisplayName = loaded.photoDisplayName,
                        previewBitmap = null
                    )
                    val list = ThumbnailProjectStore.listProjects(appContext)
                    Triple(loaded, saved, list)
                }
            }
            result.onSuccess { (loaded, saved, list) ->
                sourcePhotoBitmap = loaded.sourcePhoto
                hasUserEditedText = true
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        config = loaded.config,
                        hasPhoto = loaded.sourcePhoto != null,
                        photoDisplayName = loaded.photoDisplayName,
                        activeProjectId = saved.id,
                        activeProjectTitle = saved.title,
                        savedProjects = list,
                        selectedExtraLayerId = null,
                        savedUri = null,
                        statusBanner = "'${saved.title}' ফাইল থেকে লোড ও সেভ হয়েছে!"
                    )
                }
                schedulePreviewRender(immediate = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        errorMessage = err.localizedMessage ?: "প্রজেক্ট ফাইলটি পড়া যায়নি।"
                    )
                }
            }
        }
    }

    fun toggleCornerBadge(enabled: Boolean) = updateConfig { it.copy(showCornerBadge = enabled) }
    fun updateCornerBadgeTop(text: String) = updateConfig { it.copy(cornerBadgeTop = text) }
    fun updateCornerBadgeBottom(text: String) = updateConfig { it.copy(cornerBadgeBottom = text) }
    fun setCornerBadgeTopColor(color: Int) = updateConfig { it.copy(cornerBadgeTopColor = color) }

    fun setPhotoZoom(zoom: Float) = updateConfig { it.copy(photoZoom = zoom.coerceIn(1.0f, 2.0f)) }
    fun setPhotoOffset(x: Float, y: Float) = updateConfig {
        it.copy(photoOffsetX = x.coerceIn(0f, 1f), photoOffsetY = y.coerceIn(0f, 1f))
    }
    fun setPhotoContrast(value: Float) = updateConfig { it.copy(photoContrast = value.coerceIn(0.85f, 1.45f)) }
    fun setPhotoSaturation(value: Float) = updateConfig { it.copy(photoSaturation = value.coerceIn(0.5f, 1.5f)) }
    fun setVignetteIntensity(value: Float) = updateConfig { it.copy(vignetteIntensity = value.coerceIn(0f, 0.8f)) }

    fun setWatermarkText(text: String) = updateConfig { it.copy(watermarkText = text) }
    fun setWatermarkColor(color: Int) = updateConfig { it.copy(watermarkColor = color) }
    fun setWatermarkAlpha(alpha: Float) = updateConfig { it.copy(watermarkAlpha = alpha.coerceIn(0.15f, 1.0f)) }

    fun dismissMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    fun saveThumbnailToGallery(onSaved: ((Uri) -> Unit)? = null) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, statusBanner = null) }
            val cfg = _uiState.value.config
            val savedUri = withContext(Dispatchers.Default) {
                val hdBitmap = ThumbnailStudioRenderer.render(
                    context = appContext,
                    sourcePhoto = sourcePhotoBitmap,
                    config = cfg,
                    width = ThumbnailStudioRenderer.EXPORT_WIDTH,
                    height = ThumbnailStudioRenderer.EXPORT_HEIGHT
                )
                try {
                    MediaSaver.saveBitmapToGallery(
                        context = appContext,
                        bitmap = hdBitmap,
                        filenamePrefix = "YT_Thumbnail"
                    )
                } finally {
                    hdBitmap.recycle()
                }
            }
            if (savedUri != null) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedUri = savedUri,
                        statusBanner = "HD থাম্বনেইল (1280×720) গ্যালারিতে Pictures/UniqueDL ফোল্ডারে সেভ হয়েছে!"
                    )
                }
                onSaved?.invoke(savedUri)
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "থাম্বনেইল সেভ করা যায়নি। আবার চেষ্টা করুন।"
                    )
                }
            }
        }
    }

    private fun updateConfig(immediate: Boolean = false, transform: (ThumbnailStudioConfig) -> ThumbnailStudioConfig) {
        _uiState.update { state ->
            state.copy(
                config = transform(state.config),
                savedUri = null,
                errorMessage = null
            )
        }
        schedulePreviewRender(immediate = immediate)
    }

    private fun schedulePreviewRender(immediate: Boolean = false) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch(Dispatchers.Default) {
            if (!immediate) delay(28L)
            val cfg = _uiState.value.config
            val rendered = ThumbnailStudioRenderer.render(
                context = appContext,
                sourcePhoto = sourcePhotoBitmap,
                config = cfg,
                width = ThumbnailStudioRenderer.PREVIEW_WIDTH,
                height = ThumbnailStudioRenderer.PREVIEW_HEIGHT
            )
            _uiState.update { it.copy(previewBitmap = rendered) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sourcePhotoBitmap?.recycle()
        sourcePhotoBitmap = null
    }
}
