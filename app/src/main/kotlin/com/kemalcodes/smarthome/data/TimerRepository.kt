package com.kemalcodes.smarthome.data

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * An in-memory store for countdown timers.
 *
 * This class holds no Android-platform dependencies and is safe to use in pure JVM unit tests.
 * The actual timer countdown is not implemented here — this is a state store that tracks which
 * timers exist and whether they have been cancelled.
 */
class TimerRepository {

    data class Timer(
        val id: String,
        val durationSeconds: Int,
        val label: String,
        var cancelled: Boolean = false,
    )

    private val timers = ConcurrentHashMap<String, Timer>()

    /**
     * Creates a new timer and returns its unique ID.
     *
     * @param durationSeconds Must be > 0.
     * @param label Human-readable name.
     * @return The newly assigned timer ID.
     */
    fun createTimer(durationSeconds: Int, label: String): String {
        require(durationSeconds > 0) { "durationSeconds must be > 0, got $durationSeconds" }
        val id = UUID.randomUUID().toString()
        timers[id] = Timer(id = id, durationSeconds = durationSeconds, label = label)
        return id
    }

    /**
     * Cancels an existing timer by its ID.
     *
     * @return `true` if the timer existed and was cancelled; `false` if it was already cancelled
     *   or not found.
     */
    fun cancelTimer(timerId: String): Boolean {
        val timer = timers[timerId] ?: return false
        if (timer.cancelled) return false
        timer.cancelled = true
        return true
    }

    /** Returns the timer with the given ID, or `null` if not found. */
    fun getTimer(timerId: String): Timer? = timers[timerId]

    /** Returns a snapshot of all timers (active and cancelled). */
    fun allTimers(): List<Timer> = timers.values.toList()
}
