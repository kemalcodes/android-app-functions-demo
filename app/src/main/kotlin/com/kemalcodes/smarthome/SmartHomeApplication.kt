package com.kemalcodes.smarthome

import android.app.Application
import androidx.appfunctions.service.AppFunctionConfiguration
import com.kemalcodes.smarthome.appfunctions.SmartHomeFunctions
import com.kemalcodes.smarthome.data.DeviceRepository
import com.kemalcodes.smarthome.data.TimerRepository

/**
 * Custom [Application] subclass that registers the [SmartHomeFunctions] factory with the
 * App Functions runtime.
 *
 * Because [SmartHomeFunctions] has constructor dependencies ([TimerRepository] and
 * [DeviceRepository]), the App Functions runtime cannot instantiate it via reflection alone.
 * Implementing [AppFunctionConfiguration.Provider] lets us supply a factory that creates the
 * functions class with the correct singletons injected — no DI framework required.
 */
class SmartHomeApplication : Application(), AppFunctionConfiguration.Provider {

    /** Shared in-memory timer store. Lives for the lifetime of the process. */
    val timerRepository = TimerRepository()

    /** Shared in-memory device-state store. Lives for the lifetime of the process. */
    val deviceRepository = DeviceRepository()

    override val appFunctionConfiguration: AppFunctionConfiguration
        get() = AppFunctionConfiguration.Builder()
            .addEnclosingClassFactory(SmartHomeFunctions::class.java) {
                SmartHomeFunctions(timerRepository, deviceRepository)
            }
            .build()
}
