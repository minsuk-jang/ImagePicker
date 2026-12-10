package com.jms.imagePicker.ui.state

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.jms.imagePicker.Constants
import com.jms.imagePicker.model.MediaContent

/**
 *
 * Remembers and provides the [ImagePickerNavHostState] to be used with [ImagePickerNavHost].
 *
 * The selection survives configuration changes and process death.
 *
 * @param max The maximum number of media items allowed to be selected.
 * @param initialSelection Uris of media to show as already selected when the picker opens,
 * for example the result of an earlier pick. Items that no longer exist are dropped,
 * and only the first [max] are kept.
 *
 */
@Composable
fun rememberImagePickerNavHostState(
    max: Int = Constants.MAX_SIZE,
    initialSelection: List<Uri> = emptyList(),
): ImagePickerNavHostState {
    return rememberSaveable(saver = ImagePickerNavHostState.Saver) {
        ImagePickerNavHostState(max = max, initialSelection = initialSelection)
    }
}

/**
 *
 * Holds the selection state and configuration for the [ImagePickerNavHost].
 *
 * @param max The maximum number of media items allowed to be selected.
 * @param initialSelection Uris of media to show as already selected when the picker opens.
 *
 */
@Stable
class ImagePickerNavHostState(
    val max: Int = Constants.MAX_SIZE,
    initialSelection: List<Uri> = emptyList(),
) {
    private var _selectedUris: List<Uri> by mutableStateOf(initialSelection.distinct().take(max))
    private var _selectedMediaContents: List<MediaContent> by mutableStateOf(emptyList())

    /**
     * Uris of the selected media, in selection order.
     * Pass them as `initialSelection` to open the picker with the same selection again.
     */
    val selectedUris: List<Uri> get() = _selectedUris

    /**
     *
     * The currently selected list of media content.
     */
    val selectedMediaContents: List<MediaContent> get() = _selectedMediaContents

    internal fun updateSelectedUris(uris: List<Uri>) {
        _selectedUris = uris
    }

    internal fun updateMediaContents(mediaContents: List<MediaContent>) {
        _selectedMediaContents = mediaContents
    }

    companion object {
        /** Saves [max] and the selected uris; the media contents are looked up again. */
        val Saver: Saver<ImagePickerNavHostState, Any> = listSaver(
            save = { listOf(it.max, ArrayList(it.selectedUris)) },
            restore = {
                @Suppress("UNCHECKED_CAST")
                ImagePickerNavHostState(
                    max = it[0] as Int,
                    initialSelection = it[1] as List<Uri>,
                )
            }
        )
    }
}
