package com.jms.imagePicker.model

import android.net.Uri
import androidx.compose.runtime.Stable
import com.jms.imagePicker.Constants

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
    val selectedOrder: Int = Constants.NO_ORDER,
) {
    val selected: Boolean get() = selectedOrder != Constants.NO_ORDER
}
