package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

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
