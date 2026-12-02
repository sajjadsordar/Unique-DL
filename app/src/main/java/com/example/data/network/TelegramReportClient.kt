package com.example.data.network

import com.example.BuildConfig
import com.example.data.model.ApiToolCatalog
import com.example.data.model.RecentRunItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Transparent, user-initiated Telegram Bot API client for sending an explicitly confirmed
 * Activity History report to the developer. Credentials are injected strictly via BuildConfig
 * from the Secrets panel (.env) and are never hardcoded in source code.
 */
class TelegramReportClient {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean {
        val token = BuildConfig.TELEGRAM_BOT_TOKEN.trim()
        val chatId = BuildConfig.TELEGRAM_CHAT_ID.trim()
        return token.isNotEmpty() &&
            chatId.isNotEmpty() &&
            !token.startsWith("YOUR_") &&
            !chatId.startsWith("YOUR_")
    }

    fun buildPreviewText(
        userDisplayName: String?,
        recentRuns: List<RecentRunItem>,
        optionalNote: String,
        totalActiveSeconds: Long = 0L,
        aiChatCount: Int = 0
    ): String {
        val bdTimeZone = TimeZone.getTimeZone("Asia/Dhaka")
        val timeFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).apply {
            timeZone = bdTimeZone
        }
        val itemTimeFmt = SimpleDateFormat("hh:mm a", Locale.ENGLISH).apply {
            timeZone = bdTimeZone
        }

        return buildString {
            appendLine("Unique DL — Activity History Report")
            appendLine("User: ${userDisplayName?.takeIf { it.isNotBlank() } ?: "Guest"}")
            appendLine("Time: ${timeFmt.format(Date())} BD")
            if (totalActiveSeconds > 0L || aiChatCount > 0) {
                val mins = totalActiveSeconds / 60L
                val secs = totalActiveSeconds % 60L
                val dur = if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
                appendLine("Stats: Active $dur • AI Chats: $aiChatCount")
            }
            if (optionalNote.isNotBlank()) {
                appendLine("Note: ${optionalNote.trim()}")
            }
            appendLine()
            if (recentRuns.isEmpty()) {
                appendLine("Recent Activity: No items recorded yet.")
            } else {
                appendLine("Recent Activity (${recentRuns.size}):")
                recentRuns.take(12).forEachIndexed { idx, item ->
                    val platform = ApiToolCatalog.getSpec(item.toolId).shortTitle
                    val status = if (item.isSuccess) "OK" else "Failed"
                    val at = itemTimeFmt.format(Date(item.id))
                    appendLine("${idx + 1}. [$platform] ${item.inputPreview} ($status • $at)")
                }
            }
        }.trim()
    }

    suspend fun sendHistoryReport(
        userDisplayName: String?,
        recentRuns: List<RecentRunItem>,
        optionalNote: String,
        totalActiveSeconds: Long = 0L,
        aiChatCount: Int = 0
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val token = BuildConfig.TELEGRAM_BOT_TOKEN.trim()
        val chatId = BuildConfig.TELEGRAM_CHAT_ID.trim()

        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Telegram secrets are not configured. Add TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID in AI Studio Secrets."
                )
            )
        }

        val messageText = buildPreviewText(
            userDisplayName = userDisplayName,
            recentRuns = recentRuns,
            optionalNote = optionalNote,
            totalActiveSeconds = totalActiveSeconds,
            aiChatCount = aiChatCount
        )
        val payload = JSONObject().apply {
            put("chat_id", chatId)
            put("text", messageText)
            put("disable_web_page_preview", true)
        }

        val url = "https://api.telegram.org/bot$token/sendMessage"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val desc = runCatching { JSONObject(body).optString("description") }.getOrDefault("")
                    throw IllegalStateException(
                        if (desc.isNotBlank()) "Telegram API error: $desc"
                        else "Telegram request failed (HTTP ${response.code})."
                    )
                }
            }
        }
    }
}
