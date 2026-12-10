package com.jms.imagePicker.model

import android.net.Uri
import androidx.compose.runtime.Stable
import com.jms.imagePicker.Constants
import com.jms.imagePicker.edit.MediaEdit

@Stable
data class MediaContent(
    val id: Long,
    val title: String,
    val dateAt: Long,
    val data: String,
    val uri: Uri,
    val mimeType: String,
    val album: String?,
    val albumId: String?,
    val mediaType: MediaType = MediaType.Image,
    /** Length of a video in milliseconds; null for images or when unknown. */
    val durationMillis: Long? = null,
    /**
     * When the media was taken, in milliseconds since the epoch: `DATE_TAKEN`, or when the file
     * was last modified if it has none. The grid is sorted, and its date headers grouped, by it.
     */
    val dateTakenMillis: Long = dateAt * 1000,
    /** How the user edited this media in the picker, or null if not edited. */
    val edit: MediaEdit? = null,
    val selectedOrder: Int = Constants.NO_ORDER,
) {
    val selected: Boolean get() = selectedOrder != Constants.NO_ORDER
}

/**
 * This media with the picker's state for it: its place in [selectedUris] and its edit.
 * Paging items carry neither, so each place that shows them adds it.
 */
internal fun MediaContent.withPickerState(
    selectedUris: List<Uri>,
    edits: Map<Uri, MediaEdit>,
): MediaContent = copy(selectedOrder = selectedUris.indexOf(uri), edit = edits[uri])
