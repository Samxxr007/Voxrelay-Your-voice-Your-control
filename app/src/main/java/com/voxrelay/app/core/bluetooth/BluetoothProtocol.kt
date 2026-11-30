package com.voxrelay.app.core.bluetooth

import java.util.UUID

object BluetoothProtocol {
    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    val PREFERRED_DEVICE_NAMES: Set<String> = setOf("SmartHome360", "VoxRelay")

    // Supported outgoing plain-text commands
    const val CMD_ON = "on"
    const val CMD_OFF = "off"
    const val CMD_STATUS = "status"
    const val CMD_BUZZER = "buzzer"
    const val CMD_BEEP = "beep"
    const val CMD_TURN_ON_LIGHT = "turn on the light"
    const val CMD_TURN_OFF_LIGHT = "turn off the light"

    val SUPPORTED_COMMANDS: Set<String> = setOf(
        CMD_ON,
        CMD_OFF,
        CMD_STATUS,
        CMD_BUZZER,
        CMD_BEEP,
        CMD_TURN_ON_LIGHT,
        CMD_TURN_OFF_LIGHT
    )

    // Expected firmware responses (exact match after trimming whitespace)
    const val RESP_WELCOME = "Welcome to SmartHome360"
    const val RESP_LIGHT_ON = "Light ON"
    const val RESP_LIGHT_OFF = "Light OFF"
    const val RESP_BUZZER_COMPLETED = "Buzzer Test Completed"
    const val RESP_INVALID_COMMAND = "Invalid Command"

    sealed class ParsedResponse(val raw: String) {
        data class Welcome(val text: String = RESP_WELCOME) : ParsedResponse(text)
        data class LightOn(val text: String = RESP_LIGHT_ON) : ParsedResponse(text)
        data class LightOff(val text: String = RESP_LIGHT_OFF) : ParsedResponse(text)
        data class BuzzerCompleted(val text: String = RESP_BUZZER_COMPLETED) : ParsedResponse(text)
        data class InvalidCommand(val text: String = RESP_INVALID_COMMAND) : ParsedResponse(text)
        data class Unknown(val text: String) : ParsedResponse(text)
    }

    fun encodeCommand(command: String): ByteArray {
        return "${command.trim()}\n".toByteArray(Charsets.UTF_8)
    }

    fun parseResponse(rawLine: String): ParsedResponse {
        return when (val trimmed = rawLine.trim()) {
            RESP_WELCOME -> ParsedResponse.Welcome()
            RESP_LIGHT_ON -> ParsedResponse.LightOn()
            RESP_LIGHT_OFF -> ParsedResponse.LightOff()
            RESP_BUZZER_COMPLETED -> ParsedResponse.BuzzerCompleted()
            RESP_INVALID_COMMAND -> ParsedResponse.InvalidCommand()
            else -> ParsedResponse.Unknown(trimmed)
        }
    }

    fun isExpectedAckFor(command: String, response: ParsedResponse): Boolean {
        return when (command.trim().lowercase()) {
            CMD_ON, CMD_TURN_ON_LIGHT -> response is ParsedResponse.LightOn
            CMD_OFF, CMD_TURN_OFF_LIGHT -> response is ParsedResponse.LightOff
            CMD_STATUS -> response is ParsedResponse.LightOn || response is ParsedResponse.LightOff
            CMD_BUZZER, CMD_BEEP -> response is ParsedResponse.BuzzerCompleted
            else -> false
        }
    }

    fun isPreferredDeviceName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return PREFERRED_DEVICE_NAMES.any { it.equals(name.trim(), ignoreCase = true) }
    }
}
