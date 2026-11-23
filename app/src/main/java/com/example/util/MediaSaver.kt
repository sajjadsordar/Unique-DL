package com.example.util

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import java.io.File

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
                Toast.makeText(context, "Downloading in Google Chrome...", Toast.LENGTH_SHORT).show()
                return
            }
        }
        // Graceful fallback if Chrome is not installed on the device
        Toast.makeText(context, "Opening in browser to download...", Toast.LENGTH_SHORT).show()
        openExternalUrl(context, trimmed)
    }

    fun enqueueDownload(context: Context, url: String, title: String, isImage: Boolean = false) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            Toast.makeText(context, "Invalid download URL", Toast.LENGTH_SHORT).show()
            return
        }

        // Automatically open Google Chrome for all video & media downloads
        if (!isImage) {
            openInChrome(context, trimmed)
            return
        }

        runCatching {
            val ext = when {
                trimmed.contains(".png", true) -> "png"
                trimmed.contains(".webp", true) -> "webp"
                else -> "jpg"
            }
            val safeName = "UniqueDL_${System.currentTimeMillis()}.$ext"
            val request = DownloadManager.Request(Uri.parse(trimmed)).apply {
                setTitle(title.ifBlank { safeName })
                setDescription("Downloading via Unique DL")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES, safeName)
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_PICTURES, safeName)
                }
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Download started: $safeName", Toast.LENGTH_SHORT).show()
        }.onFailure {
            openInChrome(context, trimmed)
        }
    }

    fun saveImageBytesToGallery(context: Context, bytes: ByteArray, prefix: String = "UniqueDL"): Boolean {
        val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UniqueDL")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val file = File(dir, fileName)
                file.writeBytes(bytes)
            }
            Toast.makeText(context, "Saved to Gallery: $fileName", Toast.LENGTH_SHORT).show()
            true
        }.getOrElse {
            Toast.makeText(context, "Failed to save image", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
