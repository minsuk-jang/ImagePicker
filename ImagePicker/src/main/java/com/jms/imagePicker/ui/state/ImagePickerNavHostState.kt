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
import android.content.Context
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.edit.CropRect
import com.jms.imagePicker.edit.ExportOptions
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.edit.MediaExporter
import com.jms.imagePicker.edit.PickedMedia
import com.jms.imagePicker.edit.clearExportedMedia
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
 * @param initialEdits Edits to start with, by media uri, e.g. [edits] from an earlier session.
 *
 */
@Stable
class ImagePickerNavHostState(
    val max: Int = Constants.MAX_SIZE,
    initialSelection: List<Uri> = emptyList(),
    val mediaFilter: MediaFilter = MediaFilter.ImageOnly,
    val albumOptions: AlbumOptions = AlbumOptions(),
    initialEdits: Map<Uri, MediaEdit> = emptyMap(),
) {
    private var _selectedUris: List<Uri> by mutableStateOf(initialSelection.distinct().take(max))
    private var _selectedMediaContents: List<MediaContent> by mutableStateOf(emptyList())
    private var _edits: Map<Uri, MediaEdit> by mutableStateOf(initialEdits)

    /**
     * The user's edits, by media uri. They describe the edit only: [export] writes the edited
     * images. Edits of deselected media are kept, in case they are selected again.
     */
    val edits: Map<Uri, MediaEdit> get() = _edits

    /**
     * The selected media, ready to use: edited images, and images [options] asks to process,
     * are written to new files; others keep their original uri. Runs off the main thread.
     *
     * @see ExportOptions
     * @see clearExportedMedia
     */
    suspend fun export(context: Context, options: ExportOptions = ExportOptions()): List<PickedMedia> =
        MediaExporter(context.applicationContext).export(selectedMediaContents, edits, options)

    internal fun updateEdits(edits: Map<Uri, MediaEdit>) {
        _edits = edits
    }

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
                    ArrayList(it.edits.map { (uri, edit) -> saveEdit(uri, edit) }),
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
                    initialEdits = (it[8] as List<List<Any>>).associate(::restoreEdit),
                )
            }
        )
    }
}

internal fun saveEdit(uri: Uri, edit: MediaEdit): ArrayList<Any> = arrayListOf(
    uri, edit.rotation, edit.flipHorizontal,
    edit.crop.left, edit.crop.top, edit.crop.right, edit.crop.bottom,
    edit.aspectRatio.width, edit.aspectRatio.height,
)

internal fun restoreEdit(saved: List<Any>): Pair<Uri, MediaEdit> = saved[0] as Uri to MediaEdit(
    rotation = saved[1] as Int,
    flipHorizontal = saved[2] as Boolean,
    crop = CropRect(saved[3] as Float, saved[4] as Float, saved[5] as Float, saved[6] as Float),
    aspectRatio = AspectRatio(saved[7] as Int, saved[8] as Int),
)
