package com.kemalcodes.smarthome

import com.kemalcodes.smarthome.data.DeviceRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure JVM unit tests for [DeviceRepository].
 *
 * No Android SDK, no App Functions alpha library, no emulator required.
 */
class DeviceRepositoryTest {

    private lateinit var repo: DeviceRepository

    @Before
    fun setUp() {
        repo = DeviceRepository()
    }

    @Test
    fun knownDevicesPrePopulated() {
        // Repository comes with 4 preset demo devices
        assertTrue(repo.allDevices().size >= 4)
    }

    @Test
    fun toggleDevice_knownDevice_turnsOn() {
        val result = repo.toggleDevice("light-living-room", on = true)
        assertEquals("light-living-room", result.id)
        assertTrue(result.on)
    }

    @Test
    fun toggleDevice_knownDevice_turnsOff() {
        repo.toggleDevice("light-living-room", on = true)
        val result = repo.toggleDevice("light-living-room", on = false)
        assertFalse(result.on)
    }

    @Test
    fun toggleDevice_idempotent_samStateCalledTwice() {
        repo.toggleDevice("thermostat", on = true)
        val result = repo.toggleDevice("thermostat", on = true)
        assertTrue("Repeated toggleDevice call should remain on", result.on)
    }

    @Test
    fun toggleDevice_unknownDevice_registersAndReturnsState() {
        val result = repo.toggleDevice("new-smart-plug", on = true)
        assertEquals("new-smart-plug", result.id)
        assertTrue(result.on)
    }

    @Test
    fun getDevice_afterToggle_reflectsNewState() {
        repo.toggleDevice("fan", on = true)
        val device = repo.getDevice("fan")
        assertNotNull(device)
        assertTrue(device!!.on)
    }

    @Test
    fun getDevice_unknownId_returnsNull() {
        assertNull(repo.getDevice("does-not-exist"))
    }

    @Test
    fun allDevices_includesNewlyRegisteredDevice() {
        val countBefore = repo.allDevices().size
        repo.toggleDevice("new-lamp", on = false)
        assertEquals(countBefore + 1, repo.allDevices().size)
    }
}
