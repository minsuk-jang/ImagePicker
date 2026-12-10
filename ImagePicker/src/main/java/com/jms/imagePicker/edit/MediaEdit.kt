package com.jms.imagePicker.edit

import androidx.compose.runtime.Immutable

/**
 * How a media is edited, without touching the original: the picker draws it edited, and
 * `ImagePickerNavHostState.export` writes the edited file.
 *
 * The image is first rotated and flipped, then [crop] is taken from the result.
 *
 * @param rotation Clockwise rotation in degrees: 0, 90, 180 or 270.
 * @param flipHorizontal Whether the image is mirrored left to right, before rotating.
 * @param crop The part to keep, in the rotated and flipped image.
 * @param aspectRatio The ratio the crop was locked to while editing.
 */
@Immutable
data class MediaEdit(
    val rotation: Int = 0,
    val flipHorizontal: Boolean = false,
    val crop: CropRect = CropRect.Full,
    val aspectRatio: AspectRatio = AspectRatio.Free,
) {
    init {
        require(rotation in setOf(0, 90, 180, 270)) { "rotation must be 0, 90, 180 or 270" }
    }

    /** Whether this changes the image at all. */
    val isIdentity: Boolean get() = rotation == 0 && !flipHorizontal && crop == CropRect.Full
}

/**
 * A rectangle in fractions of an image's width and height: 0 is the left or top edge,
 * 1 the right or bottom edge.
 */
@Immutable
data class CropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        val Full = CropRect(0f, 0f, 1f, 1f)
    }
}

/** A crop ratio, width to height. [Free] leaves the crop unconstrained. */
@Immutable
data class AspectRatio(val width: Int, val height: Int) {
    init {
        require((width == 0 && height == 0) || (width > 0 && height > 0)) {
            "width and height must both be positive, or both 0 for Free"
        }
    }

    val isFree: Boolean get() = width == 0

    /** Width divided by height, or null for [Free]. */
    val value: Float? get() = if (isFree) null else width.toFloat() / height

    override fun toString(): String = if (isFree) "Free" else "$width:$height"

    companion object {
        val Free = AspectRatio(0, 0)
        val Square = AspectRatio(1, 1)
        val Defaults = listOf(Free, Square, AspectRatio(4, 3), AspectRatio(3, 4), AspectRatio(16, 9))
    }
}
