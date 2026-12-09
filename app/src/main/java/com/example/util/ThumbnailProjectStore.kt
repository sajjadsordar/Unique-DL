package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.example.data.model.SavedThumbnailProject
import com.example.data.model.ThumbnailBanglaFont
import com.example.data.model.ThumbnailExtraTextLayer
import com.example.data.model.ThumbnailLayoutStyle
import com.example.data.model.ThumbnailPreset
import com.example.data.model.ThumbnailStudioConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Permanent on-device file storage for YouTube Thumbnail Studio projects & custom templates.
 * - Stores editable projects persistently under `filesDir/thumbnail_projects/<id>/` (with photo + preview).
 * - Exports & imports self-contained `.udlthumb` JSON project files to `Downloads/UniqueDL_Projects/`
 *   so users always have real permanent files in their phone storage.
 */
object ThumbnailProjectStore {

    private const val PROJECTS_DIR = "thumbnail_projects"
    private const val PROJECT_JSON = "project.json"
    private const val SOURCE_PHOTO_JPG = "source_photo.jpg"
    private const val PREVIEW_JPG = "preview.jpg"

    data class LoadedThumbnailProject(
        val id: String,
        val title: String,
        val config: ThumbnailStudioConfig,
        val sourcePhoto: Bitmap?,
        val photoDisplayName: String
    )

    private fun rootDir(context: Context): File =
        File(context.filesDir, PROJECTS_DIR).apply { mkdirs() }

