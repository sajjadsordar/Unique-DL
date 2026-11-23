package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sr_masterkit_prefs"
)

class AppPreferences(private val context: Context) {

    companion object {
        const val SECRET_UNLOCK_CODE = "SR+LOVE"
        const val SPONSORED_AD_URL = "https://asiafilm.org/4/aabe63cae5b19b8eee98cbafc0233151"
        const val DEVELOPER_NAME = "Sajjad Sordar"

        private val KEY_AD_FREE = booleanPreferencesKey("ad_free_unlocked")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode_enabled")
    }

    val isAdFreeUnlocked: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AD_FREE] ?: false
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DARK_MODE] ?: true
    }

    suspend fun setAdFreeUnlocked(unlocked: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AD_FREE] = unlocked
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DARK_MODE] = enabled
        }
    }
}
