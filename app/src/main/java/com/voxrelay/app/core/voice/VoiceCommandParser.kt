package com.voxrelay.app.core.voice

import com.voxrelay.app.core.bluetooth.BluetoothProtocol

object VoiceCommandParser {

    sealed class ParseResult {
        data class Command(val canonicalCommand: String) : ParseResult()
        data class Unrecognized(val reason: String = DEFAULT_UNRECOGNIZED_MESSAGE) : ParseResult()
    }

    const val DEFAULT_UNRECOGNIZED_MESSAGE =
        "Command not recognized. Try saying 'Turn on the light'."

    private val ON_PHRASES = setOf(
        "turn on the light",
        "turn the light on",
        "switch on the light",
        "switch the light on",
        "light on",
        "turn on the bulb",
        "switch on the bulb",
        "lights on",
        "turn it on",
        "turn on light", "switch on light", "bulb on", "turn on bulb", "switch on bulb"
    )

    private val OFF_PHRASES = setOf(
        "turn off the light",
        "turn the light off",
        "switch off the light",
        "switch the light off",
        "light off",
        "turn off the bulb",
        "switch off the bulb",
        "lights off",
        "turn it off",
        "turn off light", "switch off light", "bulb off", "turn off bulb", "switch off bulb"
    )

    private val STATUS_PHRASES = setOf(
        "what is the light status",
        "is the light on",
        "is the light off",
        "check light status"
    )

    private val BUZZER_PHRASES = setOf(
        "test buzzer",
        "activate buzzer",
        "beep",
        "test sound", "test the buzzer", "activate the buzzer"
    )

    private val NEGATION_WORDS = setOf(
        "dont", "do not", "not", "never", "no", "stop", "cancel", "neither", "nor"
    )

    fun normalize(rawText: String): String {
        return rawText
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    fun parse(rawText: String): ParseResult {
        val normalized = normalize(rawText).removePrefix("please ").removeSuffix(" please").trim()
        if (normalized.isEmpty()) {
            return ParseResult.Unrecognized()
        }

        // Reject negations or contradictory multi-intent phrases
        val tokens = normalized.split(" ").toSet()
        if (NEGATION_WORDS.any { neg ->
                if (" " in neg) normalized.contains(neg) else neg in tokens
            }
        ) {
            return ParseResult.Unrecognized()
        }

        val hasOn = ON_PHRASES.contains(normalized)
        val hasOff = OFF_PHRASES.contains(normalized)
        val hasStatus = STATUS_PHRASES.contains(normalized)
        val hasBuzzer = BUZZER_PHRASES.contains(normalized)

        // Reject contradictory combinations
        if (normalized.contains(" on ") && normalized.contains(" off ")) {
            return ParseResult.Unrecognized()
        }

        return when {
            hasOn -> ParseResult.Command(BluetoothProtocol.CMD_ON)
            hasOff -> ParseResult.Command(BluetoothProtocol.CMD_OFF)
            hasStatus -> ParseResult.Command(BluetoothProtocol.CMD_STATUS)
            hasBuzzer -> ParseResult.Command(BluetoothProtocol.CMD_BUZZER)
            else -> ParseResult.Unrecognized()
        }
    }
}
