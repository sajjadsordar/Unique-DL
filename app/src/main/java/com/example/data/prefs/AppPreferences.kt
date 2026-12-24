package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ApiToolId
import com.example.data.model.RecentRunItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "unique_dl_prefs"
)

data class LocalActivitySnapshot(
    val recentRuns: List<RecentRunItem> = emptyList(),
    val toolUsageCounts: Map<ApiToolId, Int> = emptyMap(),
    val totalExecutions: Int = 0,
    val aiChatCount: Int = 0,
    val totalActiveSeconds: Long = 0L,
    val lastActiveAtMillis: Long = 0L
)

class AppPreferences(private val context: Context) {

    companion object {
        const val DEVELOPER_NAME = "Sajjad Sordar"
        private const val MAX_STORED_RUNS = 25

        private val KEY_DARK_MODE = booleanPreferencesKey("theme_dark_obsidian_v3")
        private val KEY_USER_DISPLAY_NAME = stringPreferencesKey("user_display_name_v1")
        private val KEY_ACTIVITY_HISTORY_JSON = stringPreferencesKey("local_activity_history_v1")
        private val KEY_TOOL_USAGE_JSON = stringPreferencesKey("local_tool_usage_v1")
        private val KEY_TOTAL_EXECUTIONS = intPreferencesKey("local_total_executions_v1")
        private val KEY_AI_CHAT_COUNT = intPreferencesKey("local_ai_chat_count_v1")
        private val KEY_TOTAL_ACTIVE_SECONDS = longPreferencesKey("local_total_active_seconds_v1")
        private val KEY_LAST_ACTIVE_MILLIS = longPreferencesKey("local_last_active_millis_v1")
        private val KEY_SELECTED_SERVERS_JSON = stringPreferencesKey("selected_api_servers_v1")
        private val KEY_AI_AUTO_CAPTION = booleanPreferencesKey("ai_chat_auto_caption_v1")
        private val KEY_FB_PROFILE_BACKEND_URL = stringPreferencesKey("fb_profile_backend_url_v1")
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DARK_MODE] ?: true
    }

    val userDisplayName: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_DISPLAY_NAME]?.trim()?.takeIf { it.isNotEmpty() }
    }

    val activitySnapshot: Flow<LocalActivitySnapshot> = context.dataStore.data.map { prefs ->
        LocalActivitySnapshot(
            recentRuns = decodeRecentRuns(prefs[KEY_ACTIVITY_HISTORY_JSON]),
            toolUsageCounts = decodeToolUsage(prefs[KEY_TOOL_USAGE_JSON]),
            totalExecutions = prefs[KEY_TOTAL_EXECUTIONS] ?: 0,
            aiChatCount = prefs[KEY_AI_CHAT_COUNT] ?: 0,
            totalActiveSeconds = prefs[KEY_TOTAL_ACTIVE_SECONDS] ?: 0L,
            lastActiveAtMillis = prefs[KEY_LAST_ACTIVE_MILLIS] ?: 0L
        )
    }

    val selectedServers: Flow<Map<ApiToolId, String>> = context.dataStore.data.map { prefs ->
        decodeSelectedServers(prefs[KEY_SELECTED_SERVERS_JSON])
    }

    val autoCaptionInChat: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AI_AUTO_CAPTION] ?: true
    }

    val fbProfileBackendUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_FB_PROFILE_BACKEND_URL].orEmpty()
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DARK_MODE] = enabled
        }
    }

    suspend fun setUserDisplayName(name: String) {
        val cleaned = name.trim().take(28)
        context.dataStore.edit { prefs ->
            if (cleaned.isNotEmpty()) {
                prefs[KEY_USER_DISPLAY_NAME] = cleaned
            }
        }
    }

    suspend fun recordToolRun(item: RecentRunItem) {
        context.dataStore.edit { prefs ->
            val currentRuns = decodeRecentRuns(prefs[KEY_ACTIVITY_HISTORY_JSON])
            val updatedRuns = (listOf(item) + currentRuns).take(MAX_STORED_RUNS)
            prefs[KEY_ACTIVITY_HISTORY_JSON] = encodeRecentRuns(updatedRuns)

            val currentCounts = decodeToolUsage(prefs[KEY_TOOL_USAGE_JSON]).toMutableMap()
            currentCounts[item.toolId] = (currentCounts[item.toolId] ?: 0) + 1
            prefs[KEY_TOOL_USAGE_JSON] = encodeToolUsage(currentCounts)

            prefs[KEY_TOTAL_EXECUTIONS] = (prefs[KEY_TOTAL_EXECUTIONS] ?: 0) + 1
            prefs[KEY_LAST_ACTIVE_MILLIS] = item.id
        }
    }

    suspend fun recordAiChatMessage() {
        context.dataStore.edit { prefs ->
            prefs[KEY_AI_CHAT_COUNT] = (prefs[KEY_AI_CHAT_COUNT] ?: 0) + 1
            prefs[KEY_LAST_ACTIVE_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun addActiveSeconds(deltaSeconds: Long) {
        if (deltaSeconds <= 0L) return
        context.dataStore.edit { prefs ->
            prefs[KEY_TOTAL_ACTIVE_SECONDS] = (prefs[KEY_TOTAL_ACTIVE_SECONDS] ?: 0L) + deltaSeconds
            prefs[KEY_LAST_ACTIVE_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun setAutoCaptionInChat(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AI_AUTO_CAPTION] = enabled
        }
    }

    suspend fun setFbProfileBackendUrl(url: String) {
        context.dataStore.edit { prefs ->
            val cleaned = url.trim().trimEnd('/')
            if (cleaned.isEmpty()) {
                prefs.remove(KEY_FB_PROFILE_BACKEND_URL)
            } else {
                prefs[KEY_FB_PROFILE_BACKEND_URL] = cleaned
            }
        }
    }

    suspend fun setSelectedServer(toolId: ApiToolId, serverId: String) {
        context.dataStore.edit { prefs ->
            val current = decodeSelectedServers(prefs[KEY_SELECTED_SERVERS_JSON]).toMutableMap()
            current[toolId] = serverId
            val obj = JSONObject()
            current.forEach { (id, srv) -> obj.put(id.routeKey, srv) }
            prefs[KEY_SELECTED_SERVERS_JSON] = obj.toString()
        }
    }

    suspend fun clearActivityHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_ACTIVITY_HISTORY_JSON)
            prefs.remove(KEY_TOOL_USAGE_JSON)
            prefs[KEY_TOTAL_EXECUTIONS] = 0
            prefs[KEY_AI_CHAT_COUNT] = 0
            prefs[KEY_TOTAL_ACTIVE_SECONDS] = 0L
            prefs[KEY_LAST_ACTIVE_MILLIS] = 0L
        }
    }

    private fun encodeRecentRuns(items: List<RecentRunItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("toolKey", item.toolId.routeKey)
                    put("inputPreview", item.inputPreview)
                    put("statusLabel", item.statusLabel)
                    put("isSuccess", item.isSuccess)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeRecentRuns(raw: String?): List<RecentRunItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    if (id <= 0L) continue
                    val toolKey = obj.optString("toolKey")
                    val toolId = ApiToolId.fromRouteKey(toolKey)
                    add(
                        RecentRunItem(
                            id = id,
                            toolId = toolId,
                            inputPreview = obj.optString("inputPreview"),
                            statusLabel = obj.optString("statusLabel", "OK"),
                            isSuccess = obj.optBoolean("isSuccess", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeToolUsage(counts: Map<ApiToolId, Int>): String {
        val obj = JSONObject()
        counts.forEach { (toolId, count) ->
            if (count > 0) {
                obj.put(toolId.routeKey, count)
            }
        }
        return obj.toString()
    }

    private fun decodeToolUsage(raw: String?): Map<ApiToolId, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<ApiToolId, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val toolId = ApiToolId.entries.firstOrNull { it.routeKey == key } ?: continue
                val count = obj.optInt(key, 0)
                if (count > 0) {
                    result[toolId] = count
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun decodeSelectedServers(raw: String?): Map<ApiToolId, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<ApiToolId, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val toolId = ApiToolId.entries.firstOrNull { it.routeKey == key } ?: continue
                val srv = obj.optString(key, "").trim()
                if (srv.isNotEmpty()) {
                    result[toolId] = srv
                }
            }
            result
        }.getOrDefault(emptyMap())
    }
}
