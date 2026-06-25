package com.kemalcodes.smarthome.ui

import android.app.appfunctions.AppFunctionException
import android.app.appfunctions.AppFunctionManager
import android.app.appfunctions.ExecuteAppFunctionRequest
import android.app.appfunctions.ExecuteAppFunctionResponse
import android.app.appsearch.GenericDocument
import android.content.Context
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import kotlin.coroutines.resume

// -------------------------------------------------------------------------------------------------
// Self-invocation helper (platform API — minSdk 36, no EXECUTE_APP_FUNCTIONS permission needed)
// -------------------------------------------------------------------------------------------------

/**
 * Builds a [GenericDocument] carrying named function parameters.
 *
 * The App Functions runtime unwraps this document to populate the Kotlin function's parameters.
 * AppSearch has no native int type, so [Int] values must be stored as [Long] via [setPropertyLong].
 */
private fun buildParams(block: GenericDocument.Builder<*>.() -> Unit): GenericDocument =
    GenericDocument.Builder<GenericDocument.Builder<*>>("", "params", "")
        .apply(block)
        .build()

/**
 * Wraps the platform [AppFunctionManager.executeAppFunction] callback in a coroutine.
 *
 * An app can always invoke its own App Functions — the platform grants self-invocation
 * unconditionally without requiring `EXECUTE_APP_FUNCTIONS`.
 */
private suspend fun Context.selfInvokeAppFunction(
    functionId: String,
    parameters: GenericDocument,
): Result<ExecuteAppFunctionResponse> {
    val manager = getSystemService(AppFunctionManager::class.java)
        ?: return Result.failure(
            IllegalStateException("AppFunctionManager not available (API < 36?)"),
        )

    val request = ExecuteAppFunctionRequest.Builder(packageName, functionId)
        .setParameters(parameters)
        .build()

    val executor = Executors.newSingleThreadExecutor()

    return suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        cont.invokeOnCancellation { signal.cancel() }
        manager.executeAppFunction(
            request,
            executor,
            signal,
            object : OutcomeReceiver<ExecuteAppFunctionResponse, AppFunctionException> {
                override fun onResult(result: ExecuteAppFunctionResponse) {
                    cont.resume(Result.success(result))
                }

                override fun onError(error: AppFunctionException) {
                    cont.resume(Result.failure(error))
                }
            },
        )
    }
}

/**
 * Extracts the actual return-value document from a response.
 *
 * The Jetpack serializer nests the `@AppFunctionSerializable` result under
 * [ExecuteAppFunctionResponse.PROPERTY_RETURN_VALUE] ("androidAppfunctionsReturnValue") inside
 * the top-level result document.
 */
private fun ExecuteAppFunctionResponse.returnValueDocument(): GenericDocument? =
    getResultDocument().getPropertyDocument(ExecuteAppFunctionResponse.PROPERTY_RETURN_VALUE)

// -------------------------------------------------------------------------------------------------
// Composable UI
// -------------------------------------------------------------------------------------------------

/**
 * Debug screen that self-invokes each App Function via [AppFunctionManager] and shows the result.
 *
 * This screen demonstrates the self-invocation path — it works without any special permissions
 * and serves as the primary development feedback loop before Gemini integration.
 *
 * For the ADB equivalent of each invocation, see the README.
 */
