package com.klokchat.api.core.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore by preferencesDataStore(name = "klokchat_app_prefs")

data class AppPreferences(
    val darkTheme: Boolean = true,
    val dynamicColor: Boolean = false,
    val watermarkOpacity: Float = 0.07f,
    val licenseStatus: String = "Free BYOK Edition"
)

class AppPreferencesStore(private val context: Context) {
    private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
    private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    private val KEY_WATERMARK_OPACITY = floatPreferencesKey("watermark_opacity")
    private val KEY_LICENSE_STATUS = stringPreferencesKey("license_status")

    val preferencesFlow: Flow<AppPreferences> = context.appPrefsDataStore.data.map { prefs ->
        val isDark = prefs[KEY_DARK_THEME] ?: true
        AppPreferences(
            darkTheme = isDark,
            dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
            watermarkOpacity = prefs[KEY_WATERMARK_OPACITY] ?: if (isDark) 0.07f else 0.055f,
            licenseStatus = prefs[KEY_LICENSE_STATUS] ?: "Free BYOK Edition"
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[KEY_DARK_THEME] = enabled
            prefs[KEY_WATERMARK_OPACITY] = if (enabled) 0.07f else 0.055f
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs -> prefs[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setWatermarkOpacity(opacity: Float) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[KEY_WATERMARK_OPACITY] = opacity.coerceIn(0.03f, 0.18f)
        }
    }

    suspend fun setLicenseStatus(status: String) {
        context.appPrefsDataStore.edit { prefs -> prefs[KEY_LICENSE_STATUS] = status }
    }

    suspend fun clearAll() {
        context.appPrefsDataStore.edit { it.clear() }
    }
}
