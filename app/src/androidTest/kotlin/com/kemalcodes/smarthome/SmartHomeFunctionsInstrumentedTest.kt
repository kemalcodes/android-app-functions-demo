package com.kemalcodes.smarthome

import android.content.Context
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kemalcodes.smarthome.appfunctions.SmartHomeFunctions
import com.kemalcodes.smarthome.data.DeviceRepository
import com.kemalcodes.smarthome.data.TimerRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests that exercise [SmartHomeFunctions] directly (not via [AppFunctionManager]).
 *
 * ## Requirements
 * Run on an API 36+ device or emulator (Android 16 "Baklava"). The Compose instrumented runner
 * needs a physical or virtual device — these tests do NOT run on JVM alone because
 * [AppFunctionContext] depends on [android.content.Context].
 *
 * ## Self-invocation via AppFunctionManager
 * A real end-to-end flow (app calls its own function through [AppFunctionManager]) requires the
 * OS to have indexed the function schemas via AppSearch, which can take a few seconds after
 * install. See [README.md] for the ADB commands that verify indexing and trigger execution.
 */
@RunWith(AndroidJUnit4::class)
class SmartHomeFunctionsInstrumentedTest {

    /** Minimal [AppFunctionContext] sufficient for testing without a full service binding. */
    private val testContext = object : AppFunctionContext {
        override val context: Context
            get() = ApplicationProvider.getApplicationContext()
    }

    private lateinit var timerRepository: TimerRepository
    private lateinit var deviceRepository: DeviceRepository
    private lateinit var functions: SmartHomeFunctions

    @Before
    fun setUp() {
        timerRepository = TimerRepository()
        deviceRepository = DeviceRepository()
        functions = SmartHomeFunctions(timerRepository, deviceRepository)
    }

    // -------------------------------------------------------------------------
    // startTimer
    // -------------------------------------------------------------------------

    @Test
    fun startTimer_validArgs_returnsResult() = runBlocking {
        val result = functions.startTimer(testContext, durationSeconds = 300, label = "Pasta")
        assertNotNull(result.timerId)
        assertTrue(result.timerId.isNotBlank())
        assertEquals(300, result.durationSeconds)
        assertEquals("Pasta", result.label)
    }

    @Test
    fun startTimer_nullLabel_defaultsToTimer() = runBlocking {
        val result = functions.startTimer(testContext, durationSeconds = 60, label = null)
        assertEquals("Timer", result.label)
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun startTimer_zeroDuration_throws() = runBlocking {
        functions.startTimer(testContext, durationSeconds = 0)
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun startTimer_negativeDuration_throws() = runBlocking {
        functions.startTimer(testContext, durationSeconds = -10)
    }

    @Test
    fun startTimer_createsTimerInRepository() = runBlocking {
        val result = functions.startTimer(testContext, durationSeconds = 120, label = "Coffee")
        val stored = timerRepository.getTimer(result.timerId)
        assertNotNull(stored)
        assertEquals(120, stored!!.durationSeconds)
    }

    // -------------------------------------------------------------------------
    // cancelTimer
    // -------------------------------------------------------------------------

    @Test
    fun cancelTimer_existingTimer_succeeds() = runBlocking {
        val startResult = functions.startTimer(testContext, 300, "Test")
        val cancelResult = functions.cancelTimer(testContext, startResult.timerId)
        assertTrue(cancelResult.success)
        assertEquals(startResult.timerId, cancelResult.timerId)
    }

    @Test
    fun cancelTimer_alreadyCancelled_returnsFalse() = runBlocking {
        val startResult = functions.startTimer(testContext, 300, "Test")
        functions.cancelTimer(testContext, startResult.timerId)
        val second = functions.cancelTimer(testContext, startResult.timerId)
        assertFalse(second.success)
    }

    @Test(expected = AppFunctionElementNotFoundException::class)
    fun cancelTimer_unknownId_throws() = runBlocking {
        functions.cancelTimer(testContext, "does-not-exist")
    }

    // -------------------------------------------------------------------------
    // toggleDevice
    // -------------------------------------------------------------------------

    @Test
    fun toggleDevice_turnOn_returnsOnState() = runBlocking {
        val result = functions.toggleDevice(testContext, "light-living-room", on = true)
        assertEquals("light-living-room", result.deviceId)
        assertTrue(result.on)
        assertTrue(result.message.contains("ON"))
    }

    @Test
    fun toggleDevice_turnOff_returnsOffState() = runBlocking {
        functions.toggleDevice(testContext, "light-bedroom", on = true)
        val result = functions.toggleDevice(testContext, "light-bedroom", on = false)
        assertFalse(result.on)
        assertTrue(result.message.contains("OFF"))
    }

    @Test
    fun toggleDevice_unknownDevice_registersAndReturns() = runBlocking {
        val result = functions.toggleDevice(testContext, "new-smart-plug", on = true)
        assertEquals("new-smart-plug", result.deviceId)
        assertTrue(result.on)
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun toggleDevice_blankDeviceId_throws() = runBlocking {
        functions.toggleDevice(testContext, "   ", on = true)
    }
}
