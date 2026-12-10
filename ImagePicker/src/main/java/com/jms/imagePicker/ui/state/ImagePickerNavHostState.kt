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
import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.AlbumSort
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaFilter
import com.jms.imagePicker.model.MediaType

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
 * @param mediaFilter Which media to show. Defaults to images without GIFs.
 * @param albumOptions How albums are named and ordered.
 *
 */
@Composable
fun rememberImagePickerNavHostState(
    max: Int = Constants.MAX_SIZE,
    initialSelection: List<Uri> = emptyList(),
    mediaFilter: MediaFilter = MediaFilter.ImageOnly,
    albumOptions: AlbumOptions = AlbumOptions(),
): ImagePickerNavHostState {
    return rememberSaveable(saver = ImagePickerNavHostState.Saver) {
        ImagePickerNavHostState(
            max = max,
            initialSelection = initialSelection,
            mediaFilter = mediaFilter,
            albumOptions = albumOptions,
        )
    }
}

/**
 *
 * Holds the selection state and configuration for the [ImagePickerNavHost].
 *
 * @param max The maximum number of media items allowed to be selected.
 * @param initialSelection Uris of media to show as already selected when the picker opens.
 * @param mediaFilter Which media to show.
 * @param albumOptions How albums are named and ordered.
 *
 */
@Stable
class ImagePickerNavHostState(
    val max: Int = Constants.MAX_SIZE,
    initialSelection: List<Uri> = emptyList(),
    val mediaFilter: MediaFilter = MediaFilter.ImageOnly,
    val albumOptions: AlbumOptions = AlbumOptions(),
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
        /** Saves the configuration and the selected uris; the media contents are looked up again. */
        val Saver: Saver<ImagePickerNavHostState, Any> = listSaver(
            save = {
                val filter = it.mediaFilter
                listOf(
                    it.max,
                    ArrayList(it.selectedUris),
                    ArrayList(filter.mediaTypes.map { type -> type.name }),
                    ArrayList(filter.excludeMimeTypes),
                    ArrayList(filter.includeMimeTypes),
                    filter.maxVideoDurationMillis,
                    it.albumOptions.allAlbumName,
                    it.albumOptions.sort.name,
                )
            },
            restore = {
                @Suppress("UNCHECKED_CAST")
                ImagePickerNavHostState(
                    max = it[0] as Int,
                    initialSelection = it[1] as List<Uri>,
                    mediaFilter = MediaFilter(
                        mediaTypes = (it[2] as List<String>).map(MediaType::valueOf).toSet(),
                        excludeMimeTypes = (it[3] as List<String>).toSet(),
                        includeMimeTypes = (it[4] as List<String>).toSet(),
                        maxVideoDurationMillis = it[5] as Long?,
                    ),
                    albumOptions = AlbumOptions(
                        allAlbumName = it[6] as String,
                        sort = AlbumSort.valueOf(it[7] as String),
                    ),
                )
            }
        )
    }
}
