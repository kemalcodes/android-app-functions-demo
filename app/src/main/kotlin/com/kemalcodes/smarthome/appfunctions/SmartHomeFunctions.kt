package com.kemalcodes.smarthome.appfunctions

import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.service.AppFunction
import com.kemalcodes.smarthome.data.DeviceRepository
import com.kemalcodes.smarthome.data.TimerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exposes smart-home and timer operations as Android App Functions so that on-device AI
 * assistants (e.g. Gemini) can discover and invoke them from natural-language requests.
 *
 * Each `suspend fun` annotated with [AppFunction] is compiled by the KSP processor into an
 * XML schema that Android indexes via AppSearch. The KDoc comments are embedded in the schema
 * (`isDescribedByKDoc = true`) and drive the AI's understanding of what each function does.
 *
 * This class is instantiated by the Jetpack App Functions runtime; the [SmartHomeApplication]
 * registers a factory so that the shared [TimerRepository] and [DeviceRepository] singletons
 * are injected without a DI framework.
 */
class SmartHomeFunctions(
    private val timerRepository: TimerRepository,
    private val deviceRepository: DeviceRepository,
) {

    // -------------------------------------------------------------------------
    // Timer functions
    // -------------------------------------------------------------------------

    /**
     * Starts a countdown timer on the device.
     *
     * Use this function when the user asks to set a timer, start a countdown, or be reminded
     * after a specific duration. For example: "set a 10-minute pasta timer".
     *
     * @param appFunctionContext The execution context provided by the App Functions runtime.
     * @param durationSeconds Total duration of the timer in seconds. Must be greater than zero.
     *   Use 60 for one minute, 3600 for one hour.
     * @param label Optional human-readable name displayed next to the timer in the UI.
     *   Defaults to "Timer" if omitted.
     * @return A [TimerResult] describing the created timer, including its generated ID.
     * @throws AppFunctionInvalidArgumentException if durationSeconds is not greater than zero.
     */
    @AppFunction(isDescribedByKDoc = true)
    suspend fun startTimer(
        appFunctionContext: AppFunctionContext,
        durationSeconds: Int,
        label: String? = null,
    ): TimerResult = withContext(Dispatchers.Default) {
        if (durationSeconds <= 0) {
            throw AppFunctionInvalidArgumentException(
                "durationSeconds must be greater than zero, got $durationSeconds",
            )
        }
        val resolvedLabel = label ?: "Timer"
        val timerId = timerRepository.createTimer(
            durationSeconds = durationSeconds,
            label = resolvedLabel,
        )
        TimerResult(
            timerId = timerId,
            durationSeconds = durationSeconds,
            label = resolvedLabel,
        )
    }

    /**
     * Cancels a running countdown timer identified by its ID.
     *
     * Use this function when the user asks to cancel, stop, or dismiss a specific timer.
     * Pair with [startTimer] to get the ID returned at creation time.
     *
     * @param appFunctionContext The execution context provided by the App Functions runtime.
     * @param timerId The unique ID of the timer to cancel, as returned by [startTimer].
     * @return A [CancelResult] indicating whether the cancellation succeeded.
     * @throws AppFunctionElementNotFoundException if no timer with this ID exists.
     */
    @AppFunction(isDescribedByKDoc = true)
    suspend fun cancelTimer(
        appFunctionContext: AppFunctionContext,
        timerId: String,
    ): CancelResult = withContext(Dispatchers.Default) {
        if (timerRepository.getTimer(timerId) == null) {
            throw AppFunctionElementNotFoundException("No timer found with id: $timerId")
        }
        val success = timerRepository.cancelTimer(timerId)
        CancelResult(
            timerId = timerId,
            success = success,
            message = if (success) "Timer $timerId cancelled." else "Timer $timerId was already cancelled.",
        )
    }

    // -------------------------------------------------------------------------
    // Device-control functions
    // -------------------------------------------------------------------------

    /**
     * Switches a smart-home device on or off.
     *
     * Use this function when the user asks to turn on/off a light, appliance, or any connected
     * device. For example: "turn off the bedroom light" or "switch on the fan".
     *
     * @param appFunctionContext The execution context provided by the App Functions runtime.
     * @param deviceId The unique identifier of the device to control. Known device IDs:
     *   "light-living-room", "light-bedroom", "thermostat", "fan".
     * @param on `true` to switch the device on; `false` to switch it off.
     * @return A [DeviceStateResult] reflecting the device's state after the operation.
     */
    @AppFunction(isDescribedByKDoc = true)
    suspend fun toggleDevice(
        appFunctionContext: AppFunctionContext,
        deviceId: String,
        on: Boolean,
    ): DeviceStateResult = withContext(Dispatchers.Default) {
        if (deviceId.isBlank()) {
            throw AppFunctionInvalidArgumentException("deviceId must not be blank")
        }
        val device = deviceRepository.toggleDevice(deviceId, on)
        DeviceStateResult(
            deviceId = device.id,
            on = device.on,
            message = "Device ${device.id} is now ${if (device.on) "ON" else "OFF"}.",
        )
    }

    // -------------------------------------------------------------------------
    // @AppFunctionSerializable return types
    // -------------------------------------------------------------------------

    /**
     * Describes a countdown timer created by [startTimer].
     *
     * The KSP compiler embeds each property's KDoc into the AppSearch schema, giving
     * the AI agent a precise understanding of each field's meaning.
     */
    @AppFunctionSerializable(isDescribedByKDoc = true)
    data class TimerResult(
        /** Unique identifier assigned to this timer by the system. */
        val timerId: String,
        /** Total duration of the timer in seconds, as requested. */
        val durationSeconds: Int,
        /** Human-readable label displayed next to the timer in the UI. */
        val label: String,
    )

    /**
     * Describes the outcome of a [cancelTimer] operation.
     */
    @AppFunctionSerializable(isDescribedByKDoc = true)
    data class CancelResult(
        /** The ID of the timer that was targeted for cancellation. */
        val timerId: String,
        /** `true` if the timer was successfully cancelled; `false` if already cancelled. */
        val success: Boolean,
        /** A human-readable status message confirming the action taken. */
        val message: String,
    )

    /**
     * Describes the current state of a smart-home device after a [toggleDevice] call.
     */
    @AppFunctionSerializable(isDescribedByKDoc = true)
    data class DeviceStateResult(
        /** The unique identifier of the device that was toggled. */
        val deviceId: String,
        /** `true` if the device is now on; `false` if it is now off. */
        val on: Boolean,
        /** A human-readable confirmation message suitable for presenting to the user. */
        val message: String,
    )
}
