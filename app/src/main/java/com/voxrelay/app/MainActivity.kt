package com.voxrelay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.core.voice.TextToSpeechManager
import com.voxrelay.app.data.preferences.AppSettings
import com.voxrelay.app.data.repository.SettingsRepository
import com.voxrelay.app.ui.navigation.AppNavigation
import com.voxrelay.app.ui.theme.VoxRelayTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var ttsManager: TextToSpeechManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            VoxRelayTheme(themeMode = settings.themeMode) {
                AppNavigation(showSetupInitially = !settings.firstLaunchCompleted)
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            ttsManager.shutdown()
        }
        super.onDestroy()
    }
}
