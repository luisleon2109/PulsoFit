package com.clipdrop.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("clipdrop_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("Seguir sistema"), DARK("Modo oscuro"), LIGHT("Modo claro")
}

data class Settings(
    val theme: ThemeMode = ThemeMode.DARK,
    val quality: Quality = Quality.BEST,
    val wifiOnly: Boolean = false,
    val autoSaveGallery: Boolean = false,
    val detectClipboard: Boolean = true,
    val gridView: Boolean = true,
    val directShare: Boolean = true,
)

class SettingsStore(private val ctx: Context) {
    private val kTheme = stringPreferencesKey("theme")
    private val kQuality = stringPreferencesKey("quality")
    private val kWifi = booleanPreferencesKey("wifi_only")
    private val kAuto = booleanPreferencesKey("auto_save_gallery")
    private val kClip = booleanPreferencesKey("detect_clipboard")
    private val kGrid = booleanPreferencesKey("grid_view")
    private val kDirect = booleanPreferencesKey("direct_share")

    val flow: Flow<Settings> = ctx.dataStore.data.map { p ->
        Settings(
            theme = p[kTheme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            quality = Quality.fromKey(p[kQuality]),
            wifiOnly = p[kWifi] ?: false,
            autoSaveGallery = p[kAuto] ?: false,
            detectClipboard = p[kClip] ?: true,
            gridView = p[kGrid] ?: true,
            directShare = p[kDirect] ?: true,
        )
    }

    suspend fun current(): Settings = flow.first()
    suspend fun setTheme(v: ThemeMode) = edit { it[kTheme] = v.name }
    suspend fun setQuality(v: Quality) = edit { it[kQuality] = v.key }
    suspend fun setWifiOnly(v: Boolean) = edit { it[kWifi] = v }
    suspend fun setAutoSave(v: Boolean) = edit { it[kAuto] = v }
    suspend fun setDetectClipboard(v: Boolean) = edit { it[kClip] = v }
    suspend fun setGrid(v: Boolean) = edit { it[kGrid] = v }
    suspend fun setDirectShare(v: Boolean) = edit { it[kDirect] = v }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        ctx.dataStore.edit { block(it) }
    }
}
