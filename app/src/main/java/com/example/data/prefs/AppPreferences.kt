package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "unique_dl_prefs"
)

class AppPreferences(private val context: Context) {

    companion object {
        const val DEVELOPER_NAME = "Sajjad Sordar"
        private val KEY_DARK_MODE = booleanPreferencesKey("theme_dark_obsidian_v3")
        private val KEY_USER_DISPLAY_NAME = stringPreferencesKey("user_display_name_v1")
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DARK_MODE] ?: true
    }

    val userDisplayName: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_DISPLAY_NAME]?.trim()?.takeIf { it.isNotEmpty() }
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
}
