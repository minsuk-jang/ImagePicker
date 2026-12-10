package com.jms.imagePicker.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
internal class CameraCaptureState(
    private val scope: CoroutineScope,
    private val context: Context,
    private val mediaCapture: MediaCapture,
    private val pending: MutableState<PendingCapture?>,
    private val options: () -> CaptureOptions,
    private val onError: (Throwable) -> Unit,
) {
    internal lateinit var launchCamera: (Uri) -> Unit
    internal lateinit var requestPermissions: (Array<String>) -> Unit

    /** Takes a photo; ignored while one is already being taken. */
    fun capture() {
        if (pending.value != null) return

        val undeclared = capturePermissions().filterNot { context.declares(it) }
        if (undeclared.isNotEmpty()) {
            onError(SecurityException("Declare $undeclared in AndroidManifest.xml to take photos"))
            return
        }
        val missing = capturePermissions().filterNot { context.isGranted(it) }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray()) else start()
    }

    internal fun onPermissionsResult(granted: Map<String, Boolean>) {
        if (granted.isNotEmpty() && granted.values.all { it }) start()
        else onError(SecurityException("Permission denied: ${granted.filterValues { !it }.keys}"))
    }

    private fun start() {
        scope.launch {
            val capture = runCatching { mediaCapture.prepare() }
                .getOrElse { return@launch onError(it) }
            pending.value = capture
            try {
                launchCamera(capture.outputUri)
            } catch (e: Exception) {
                // No camera app (ActivityNotFoundException), or the camera was refused.
                pending.value = null
                mediaCapture.discard(capture)
                onError(e)
            }
        }
    }

    internal fun onCameraResult(success: Boolean, onCaptured: (Uri) -> Unit) {
        val capture = pending.value ?: return
        scope.launch {
            try {
                if (success) onCaptured(mediaCapture.complete(capture, options()))
                else mediaCapture.discard(capture)
            } catch (e: Exception) {
                onError(e)
            } finally {
                pending.value = null
            }
        }
    }

    /**
     * Permissions taking a photo needs on this device:
     * - CAMERA, only if the app declares it: Android then refuses the camera intent until it is
     *   granted. Apps that do not declare it need no permission to use the camera app.
     * - WRITE_EXTERNAL_STORAGE on API 28 and below, to add the photo to the gallery.
     */
    private fun capturePermissions(): List<String> = buildList {
        if (context.declares(Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}

private fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Suppress("DEPRECATION")
private fun Context.declares(permission: String): Boolean = runCatching {
    packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        .requestedPermissions?.contains(permission) == true
}.getOrDefault(false)

/**
 * Takes photos with the device's camera app and saves them to the gallery.
 * A photo in progress survives the picker's process being killed while the camera is open.
 *
 * @param onCaptured Called with the saved photo's uri.
 * @param onError Called when the photo could not be taken or saved.
 */
@Composable
internal fun rememberCameraCapture(
    options: CaptureOptions,
    onCaptured: (Uri) -> Unit,
    onError: (Throwable) -> Unit,
): CameraCaptureState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOptions by rememberUpdatedState(options)
    val currentOnCaptured by rememberUpdatedState(onCaptured)
    val currentOnError by rememberUpdatedState(onError)
    val pending = rememberSaveable(saver = PendingCaptureSaver) { mutableStateOf(null) }

    val state = remember(scope, context) {
        CameraCaptureState(
            scope = scope,
            context = context,
            mediaCapture = MediaCapture(context),
            pending = pending,
            options = { currentOptions },
            onError = { currentOnError(it) },
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {
        state.onCameraResult(success = it, onCaptured = { uri -> currentOnCaptured(uri) })
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { state.onPermissionsResult(it) }

    state.launchCamera = { cameraLauncher.launch(it) }
    state.requestPermissions = { permissionLauncher.launch(it) }
    return state
}

private val PendingCaptureSaver = listSaver<MutableState<PendingCapture?>, Any?>(
    save = { state ->
        state.value?.let { listOf(it.outputUri, it.displayName, it.cacheFilePath) } ?: emptyList()
    },
    restore = { values ->
        mutableStateOf(
            if (values.isEmpty()) null
            else PendingCapture(
                outputUri = values[0] as Uri,
                displayName = values[1] as String,
                cacheFilePath = values[2] as String,
            )
        )
    }
)
