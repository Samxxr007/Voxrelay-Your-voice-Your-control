package com.voxrelay.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.voxRelayDataStore: DataStore<Preferences> by preferencesDataStore(name = "voxrelay_settings")

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val recognitionLanguage: String = "en-IN",
    val preferOfflineRecognition: Boolean = true,
    val allowNetworkFallback: Boolean = false,
    val spokenConfirmations: Boolean = true,
    val speechRate: Float = 1.0f,
    val confirmBeforeExecuting: Boolean = false,
    val autoReconnect: Boolean = true,
    val rememberLastController: Boolean = true,
    val connectionTimeoutSec: Int = 10,
    val lastConnectedAddress: String? = null,
    val firstLaunchCompleted: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val deviceNicknames: Map<String, String> = emptyMap()
)

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val RECOGNITION_LANGUAGE = stringPreferencesKey("recognition_language")
        val PREFER_OFFLINE = booleanPreferencesKey("prefer_offline")
        val ALLOW_NETWORK_FALLBACK = booleanPreferencesKey("allow_network_fallback")
        val SPOKEN_CONFIRMATIONS = booleanPreferencesKey("spoken_confirmations")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val CONFIRM_BEFORE_EXEC = booleanPreferencesKey("confirm_before_exec")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val REMEMBER_LAST_CONTROLLER = booleanPreferencesKey("remember_last_controller")
        val CONNECTION_TIMEOUT_SEC = intPreferencesKey("connection_timeout_sec")
        val LAST_CONNECTED_ADDRESS = stringPreferencesKey("last_connected_address")
        val FIRST_LAUNCH_COMPLETED = booleanPreferencesKey("first_launch_completed")
        val DEMO_MODE_ENABLED = booleanPreferencesKey("demo_mode_enabled")
        val DEVICE_NICKNAMES = stringPreferencesKey("device_nicknames")
    }

    val settingsFlow: Flow<AppSettings> = context.voxRelayDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            recognitionLanguage = prefs[Keys.RECOGNITION_LANGUAGE] ?: "en-IN",
            preferOfflineRecognition = prefs[Keys.PREFER_OFFLINE] ?: true,
            allowNetworkFallback = prefs[Keys.ALLOW_NETWORK_FALLBACK] ?: false,
            spokenConfirmations = prefs[Keys.SPOKEN_CONFIRMATIONS] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            confirmBeforeExecuting = prefs[Keys.CONFIRM_BEFORE_EXEC] ?: false,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            rememberLastController = prefs[Keys.REMEMBER_LAST_CONTROLLER] ?: true,
            connectionTimeoutSec = prefs[Keys.CONNECTION_TIMEOUT_SEC] ?: 10,
            lastConnectedAddress = prefs[Keys.LAST_CONNECTED_ADDRESS],
            firstLaunchCompleted = prefs[Keys.FIRST_LAUNCH_COMPLETED] ?: false,
            demoModeEnabled = prefs[Keys.DEMO_MODE_ENABLED] ?: false,
            deviceNicknames = decodeNicknames(prefs[Keys.DEVICE_NICKNAMES])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.voxRelayDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setRecognitionLanguage(language: String) {
        context.voxRelayDataStore.edit { it[Keys.RECOGNITION_LANGUAGE] = language }
    }

    suspend fun setPreferOfflineRecognition(prefer: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.PREFER_OFFLINE] = prefer }
    }

    suspend fun setAllowNetworkFallback(allow: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.ALLOW_NETWORK_FALLBACK] = allow }
    }

    suspend fun setSpokenConfirmations(enabled: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.SPOKEN_CONFIRMATIONS] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.voxRelayDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setConfirmBeforeExecuting(confirm: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.CONFIRM_BEFORE_EXEC] = confirm }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setRememberLastController(remember: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.REMEMBER_LAST_CONTROLLER] = remember }
    }

    suspend fun setConnectionTimeoutSec(seconds: Int) {
        context.voxRelayDataStore.edit { it[Keys.CONNECTION_TIMEOUT_SEC] = seconds.coerceIn(5, 30) }
    }

    suspend fun setLastConnectedAddress(address: String?) {
        context.voxRelayDataStore.edit {
            if (address == null) it.remove(Keys.LAST_CONNECTED_ADDRESS)
            else it[Keys.LAST_CONNECTED_ADDRESS] = address
        }
    }

    suspend fun setFirstLaunchCompleted(completed: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.FIRST_LAUNCH_COMPLETED] = completed }
    }

    suspend fun setDemoModeEnabled(enabled: Boolean) {
        context.voxRelayDataStore.edit { it[Keys.DEMO_MODE_ENABLED] = enabled }
    }

    suspend fun setDeviceNickname(address: String, nickname: String) {
        context.voxRelayDataStore.edit { prefs ->
            val current = decodeNicknames(prefs[Keys.DEVICE_NICKNAMES]).toMutableMap()
            if (nickname.isBlank()) current.remove(address)
            else current[address] = nickname.trim()
            prefs[Keys.DEVICE_NICKNAMES] = encodeNicknames(current)
        }
    }

    private fun encodeNicknames(map: Map<String, String>): String {
        return map.entries.joinToString("\n") { (k, v) ->
            "${k.replace("=", "_")}=${v.replace("\n", " ")}"
        }
    }

    private fun decodeNicknames(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.lineSequence()
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx > 0) line.substring(0, idx) to line.substring(idx + 1) else null
            }
            .toMap()
    }
}
