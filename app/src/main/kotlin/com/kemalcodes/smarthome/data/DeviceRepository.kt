package com.kemalcodes.smarthome.data

import java.util.concurrent.ConcurrentHashMap

/**
 * An in-memory store for smart-home device on/off state.
 *
 * This class holds no Android-platform dependencies and is safe to use in pure JVM unit tests.
 * Device IDs are arbitrary strings — the caller is responsible for knowing the valid set.
 */
class DeviceRepository {

    data class Device(
        val id: String,
        var on: Boolean,
    )

    // Pre-populate with a handful of demo devices.
    private val devices = ConcurrentHashMap<String, Device>().apply {
        put("light-living-room", Device("light-living-room", on = false))
        put("light-bedroom", Device("light-bedroom", on = false))
        put("thermostat", Device("thermostat", on = true))
        put("fan", Device("fan", on = false))
    }

    /**
     * Toggles the on/off state of a device.
     *
     * If the device ID is not recognised, this method registers it as a new device with the
     * requested state (permissive discovery behaviour).
     *
     * @param deviceId The unique identifier of the device to toggle.
     * @param on `true` to switch on; `false` to switch off.
     * @return The updated [Device] reflecting the new state.
     */
    fun toggleDevice(deviceId: String, on: Boolean): Device {
        val device = devices.getOrPut(deviceId) { Device(id = deviceId, on = on) }
        device.on = on
        return device
    }

    /** Returns the current state of a device, or `null` if it is not known. */
    fun getDevice(deviceId: String): Device? = devices[deviceId]

    /** Returns a snapshot of all known devices. */
    fun allDevices(): List<Device> = devices.values.toList()
}
