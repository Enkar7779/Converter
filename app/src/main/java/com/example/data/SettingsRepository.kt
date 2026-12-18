package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val labelFa: String) {
    SYSTEM("هماهنگ با سیستم"),
    LIGHT("روشن"),
    DARK("تیره"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val defaultAudioBitrateKbps: Int = 192,
    val defaultImageQuality: Int = 90,
    val autoSaveToGallery: Boolean = true,
    val preferOfflineSpeech: Boolean = true,
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "tabdilyar_user_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AUDIO_BITRATE = intPreferencesKey("audio_bitrate")
        val IMAGE_QUALITY = intPreferencesKey("image_quality")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val OFFLINE_SPEECH = booleanPreferencesKey("offline_speech")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        AppSettings(
            themeMode = theme,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            defaultAudioBitrateKbps = prefs[Keys.AUDIO_BITRATE] ?: 192,
            defaultImageQuality = prefs[Keys.IMAGE_QUALITY] ?: 90,
            autoSaveToGallery = prefs[Keys.AUTO_SAVE] ?: true,
            preferOfflineSpeech = prefs[Keys.OFFLINE_SPEECH] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAudioBitrate(kbps: Int) {
        context.settingsDataStore.edit { it[Keys.AUDIO_BITRATE] = kbps }
    }

    suspend fun setImageQuality(quality: Int) {
        context.settingsDataStore.edit { it[Keys.IMAGE_QUALITY] = quality }
    }

    suspend fun setAutoSaveToGallery(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setPreferOfflineSpeech(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.OFFLINE_SPEECH] = enabled }
    }
}