    fun listProjects(context: Context): List<SavedThumbnailProject> {
        val dirs = rootDir(context).listFiles { f -> f.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val jsonFile = File(dir, PROJECT_JSON)
            if (!jsonFile.exists()) return@mapNotNull null
            runCatching {
                val root = JSONObject(jsonFile.readText(Charsets.UTF_8))
                val cfg = parseConfig(root.getJSONObject("config"))
                val previewFile = File(dir, PREVIEW_JPG)
                val photoFile = File(dir, SOURCE_PHOTO_JPG)
                SavedThumbnailProject(
                    id = root.optString("id", dir.name),
                    title = root.optString("title", cfg.primaryText.ifBlank { "Untitled Thumbnail" }),
                    updatedAtMs = root.optLong("updatedAtMs", jsonFile.lastModified()),
                    layoutName = cfg.layout.bengaliName,
                    previewPath = previewFile.takeIf { it.exists() }?.absolutePath,
                    hasPhoto = photoFile.exists(),
                    extraLayerCount = cfg.extraTextLayers.size
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    fun saveProject(
        context: Context,
        existingId: String?,
        title: String,
        config: ThumbnailStudioConfig,
        sourcePhoto: Bitmap?,
        photoDisplayName: String,
        previewBitmap: Bitmap?
    ): SavedThumbnailProject {
        val projectId = existingId?.takeIf { it.isNotBlank() }
            ?: "proj_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val dir = File(rootDir(context), projectId).apply { mkdirs() }
        val now = System.currentTimeMillis()
        val safeTitle = title.trim().ifBlank {
            listOf(config.primaryText, config.secondaryText)
                .map { it.replace('\n', ' ').trim() }
                .firstOrNull { it.isNotEmpty() }
                ?.take(32)
                ?: "থাম্বনেইল প্রজেক্ট"
        }

        val photoFile = File(dir, SOURCE_PHOTO_JPG)
        if (sourcePhoto != null && !sourcePhoto.isRecycled) {
            FileOutputStream(photoFile).use { out ->
                sourcePhoto.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        } else if (photoFile.exists()) {
            photoFile.delete()
        }

        val previewFile = File(dir, PREVIEW_JPG)
        val previewToSave = previewBitmap ?: ThumbnailStudioRenderer.render(
            context = context,
            sourcePhoto = sourcePhoto,
            config = config,
            width = ThumbnailStudioRenderer.PREVIEW_WIDTH,
            height = ThumbnailStudioRenderer.PREVIEW_HEIGHT
        )
        FileOutputStream(previewFile).use { out ->
            previewToSave.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        if (previewBitmap == null && !previewToSave.isRecycled) {
            previewToSave.recycle()
        }

        val payload = JSONObject().apply {
            put("version", 1)
            put("id", projectId)
            put("title", safeTitle)
            put("updatedAtMs", now)
            put("photoDisplayName", photoDisplayName)
            put("config", serializeConfig(config))
        }
        File(dir, PROJECT_JSON).writeText(payload.toString(2), Charsets.UTF_8)

        return SavedThumbnailProject(
            id = projectId,
            title = safeTitle,
            updatedAtMs = now,
            layoutName = config.layout.bengaliName,
            previewPath = previewFile.absolutePath,
            hasPhoto = photoFile.exists(),
            extraLayerCount = config.extraTextLayers.size
        )
    }

    fun loadProject(context: Context, projectId: String): LoadedThumbnailProject? {
        val dir = File(rootDir(context), projectId)
        val jsonFile = File(dir, PROJECT_JSON)
        if (!jsonFile.exists()) return null
        return runCatching {
            val root = JSONObject(jsonFile.readText(Charsets.UTF_8))
            val config = parseConfig(root.getJSONObject("config"))
            val photoFile = File(dir, SOURCE_PHOTO_JPG)
            val bmp = if (photoFile.exists()) {
                BitmapFactory.decodeFile(photoFile.absolutePath)
            } else null
            LoadedThumbnailProject(
                id = root.optString("id", projectId),
                title = root.optString("title", "থাম্বনেইল প্রজেক্ট"),
                config = config,
                sourcePhoto = bmp,
                photoDisplayName = root.optString("photoDisplayName", "")
            )
        }.getOrNull()
    }

    fun deleteProject(context: Context, projectId: String): Boolean {
        val dir = File(rootDir(context), projectId)
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    /**
     * Exports a self-contained portable `.udlthumb` file directly to the phone's
     * `Downloads/UniqueDL_Projects/` folder (including optional embedded photo) so it stays
     * permanently accessible in the phone's File Manager.
     */
    fun exportProjectFileToDownloads(
        context: Context,
        title: String,
        config: ThumbnailStudioConfig,
        sourcePhoto: Bitmap?,
        photoDisplayName: String
    ): Pair<Uri?, String> {
        val safeName = title.trim()
            .replace(Regex("[^\\p{L}\\p{N}_\\- ]"), "")
            .replace(Regex("\\s+"), "_")
            .take(28)
            .ifBlank { "Thumbnail_Project" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${safeName}_$stamp.udlthumb"

        val payload = JSONObject().apply {
            put("app", "UniqueDL_ThumbnailStudio")
            put("version", 1)
            put("title", title.trim().ifBlank { safeName })
            put("exportedAtMs", System.currentTimeMillis())
            put("photoDisplayName", photoDisplayName)
            put("config", serializeConfig(config))
            if (sourcePhoto != null && !sourcePhoto.isRecycled) {
                val scaled = scaleDownForPortableFile(sourcePhoto, 1400)
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, baos)
                if (scaled != sourcePhoto) scaled.recycle()
                put("photoBase64", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
            }
        }
        val bytes = payload.toString(2).toByteArray(Charsets.UTF_8)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/UniqueDL_Projects")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri to fileName
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "UniqueDL_Projects"
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeBytes(bytes)
            Uri.fromFile(outFile) to fileName
        }
    }

    fun importProjectFromUri(context: Context, uri: Uri): LoadedThumbnailProject? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: return null
            val root = JSONObject(raw)
            val config = parseConfig(root.getJSONObject("config"))
            val photoB64 = root.optString("photoBase64", "")
            val bmp = if (photoB64.isNotBlank()) {
                val decoded = Base64.decode(photoB64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
            } else null
            LoadedThumbnailProject(
                id = root.optString("id", ""),
                title = root.optString("title", "ইমপোর্টেড প্রজেক্ট"),
                config = config,
                sourcePhoto = bmp,
                photoDisplayName = root.optString("photoDisplayName", "")
            )
        }.getOrNull()
    }

    private fun scaleDownForPortableFile(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun serializeConfig(c: ThumbnailStudioConfig): JSONObject {
        val layersArr = JSONArray()
        c.extraTextLayers.forEach { layer ->
            layersArr.put(
                JSONObject().apply {
                    put("id", layer.id)
                    put("text", layer.text)
                    put("x", layer.x.toDouble())
                    put("y", layer.y.toDouble())
                    put("font", layer.font.name)
                    put("customFontPath", layer.customFontPath ?: JSONObject.NULL)
                    put("sizeScale", layer.sizeScale.toDouble())
                    put("textColor", layer.textColor)
                    put("bgColor", layer.bgColor)
                    put("outlineEnabled", layer.outlineEnabled)
                    put("outlineColor", layer.outlineColor)
                    put("shadowIntensity", layer.shadowIntensity.toDouble())
                    put("rotationDeg", layer.rotationDeg.toDouble())
                }
            )
        }

        return JSONObject().apply {
            put("preset", c.preset.name)
            put("layout", c.layout.name)
            put("primaryText", c.primaryText)
            put("secondaryText", c.secondaryText)
            put("box1BgColor", c.box1BgColor)
            put("box1TextColor", c.box1TextColor)
            put("box2BgColor", c.box2BgColor)
            put("box2TextColor", c.box2TextColor)
            put("borderEnabled", c.borderEnabled)
            put("borderColor", c.borderColor)
            put("borderThickness", c.borderThickness.toDouble())
            put("font", c.font.name)
            put("kickerFont", c.kickerFont.name)
            put("customFontPath", c.customFontPath ?: JSONObject.NULL)
            put("textScale", c.textScale.toDouble())
            put("heroWordScale", c.heroWordScale.toDouble())
            put("boxAutoFit", c.boxAutoFit)
            put("manualBoxWidthRatio", c.manualBoxWidthRatio.toDouble())
            put("boxHeightScale", c.boxHeightScale.toDouble())
            put("boxCornerRadius", c.boxCornerRadius.toDouble())
            put("boxPaddingScale", c.boxPaddingScale.toDouble())
            put("textOutlineEnabled", c.textOutlineEnabled)
            put("textOutlineColor", c.textOutlineColor)
            put("shadowIntensity", c.shadowIntensity.toDouble())
            put("glossy3DEffect", c.glossy3DEffect)
            put("textBlockX", c.textBlockX.toDouble())
            put("textBlockY", c.textBlockY.toDouble())
            put("showCornerBadge", c.showCornerBadge)
            put("cornerBadgeTop", c.cornerBadgeTop)
            put("cornerBadgeBottom", c.cornerBadgeBottom)
            put("cornerBadgeTopColor", c.cornerBadgeTopColor)
            put("cornerBadgeBottomColor", c.cornerBadgeBottomColor)
            put("photoZoom", c.photoZoom.toDouble())
            put("photoOffsetX", c.photoOffsetX.toDouble())
            put("photoOffsetY", c.photoOffsetY.toDouble())
            put("photoContrast", c.photoContrast.toDouble())
            put("photoSaturation", c.photoSaturation.toDouble())
            put("vignetteIntensity", c.vignetteIntensity.toDouble())
            put("watermarkText", c.watermarkText)
            put("watermarkColor", c.watermarkColor)
            put("watermarkAlpha", c.watermarkAlpha.toDouble())
            put("extraTextLayers", layersArr)
        }
    }

    private fun parseConfig(o: JSONObject): ThumbnailStudioConfig {
        val preset = ThumbnailPreset.entries.firstOrNull { it.name == o.optString("preset") }
            ?: ThumbnailPreset.YELLOW_BLACK_SPLIT
        val layout = ThumbnailLayoutStyle.entries.firstOrNull { it.name == o.optString("layout") }
            ?: preset.layout
        val font = ThumbnailBanglaFont.entries.firstOrNull { it.name == o.optString("font") }
            ?: preset.font
        val kickerFont = ThumbnailBanglaFont.entries.firstOrNull { it.name == o.optString("kickerFont") }
            ?: preset.kickerFont

        val rawCustomFont = o.optString("customFontPath", "").takeIf { it.isNotBlank() && it != "null" && File(it).exists() }

        val layers = mutableListOf<ThumbnailExtraTextLayer>()
        val layersArr = o.optJSONArray("extraTextLayers")
        if (layersArr != null) {
            for (i in 0 until layersArr.length()) {
                val lo = layersArr.optJSONObject(i) ?: continue
                val lFont = ThumbnailBanglaFont.entries.firstOrNull { it.name == lo.optString("font") }
                    ?: ThumbnailBanglaFont.SHORIF_ADOR
                val lCustomPath = lo.optString("customFontPath", "")
                    .takeIf { it.isNotBlank() && it != "null" && File(it).exists() }
                layers.add(
                    ThumbnailExtraTextLayer(
                        id = lo.optString("id", UUID.randomUUID().toString()),
                        text = lo.optString("text", ""),
                        x = lo.optDouble("x", 0.50).toFloat(),
                        y = lo.optDouble("y", 0.25).toFloat(),
                        font = lFont,
                        customFontPath = lCustomPath,
                        sizeScale = lo.optDouble("sizeScale", 1.0).toFloat(),
                        textColor = lo.optInt("textColor", android.graphics.Color.YELLOW),
                        bgColor = lo.optInt("bgColor", android.graphics.Color.TRANSPARENT),
                        outlineEnabled = lo.optBoolean("outlineEnabled", true),
                        outlineColor = lo.optInt("outlineColor", android.graphics.Color.BLACK),
                        shadowIntensity = lo.optDouble("shadowIntensity", 0.65).toFloat(),
                        rotationDeg = lo.optDouble("rotationDeg", 0.0).toFloat()
                    )
                )
            }
        }

        return ThumbnailStudioConfig(
            preset = preset,
            layout = layout,
            primaryText = o.optString("primaryText", preset.sampleLine1),
            secondaryText = o.optString("secondaryText", preset.sampleLine2),
            box1BgColor = o.optInt("box1BgColor", preset.box1BgColor),
            box1TextColor = o.optInt("box1TextColor", preset.box1TextColor),
            box2BgColor = o.optInt("box2BgColor", preset.box2BgColor),
            box2TextColor = o.optInt("box2TextColor", preset.box2TextColor),
            borderEnabled = o.optBoolean("borderEnabled", preset.borderEnabled),
            borderColor = o.optInt("borderColor", preset.borderColor),
            borderThickness = o.optDouble("borderThickness", preset.borderThickness.toDouble()).toFloat(),
            font = font,
            kickerFont = kickerFont,
            customFontPath = rawCustomFont,
            textScale = o.optDouble("textScale", preset.defaultTextScale.toDouble()).toFloat(),
            heroWordScale = o.optDouble("heroWordScale", preset.defaultHeroScale.toDouble()).toFloat(),
            boxAutoFit = o.optBoolean("boxAutoFit", true),
            manualBoxWidthRatio = o.optDouble("manualBoxWidthRatio", 0.78).toFloat(),
            boxHeightScale = o.optDouble("boxHeightScale", 1.0).toFloat(),
            boxCornerRadius = o.optDouble("boxCornerRadius", 0.0).toFloat(),
            boxPaddingScale = o.optDouble("boxPaddingScale", 1.0).toFloat(),
            textOutlineEnabled = o.optBoolean("textOutlineEnabled", preset.textOutlineEnabled),
            textOutlineColor = o.optInt("textOutlineColor", preset.textOutlineColor),
            shadowIntensity = o.optDouble("shadowIntensity", preset.shadowIntensity.toDouble()).toFloat(),
            glossy3DEffect = o.optBoolean("glossy3DEffect", preset.glossy3DEffect),
            textBlockX = o.optDouble("textBlockX", preset.defaultX.toDouble()).toFloat(),
            textBlockY = o.optDouble("textBlockY", preset.defaultY.toDouble()).toFloat(),
            showCornerBadge = o.optBoolean("showCornerBadge", preset.showCornerBadge),
            cornerBadgeTop = o.optString("cornerBadgeTop", preset.cornerBadgeTop),
            cornerBadgeBottom = o.optString("cornerBadgeBottom", preset.cornerBadgeBottom),
            cornerBadgeTopColor = o.optInt("cornerBadgeTopColor", android.graphics.Color.parseColor("#FFEA00")),
            cornerBadgeBottomColor = o.optInt("cornerBadgeBottomColor", android.graphics.Color.WHITE),
            photoZoom = o.optDouble("photoZoom", 1.0).toFloat(),
            photoOffsetX = o.optDouble("photoOffsetX", 0.5).toFloat(),
            photoOffsetY = o.optDouble("photoOffsetY", 0.5).toFloat(),
            photoContrast = o.optDouble("photoContrast", 1.0).toFloat(),
            photoSaturation = o.optDouble("photoSaturation", 1.0).toFloat(),
            vignetteIntensity = o.optDouble("vignetteIntensity", preset.vignetteIntensity.toDouble()).toFloat(),
            watermarkText = o.optString("watermarkText", ""),
            watermarkColor = o.optInt("watermarkColor", android.graphics.Color.WHITE),
            watermarkAlpha = o.optDouble("watermarkAlpha", 0.45).toFloat(),
            extraTextLayers = layers
        )
    }
}
