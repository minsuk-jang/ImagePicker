package com.jms.imagePicker.permission

import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jms.imagePicker.model.MediaType

@Stable
internal class MediaAccessState(
    initial: MediaAccess,
    private val mediaTypes: Set<MediaType>,
) {
    var access: MediaAccess by mutableStateOf(initial)
        internal set

    internal var launcher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>? = null

    /** Shows the system dialog to change which media the app may read. */
    fun request() {
        launcher?.launch(mediaAccessRequestPermissions(mediaTypes))
    }
}

/**
 * Tracks [MediaAccess] for [mediaTypes]. It is checked again whenever the screen resumes,
 * because the user can change it in the system dialog or in Settings.
 *
 * [onAccessChanged] is called when the media the app may read could have changed:
 * when the access level changes, and on every resume or dialog result while access is
 * [MediaAccess.Limited], since the user may have picked other items at the same level.
 */
@Composable
internal fun rememberMediaAccess(
    mediaTypes: Set<MediaType>,
    onAccessChanged: () -> Unit,
): MediaAccessState {
    val context = LocalContext.current
    val currentOnAccessChanged by rememberUpdatedState(onAccessChanged)
    val state = remember(mediaTypes) {
        MediaAccessState(initial = context.mediaAccess(mediaTypes), mediaTypes = mediaTypes)
    }

    fun recheck() {
        val previous = state.access
        val current = context.mediaAccess(mediaTypes)
        state.access = current
        if (current != previous || current == MediaAccess.Limited) currentOnAccessChanged()
    }

    state.launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { recheck() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, state) {
        var firstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            // The first resume happens right after composition: nothing has changed yet.
            if (firstResume) {
                firstResume = false
                return@LifecycleEventObserver
            }
            recheck()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return state
}
