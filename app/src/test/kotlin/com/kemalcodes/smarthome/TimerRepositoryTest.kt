package com.kemalcodes.smarthome

import com.kemalcodes.smarthome.data.TimerRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure JVM unit tests for [TimerRepository].
 *
 * No Android SDK, no App Functions alpha library, no emulator required — this is the always-
 * runnable baseline that can gate CI on any JVM.
 */
class TimerRepositoryTest {

    private lateinit var repo: TimerRepository

    @Before
    fun setUp() {
        repo = TimerRepository()
    }

    @Test
    fun createTimer_returnsNonBlankId() {
        val id = repo.createTimer(60, "Test")
        assertTrue("Timer ID should not be blank", id.isNotBlank())
    }

    @Test
    fun createTimer_storesTimer() {
        val id = repo.createTimer(120, "Coffee")
        val timer = repo.getTimer(id)
        assertNotNull(timer)
        assertEquals(120, timer!!.durationSeconds)
        assertEquals("Coffee", timer.label)
        assertFalse(timer.cancelled)
    }

    @Test
    fun createMultipleTimers_eachHasUniqueId() {
        val id1 = repo.createTimer(60, "A")
        val id2 = repo.createTimer(120, "B")
        val id3 = repo.createTimer(180, "C")
        val ids = setOf(id1, id2, id3)
        assertEquals("All timer IDs should be unique", 3, ids.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun createTimer_zeroDuration_throws() {
        repo.createTimer(0, "Bad")
    }

    @Test(expected = IllegalArgumentException::class)
    fun createTimer_negativeDuration_throws() {
        repo.createTimer(-5, "Bad")
    }

    @Test
    fun cancelTimer_existingActive_returnsTrue() {
        val id = repo.createTimer(300, "Pasta")
        val result = repo.cancelTimer(id)
        assertTrue(result)
    }

    @Test
    fun cancelTimer_existingActive_marksAsCancelled() {
        val id = repo.createTimer(300, "Pasta")
        repo.cancelTimer(id)
        val timer = repo.getTimer(id)
        assertNotNull(timer)
        assertTrue(timer!!.cancelled)
    }

    @Test
    fun cancelTimer_alreadyCancelled_returnsFalse() {
        val id = repo.createTimer(300, "Pasta")
        repo.cancelTimer(id)
        val secondResult = repo.cancelTimer(id)
        assertFalse("Cancelling an already-cancelled timer should return false", secondResult)
    }

    @Test
    fun cancelTimer_unknownId_returnsFalse() {
        val result = repo.cancelTimer("not-a-real-id")
        assertFalse(result)
    }

    @Test
    fun getTimer_unknownId_returnsNull() {
        assertNull(repo.getTimer("ghost"))
    }

    @Test
    fun allTimers_reflectsCreatedTimers() {
        repo.createTimer(60, "A")
        repo.createTimer(120, "B")
        assertEquals(2, repo.allTimers().size)
    }
}
