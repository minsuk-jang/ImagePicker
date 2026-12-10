package com.jms.imagePicker.ui.scope

import androidx.compose.runtime.Stable
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.model.MediaContent

/** What the edit screen's bars can show and do. */
@Stable
interface EditScreenScope {
    /** The media being edited. */
    val mediaContent: MediaContent

    /** The edit so far. It is saved only by [onDone]. */
    val edit: MediaEdit

    /** The crop ratios to offer, as given to `EditScreen`. */
    val aspectRatios: List<AspectRatio>

    /** Turns the image a quarter turn, counterclockwise by default. */
    fun rotate(clockwise: Boolean = false)

    /** Mirrors the image left to right. */
    fun flipHorizontal()

    /** Locks the crop to [ratio], fitting the largest such crop in the image. */
    fun setAspectRatio(ratio: AspectRatio)

    /**
     * Undoes every change: back to the whole image, or with an `initialAspectRatio`, to its
     * centered crop.
     */
    fun reset()

    /** Saves the edit, selects the media if it is not selected yet, and goes back. */
    fun onDone()

    /** Goes back without saving. */
    fun onCancel()
}
