package com.voxrelay.app.data.repository

import com.voxrelay.app.data.preferences.AppSettings
import com.voxrelay.app.data.preferences.SettingsDataStore
import com.voxrelay.app.data.preferences.ThemeMode
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: SettingsDataStore
) {
    val settings: Flow<AppSettings> = dataStore.settingsFlow

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.setThemeMode(mode)
    suspend fun setRecognitionLanguage(language: String) = dataStore.setRecognitionLanguage(language)
    suspend fun setPreferOfflineRecognition(prefer: Boolean) = dataStore.setPreferOfflineRecognition(prefer)
    suspend fun setAllowNetworkFallback(allow: Boolean) = dataStore.setAllowNetworkFallback(allow)
    suspend fun setSpokenConfirmations(enabled: Boolean) = dataStore.setSpokenConfirmations(enabled)
    suspend fun setSpeechRate(rate: Float) = dataStore.setSpeechRate(rate)
    suspend fun setConfirmBeforeExecuting(confirm: Boolean) = dataStore.setConfirmBeforeExecuting(confirm)
    suspend fun setAutoReconnect(enabled: Boolean) = dataStore.setAutoReconnect(enabled)
    suspend fun setRememberLastController(remember: Boolean) = dataStore.setRememberLastController(remember)
    suspend fun setConnectionTimeoutSec(seconds: Int) = dataStore.setConnectionTimeoutSec(seconds)
    suspend fun setLastConnectedAddress(address: String?) = dataStore.setLastConnectedAddress(address)
    suspend fun setFirstLaunchCompleted(completed: Boolean) = dataStore.setFirstLaunchCompleted(completed)
    suspend fun setDemoModeEnabled(enabled: Boolean) = dataStore.setDemoModeEnabled(enabled)
    suspend fun setDeviceNickname(address: String, nickname: String) =
        dataStore.setDeviceNickname(address, nickname)
}
