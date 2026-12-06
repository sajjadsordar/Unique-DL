package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaSaver {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun readClipboard(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip
        if (clip != null && clip.itemCount > 0) {
            return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
        }
        return null
    }

    fun openExternalUrl(context: Context, url: String) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            Toast.makeText(context, "Invalid URL", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    fun openInChrome(context: Context, url: String) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            Toast.makeText(context, "Invalid download URL", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse(trimmed)
        val chromePackages = listOf("com.android.chrome", "com.chrome.beta", "com.chrome.dev")
        for (pkg in chromePackages) {
            val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(chromeIntent)
                true
            }.getOrDefault(false)
            if (launched) {
                Toast.makeText(context, "Opening in Google Chrome to download...", Toast.LENGTH_SHORT).show()
                return
            }
        }
        Toast.makeText(context, "Opening in browser to download...", Toast.LENGTH_SHORT).show()
        openExternalUrl(context, trimmed)
    }

    /**
     * Routes ALL downloads (videos, audio, thumbnails, banners, or any file)
     * directly to Google Chrome for reliable downloading.
     */
    fun downloadViaChrome(context: Context, url: String) {
        openInChrome(context, url)
    }

    /**
     * Saves a rendered News Card bitmap as a lossless PNG into Pictures/UniqueDL via MediaStore
     * without requiring broad legacy storage permissions.
     */
    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filenamePrefix: String = "JodiSottiHoto"
    ): Uri? = withContext(Dispatchers.IO) {
        val fileName = "${filenamePrefix}_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UniqueDL")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = runCatching {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        }.getOrNull() ?: return@withContext null

        val saved = runCatching {
            resolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            } ?: false
        }.getOrDefault(false)

        if (saved) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                runCatching { resolver.update(uri, doneValues, null, null) }
            }
            uri
        } else {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun shareImageUri(context: Context, uri: Uri, caption: String = "") {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, caption)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share News Card"))
        }.onFailure {
            Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Saves an exported audio file directly into the phone's Downloads/UniqueDL folder
     * via zero-permission MediaStore.Downloads (API 29+) or MediaStore.Audio (API 24-28).
     */
    suspend fun saveAudioFileToDownloads(
        context: Context,
        sourceFile: java.io.File,
        displayName: String,
        mimeType: String
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/UniqueDL")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val uri = runCatching { resolver.insert(collectionUri, values) }.getOrNull()
            ?: return@withContext null

        val copied = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 16 * 1024)
                }
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)

        if (copied) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                runCatching { resolver.update(uri, doneValues, null, null) }
            }
            uri
        } else {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun shareAudioUri(context: Context, uri: Uri, mimeType: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Cleaned Audio"))
        }.onFailure {
            Toast.makeText(context, "Unable to share audio file", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Saves an exported MP4 video part directly into Movies/UniqueDL via zero-permission MediaStore
     * so it appears immediately in the phone Gallery and Facebook upload picker.
     */
    suspend fun saveVideoFileToMovies(
        context: Context,
        sourceFile: java.io.File,
        displayName: String
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/UniqueDL")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val uri = runCatching {
            resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return@withContext null

        val copied = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 32 * 1024)
                }
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)

        if (copied) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                runCatching { resolver.update(uri, doneValues, null, null) }
            }
            uri
        } else {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun shareVideoUri(context: Context, uri: Uri, caption: String = "") {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, caption)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Video Part"))
        }.onFailure {
            Toast.makeText(context, "Unable to share video file", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Saves a UTF-8 plain text file directly into Downloads/UniqueDL via zero-permission MediaStore
     * so users can open it in any Notepad app or keep a backup of split scripts.
     */
    suspend fun saveTextFileToDownloads(
        context: Context,
        displayName: String,
        content: String
    ): Uri? = withContext(Dispatchers.IO) {
        val safeName = if (displayName.endsWith(".txt", ignoreCase = true)) {
            displayName
        } else {
            "$displayName.txt"
        }
        val resolver = context.contentResolver
        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/UniqueDL")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val uri = runCatching { resolver.insert(collectionUri, values) }.getOrNull()
            ?: return@withContext null

        val written = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)

        if (written) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                runCatching { resolver.update(uri, doneValues, null, null) }
            }
            uri
        } else {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun shareText(context: Context, title: String, content: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, content)
            }
            context.startActivity(Intent.createChooser(intent, "Share via"))
        }
    }

    fun dialNumber(context: Context, number: String) {
        val clean = number.filter { it.isDigit() || it == '+' }
        if (clean.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            context.startActivity(intent)
        }
    }

    fun openWhatsAppChat(context: Context, number: String) {
        val digits = number.filter { it.isDigit() }
        val intl = if (digits.startsWith("01") && digits.length == 11) "88$digits" else digits
        if (intl.isBlank()) return
        openExternalUrl(context, "https://wa.me/$intl")
    }

    fun openTelegramByNumber(context: Context, number: String) {
        val digits = number.filter { it.isDigit() }
        val intl = if (digits.startsWith("01") && digits.length == 11) "88$digits" else digits
        if (intl.isBlank()) return
        openExternalUrl(context, "https://t.me/+$intl")
    }
}
