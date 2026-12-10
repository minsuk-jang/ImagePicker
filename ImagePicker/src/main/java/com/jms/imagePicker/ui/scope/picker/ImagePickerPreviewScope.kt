package com.jms.imagePicker.ui.scope.picker

import androidx.compose.runtime.Stable
import com.jms.imagePicker.model.MediaContent


@Stable
interface ImagePickerPreviewScope {
    /** The list of media contents currently selected. */
    val selectedMediaContents: List<MediaContent>

    /**
     * Deselect media content
     */
    fun onDeselect(mediaContent: MediaContent)

    /**
     * Changes the selection order: moves the item at [from] to [to].
     * Both are indexes into [selectedMediaContents]. Each item's `selectedOrder` follows.
     * Out-of-range indexes are ignored.
     */
    fun onMove(from: Int, to: Int)

    /** Opens `EditScreen` for [mediaContent]. Declare `EditScreen` in the graph to use it. */
    fun onNavigateToEditScreen(mediaContent: MediaContent)
}
