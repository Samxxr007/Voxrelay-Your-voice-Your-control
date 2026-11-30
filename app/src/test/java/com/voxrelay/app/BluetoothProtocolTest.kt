package com.voxrelay.app

import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothProtocolTest {

    @Test
    fun `encodeCommand appends newline in UTF-8`() {
        assertArrayEquals("on\n".toByteArray(Charsets.UTF_8), BluetoothProtocol.encodeCommand("on"))
        assertArrayEquals("off\n".toByteArray(Charsets.UTF_8), BluetoothProtocol.encodeCommand("  off  "))
        assertArrayEquals("status\n".toByteArray(Charsets.UTF_8), BluetoothProtocol.encodeCommand("status"))
        assertArrayEquals("buzzer\n".toByteArray(Charsets.UTF_8), BluetoothProtocol.encodeCommand("buzzer"))
    }

    @Test
    fun `parseResponse matches exact firmware responses after trimming`() {
        assertTrue(BluetoothProtocol.parseResponse("Welcome to SmartHome360\r\n") is BluetoothProtocol.ParsedResponse.Welcome)
        assertTrue(BluetoothProtocol.parseResponse("  Light ON ") is BluetoothProtocol.ParsedResponse.LightOn)
        assertTrue(BluetoothProtocol.parseResponse("Light OFF\n") is BluetoothProtocol.ParsedResponse.LightOff)
        assertTrue(BluetoothProtocol.parseResponse("Buzzer Test Completed") is BluetoothProtocol.ParsedResponse.BuzzerCompleted)
        assertTrue(BluetoothProtocol.parseResponse("Invalid Command") is BluetoothProtocol.ParsedResponse.InvalidCommand)
        assertTrue(BluetoothProtocol.parseResponse("Something Else") is BluetoothProtocol.ParsedResponse.Unknown)
    }

    @Test
    fun `isExpectedAckFor validates command to response mapping`() {
        assertTrue(BluetoothProtocol.isExpectedAckFor("on", BluetoothProtocol.ParsedResponse.LightOn()))
        assertFalse(BluetoothProtocol.isExpectedAckFor("on", BluetoothProtocol.ParsedResponse.LightOff()))
        assertTrue(BluetoothProtocol.isExpectedAckFor("off", BluetoothProtocol.ParsedResponse.LightOff()))
        assertTrue(BluetoothProtocol.isExpectedAckFor("status", BluetoothProtocol.ParsedResponse.LightOn()))
        assertTrue(BluetoothProtocol.isExpectedAckFor("status", BluetoothProtocol.ParsedResponse.LightOff()))
        assertTrue(BluetoothProtocol.isExpectedAckFor("buzzer", BluetoothProtocol.ParsedResponse.BuzzerCompleted()))
        assertTrue(BluetoothProtocol.isExpectedAckFor("beep", BluetoothProtocol.ParsedResponse.BuzzerCompleted()))
    }

    @Test
    fun `isPreferredDeviceName highlights SmartHome360 and VoxRelay`() {
        assertTrue(BluetoothProtocol.isPreferredDeviceName("SmartHome360"))
        assertTrue(BluetoothProtocol.isPreferredDeviceName("VoxRelay"))
        assertFalse(BluetoothProtocol.isPreferredDeviceName("HC-05"))
        assertFalse(BluetoothProtocol.isPreferredDeviceName(null))
    }
}