@Composable
fun SmartHomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pkg = context.packageName

    // KSP generates constants like SmartHomeFunctionsIds.START_TIMER_ID with these values.
    val startTimerId = "$pkg.appfunctions.SmartHomeFunctions#startTimer"
    val cancelTimerId = "$pkg.appfunctions.SmartHomeFunctions#cancelTimer"
    val toggleDeviceId = "$pkg.appfunctions.SmartHomeFunctions#toggleDevice"

    var timerLog by remember { mutableStateOf("") }
    var cancelLog by remember { mutableStateOf("") }
    var deviceLog by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    var durationInput by remember { mutableStateOf("300") }
    var labelInput by remember { mutableStateOf("Pasta timer") }
    var timerIdToCancel by remember { mutableStateOf("") }
    var deviceIdInput by remember { mutableStateOf("light-living-room") }
    var deviceOnInput by remember { mutableStateOf(true) }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Android App Functions Demo",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Self-invokes this app's own App Functions via AppFunctionManager (API 36+).\n" +
                    "No EXECUTE_APP_FUNCTIONS permission needed for self-invocation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            // --- startTimer ---
            FunctionCard(title = "startTimer") {
                OutlinedTextField(
                    value = durationInput,
                    onValueChange = { durationInput = it },
                    label = { Text("durationSeconds (Int)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text("label (String?, optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        scope.launch {
                            loading = true
                            timerLog = "Invoking…"
                            val duration = durationInput.toLongOrNull() ?: 300L
                            // AppSearch has no int type — send Int params as Long
                            val params = buildParams {
                                setPropertyLong("durationSeconds", duration)
                                setPropertyString("label", labelInput.ifBlank { "Timer" })
                            }
                            val result = context.selfInvokeAppFunction(startTimerId, params)
                            timerLog = result.fold(
                                onSuccess = { resp ->
                                    val rv = resp.returnValueDocument()
                                    val id = rv?.getPropertyString("timerId") ?: "<no timerId>"
                                    timerIdToCancel = id
                                    buildString {
                                        appendLine("OK")
                                        appendLine("timerId=$id")
                                        appendLine("durationSeconds=${rv?.getPropertyLong("durationSeconds")}")
                                        appendLine("label=${rv?.getPropertyString("label")}")
                                        appendLine("(raw: ${resp.getResultDocument()})")
                                    }
                                },
                                onFailure = { "ERROR: ${it.message}" },
                            )
                            loading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Invoke startTimer")
                }
                ResultBox(timerLog)
            }

            // --- cancelTimer ---
            FunctionCard(title = "cancelTimer") {
                OutlinedTextField(
                    value = timerIdToCancel,
                    onValueChange = { timerIdToCancel = it },
                    label = { Text("timerId (auto-filled from startTimer)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        scope.launch {
                            loading = true
                            cancelLog = "Invoking…"
                            val params = buildParams {
                                setPropertyString("timerId", timerIdToCancel)
                            }
                            val result = context.selfInvokeAppFunction(cancelTimerId, params)
                            cancelLog = result.fold(
                                onSuccess = { resp ->
                                    val rv = resp.returnValueDocument()
                                    buildString {
                                        appendLine("OK")
                                        appendLine("success=${rv?.getPropertyBoolean("success")}")
                                        appendLine("message=${rv?.getPropertyString("message")}")
                                    }
                                },
                                onFailure = { "ERROR: ${it.message}" },
                            )
                            loading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Invoke cancelTimer")
                }
                ResultBox(cancelLog)
            }

            // --- toggleDevice ---
            FunctionCard(title = "toggleDevice") {
                OutlinedTextField(
                    value = deviceIdInput,
                    onValueChange = { deviceIdInput = it },
                    label = { Text("deviceId") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("on:")
                    Switch(checked = deviceOnInput, onCheckedChange = { deviceOnInput = it })
                    Text(if (deviceOnInput) "true" else "false")
                }
                Button(
                    onClick = {
                        scope.launch {
                            loading = true
                            deviceLog = "Invoking…"
                            val params = buildParams {
                                setPropertyString("deviceId", deviceIdInput)
                                setPropertyBoolean("on", deviceOnInput)
                            }
                            val result = context.selfInvokeAppFunction(toggleDeviceId, params)
                            deviceLog = result.fold(
                                onSuccess = { resp ->
                                    val rv = resp.returnValueDocument()
                                    buildString {
                                        appendLine("OK")
                                        appendLine("deviceId=${rv?.getPropertyString("deviceId")}")
                                        appendLine("on=${rv?.getPropertyBoolean("on")}")
                                        appendLine("message=${rv?.getPropertyString("message")}")
                                    }
                                },
                                onFailure = { "ERROR: ${it.message}" },
                            )
                            loading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Invoke toggleDevice")
                }
                ResultBox(deviceLog)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FunctionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun ResultBox(log: String) {
    if (log.isNotBlank()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
        ) {
            Text(
                text = log,
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
