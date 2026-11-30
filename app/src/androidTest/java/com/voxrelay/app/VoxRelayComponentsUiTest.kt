package com.voxrelay.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.voxrelay.app.core.model.ApplianceState
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.data.local.ActivityEntity
import com.voxrelay.app.ui.components.ActivityRow
import com.voxrelay.app.ui.components.ApplianceCard
import com.voxrelay.app.ui.components.ConnectionIndicator
import com.voxrelay.app.ui.components.VoiceButton
import com.voxrelay.app.ui.theme.VoxRelayTheme
import org.junit.Rule
import org.junit.Test

class VoxRelayComponentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun applianceCard_displaysOnAndOffStates() {
        composeRule.setContent {
            VoxRelayTheme {
                ApplianceCard(
                    applianceState = ApplianceState.On(isStale = false, lastAckTimestamp = 1700000000000L),
                    isConnected = true,
                    lastAckTimestamp = 1700000000000L,
                    onToggle = {}
                )
            }
        }
        composeRule.onNodeWithText("Main light").assertIsDisplayed()
        composeRule.onNodeWithText("ON").assertIsDisplayed()
    }

    @Test
    fun connectionIndicator_displaysDisconnectedState() {
        composeRule.setContent {
            VoxRelayTheme {
                ConnectionIndicator(
                    connectionState = ConnectionState.Disconnected,
                    isDemoMode = false
                )
            }
        }
        composeRule.onNodeWithText("Disconnected").assertIsDisplayed()
    }

    @Test
    fun voiceButton_displaysTapToSpeak() {
        composeRule.setContent {
            VoxRelayTheme {
                VoiceButton(onClick = {})
            }
        }
        composeRule.onNodeWithText("Tap to speak").assertIsDisplayed()
    }

    @Test
    fun activityRow_displaysCommandAndOutcome() {
        composeRule.setContent {
            VoxRelayTheme {
                ActivityRow(
                    event = ActivityEntity(
                        id = 1L,
                        timestamp = 1700000000000L,
                        command = "on",
                        transcript = "turn on the light",
                        source = "VOICE",
                        controllerResponse = "Light ON",
                        result = "ACKNOWLEDGED",
                        deviceId = "00:11:22:33:44:55"
                    )
                )
            }
        }
        composeRule.onNodeWithText("ON").assertIsDisplayed()
        composeRule.onNodeWithText("Acknowledged").assertIsDisplayed()
    }
}
