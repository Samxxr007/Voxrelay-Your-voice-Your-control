package com.voxrelay.app

import com.voxrelay.app.core.bluetooth.BluetoothConnectionManager
import com.voxrelay.app.core.bluetooth.BluetoothController
import com.voxrelay.app.core.model.ApplianceState
import com.voxrelay.app.core.model.CommandOutcome
import com.voxrelay.app.core.model.ConnectionState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothConnectionManagerTest {

    @Test
    fun `initial state is Disconnected and Unknown`() {
        val controller = mockk<BluetoothController>(relaxed = true)
        val manager = BluetoothConnectionManager(controller)

        assertTrue(manager.connectionState.value is ConnectionState.Disconnected)
        assertTrue(manager.applianceState.value is ApplianceState.Unknown)
    }

    @Test
    fun `sendCommand returns DISCONNECTED when not connected`() = runTest {
        val controller = mockk<BluetoothController>(relaxed = true)
        val manager = BluetoothConnectionManager(controller)

        val result = manager.sendCommand("on")
        assertEquals(CommandOutcome.DISCONNECTED, result.outcome)
        assertEquals("on", result.command)
    }

    @Test
    fun `sendCommand rejects unsupported commands`() = runTest {
        val controller = mockk<BluetoothController>(relaxed = true)
        val manager = BluetoothConnectionManager(controller)

        val result = manager.sendCommand("reboot_esp32")
        assertEquals(CommandOutcome.FAILED, result.outcome)
    }

    @Test
    fun `connect fails gracefully when permission denied`() {
        val controller = mockk<BluetoothController>(relaxed = true)
        every { controller.hasConnectPermission() } returns false
        val manager = BluetoothConnectionManager(controller)

        manager.connect(mockk(relaxed = true))
        val state = manager.connectionState.value
        assertTrue(state is ConnectionState.Failed)
        assertEquals("Bluetooth permission denied.", (state as ConnectionState.Failed).reason)
    }
}
