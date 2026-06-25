# Android App Functions Demo — Smart Home / Timers

**Android App Functions** is an Android 16 (API 36) platform API paired with the Jetpack
`androidx.appfunctions` library that lets apps expose typed Kotlin functions so on-device AI
assistants — primarily Google Gemini — can discover and invoke them from natural-language requests,
entirely on-device with no cloud round-trip. Think of it as Android's native answer to MCP.

This demo implements three custom App Functions for a smart-home / timer use case:
`startTimer`, `cancelTimer`, and `toggleDevice`.

Companion article: **<BLOG_URL>**

---

## Requirements

| Requirement | Value |
|---|---|
| Minimum Android OS | Android 16 (API 36) |
| Emulator image for ADB testing | API **36.1+** (AOSP or Google APIs); verified on API 37 / Android 17 |
| `compileSdk` / `targetSdk` | 37 |
| Library status | **Alpha** — `androidx.appfunctions:*:1.0.0-alpha09` — breaking changes expected |
| Gemini integration | **Private preview / EAP** — not available to arbitrary apps as of mid-2026 |
| Build tools | AGP 9.2.1, Kotlin 2.3.21, KSP 2.3.6, Gradle 9.4.1 |
| Java | 17+ |

> **API 36 only.** `minSdk = 36` means this app will not install on Android 15 or older.
> This is intentional — the App Functions platform API has no back-compat layer.

---

## Build & Run

```bash
git clone https://github.com/kemalcodes/android-app-functions-demo
cd android-app-functions-demo

# Build debug APK
./gradlew :app:assembleDebug

# Run pure JVM unit tests (no device needed — tests the repository layer)
./gradlew :app:testDebugUnitTest

# Install on a running API 36+ emulator or device
./gradlew :app:installDebug

# Run instrumented tests (API 36+ device/emulator required)
./gradlew :app:connectedDebugAndroidTest
```

Open the app after install — the main screen lets you invoke each function and see the result.

---

## Testing with ADB (API 36.1+ emulator/device required)

After install, the OS indexes function schemas via AppSearch (this can take a few seconds).
If `list-app-functions` returns empty immediately after install, wait ~10 s or trigger manually:

```bash
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED
```

### List registered functions

```bash
adb shell cmd app_function list-app-functions \
    --package com.kemalcodes.smarthome
```

### Start a 10-minute timer

```bash
adb shell "cmd app_function execute-app-function \
  --package com.kemalcodes.smarthome \
  --function 'com.kemalcodes.smarthome.appfunctions.SmartHomeFunctions#startTimer' \
  --parameters '{\"durationSeconds\":600,\"label\":\"Pasta timer\"}'"
```

Note the returned `timerId` — you will need it for `cancelTimer`.

### Cancel a timer

```bash
adb shell "cmd app_function execute-app-function \
  --package com.kemalcodes.smarthome \
  --function 'com.kemalcodes.smarthome.appfunctions.SmartHomeFunctions#cancelTimer' \
  --parameters '{\"timerId\":\"<paste-timerId-here>\"}'"
```

### Toggle a device

```bash
# Turn the living-room light on
adb shell "cmd app_function execute-app-function \
  --package com.kemalcodes.smarthome \
  --function 'com.kemalcodes.smarthome.appfunctions.SmartHomeFunctions#toggleDevice' \
  --parameters '{\"deviceId\":\"light-living-room\",\"on\":true}'"
```

> **Parameter encoding:** Use plain JSON values (not array-wrapped). Wrap the whole command in
> double quotes so the shell passes the JSON intact to `cmd`; use single quotes around the
> function id and the parameters JSON; backslash-escape inner double-quotes. Verified working on
> API 37 / Android 17.

Known device IDs: `light-living-room`, `light-bedroom`, `thermostat`, `fan`.

---

## Testing with the Official AppFunctions Testing Agent

Google's testing agent can invoke your functions with deterministic (or LLM-driven) inputs:

```bash
git clone https://github.com/android/appfunctions
cd appfunctions/agent

# Standard flavor (hardcoded inputs, no API key needed)
./run_privileged.sh --build --flavor standard

# Retail flavor (real Gemini LLM generates function calls — requires API key)
./run_privileged.sh --build --flavor retail --api-key YOUR_GEMINI_API_KEY
```

> The pre-built APK release is deprecated; you must build from source.

---

## Real Gemini Integration

End-to-end Gemini invocation ("Hey Gemini, set a 10-minute pasta timer") is **EAP-only** as of
mid-2026 and limited to Pixel 10 / Galaxy S26 series hardware with specific OTA builds.

See the official App Functions documentation for early-access / EAP details: https://developer.android.com/ai/appfunctions

---

## Project Structure

```
app/src/main/kotlin/com/kemalcodes/smarthome/
├── SmartHomeApplication.kt        # AppFunctionConfiguration.Provider — no DI framework needed
├── MainActivity.kt                 # Single-activity host for the debug UI
├── appfunctions/
│   └── SmartHomeFunctions.kt      # @AppFunction declarations + @AppFunctionSerializable types
├── data/
│   ├── TimerRepository.kt         # Pure Kotlin in-memory timer store (no Android deps)
│   └── DeviceRepository.kt        # Pure Kotlin in-memory device-state store
└── ui/
    ├── SmartHomeScreen.kt         # Debug Compose UI with self-invocation buttons
    └── theme/Theme.kt

app/src/test/                       # JVM unit tests (always runnable, no emulator needed)
app/src/androidTest/                # Instrumented tests (API 36+ device/emulator required)
```

---

## Architecture Notes

- **No Hilt.** `SmartHomeApplication` implements `AppFunctionConfiguration.Provider` directly and
  supplies a factory lambda — no DI framework needed for a single-module demo.
- **Self-invocation.** The debug UI calls `AppFunctionManager.executeAppFunction()` targeting
  `context.packageName` (itself). The platform grants this unconditionally — no
  `EXECUTE_APP_FUNCTIONS` permission is needed.
- **KDoc drives discoverability.** `@AppFunction(isDescribedByKDoc = true)` and
  `@AppFunctionSerializable(isDescribedByKDoc = true)` embed KDoc comments into the generated
  AppSearch schema. The AI agent reads these to choose which function to call and how to populate
  parameters — KDoc quality is the primary lever for agent accuracy.
- **KSP generates the XML schema.** The `appfunctions:aggregateAppFunctions=true` KSP arg in
  `app/build.gradle.kts` causes the compiler to produce `app_functions.xml` and
  `app_functions_v2.xml` inside the APK. Android indexes these via AppSearch on install.

---

## Alpha API Caveats

- `alpha09` renamed `AppFunctionManagerCompat` → `AppFunctionManager`. Pin the version and read
  release notes on every bump.
- `--parameters {}` is required even for parameter-less functions in ADB commands.
- AppSearch indexing is async. Functions may not appear in `list-app-functions` immediately after
  install.
- R8 / release builds may strip generated classes without the ProGuard rules in
  `app/proguard-rules.pro`.

---

## License

MIT — see [LICENSE](LICENSE).
