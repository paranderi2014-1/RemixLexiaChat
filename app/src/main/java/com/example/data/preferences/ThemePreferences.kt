package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "lexiapy_prefs")

class ThemePreferences(private val context: Context) {
    private val darkThemeKey = booleanPreferencesKey("dark_theme_enabled")
    private val fastApiBaseUrlKey = stringPreferencesKey("fastapi_base_url")

    fun observeDarkTheme(systemDefault: Boolean): Flow<Boolean> =
        context.themeDataStore.data.map { prefs ->
            prefs[darkThemeKey] ?: systemDefault
        }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[darkThemeKey] = enabled
        }
    }

    fun observeFastApiBaseUrl(defaultUrl: String): Flow<String> =
        context.themeDataStore.data.map { prefs ->
            prefs[fastApiBaseUrlKey]?.takeIf { it.isNotBlank() } ?: defaultUrl
        }

    suspend fun setFastApiBaseUrl(url: String) {
        context.themeDataStore.edit { prefs ->
            val trimmed = url.trim().trimEnd('/')
            if (trimmed.isEmpty()) {
                prefs.remove(fastApiBaseUrlKey)
            } else {
                prefs[fastApiBaseUrlKey] = trimmed
            }
        }
    }
}
