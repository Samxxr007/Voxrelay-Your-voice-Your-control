package com.voxrelay.app

import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import com.voxrelay.app.core.voice.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun `normalize lowercases strips punctuation and collapses spaces`() {
        val raw = "  Turn   ON, the  Light!!  "
        assertEquals("turn on the light", VoiceCommandParser.normalize(raw))
    }

    @Test
    fun `all ON phrases map to canonical on command`() {
        val onPhrases = listOf(
            "Turn on the light",
            "Turn the light on",
            "Switch on the light",
            "Switch the light on",
            "Light on",
            "Turn on the bulb",
            "Switch on the bulb",
            "Lights on",
            "Turn it on"
        )
        for (phrase in onPhrases) {
            val result = VoiceCommandParser.parse(phrase)
            assertTrue("Expected Command for '$phrase'", result is VoiceCommandParser.ParseResult.Command)
            assertEquals(BluetoothProtocol.CMD_ON, (result as VoiceCommandParser.ParseResult.Command).canonicalCommand)
        }
    }

    @Test
    fun `all OFF phrases map to canonical off command`() {
        val offPhrases = listOf(
            "Turn off the light",
            "Turn the light off",
            "Switch off the light",
            "Switch the light off",
            "Light off",
            "Turn off the bulb",
            "Switch off the bulb",
            "Lights off",
            "Turn it off"
        )
        for (phrase in offPhrases) {
            val result = VoiceCommandParser.parse(phrase)
            assertTrue("Expected Command for '$phrase'", result is VoiceCommandParser.ParseResult.Command)
            assertEquals(BluetoothProtocol.CMD_OFF, (result as VoiceCommandParser.ParseResult.Command).canonicalCommand)
        }
    }

    @Test
    fun `status phrases map to canonical status command`() {
        val statusPhrases = listOf(
            "What is the light status?",
            "Is the light on?",
            "Is the light off?",
            "Check light status"
        )
        for (phrase in statusPhrases) {
            val result = VoiceCommandParser.parse(phrase)
            assertTrue("Expected Command for '$phrase'", result is VoiceCommandParser.ParseResult.Command)
            assertEquals(BluetoothProtocol.CMD_STATUS, (result as VoiceCommandParser.ParseResult.Command).canonicalCommand)
        }
    }

    @Test
    fun `buzzer phrases map to canonical buzzer command`() {
        val buzzerPhrases = listOf(
            "Test buzzer",
            "Activate buzzer",
            "Beep",
            "Test sound"
        )
        for (phrase in buzzerPhrases) {
            val result = VoiceCommandParser.parse(phrase)
            assertTrue("Expected Command for '$phrase'", result is VoiceCommandParser.ParseResult.Command)
            assertEquals(BluetoothProtocol.CMD_BUZZER, (result as VoiceCommandParser.ParseResult.Command).canonicalCommand)
        }
    }

    @Test
    fun `common speech variants map to exact commands`() {
        val samples = mapOf(
            "Please turn on light" to BluetoothProtocol.CMD_ON,
            "Switch off bulb please" to BluetoothProtocol.CMD_OFF,
            "Bulb on" to BluetoothProtocol.CMD_ON,
            "Test the buzzer" to BluetoothProtocol.CMD_BUZZER
        )
        samples.forEach { (phrase, command) ->
            assertEquals(VoiceCommandParser.ParseResult.Command(command), VoiceCommandParser.parse(phrase))
        }
        assertTrue(VoiceCommandParser.parse("Please do not turn on light") is VoiceCommandParser.ParseResult.Unrecognized)
    }

    @Test
    fun `negated commands are rejected`() {
        val negated = listOf(
            "Don't turn on the light",
            "Do not turn off the light",
            "Never turn on the light",
            "Not light on",
            "Stop turning on the light"
        )
        for (phrase in negated) {
            val result = VoiceCommandParser.parse(phrase)
            assertTrue("Expected Unrecognized for '$phrase'", result is VoiceCommandParser.ParseResult.Unrecognized)
        }
    }

    @Test
    fun `ambiguous or unsupported commands are rejected`() {
        val ambiguous = listOf(
            "",
            "   ",
            "Turn on and turn off the light",
            "Play some music",
            "Set brightness to 50 percent",
            "Open the door"
        )
        for (phrase in ambiguous) {
            val result = VoiceCommandParser.parse(phrase)
            assertTrue("Expected Unrecognized for '$phrase'", result is VoiceCommandParser.ParseResult.Unrecognized)
        }
    }
}
