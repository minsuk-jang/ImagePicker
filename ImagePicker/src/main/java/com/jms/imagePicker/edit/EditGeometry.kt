package com.jms.imagePicker.edit

import kotlin.math.max
import kotlin.math.min

/**
 * A flip followed by a clockwise rotation: the eight ways an image can be turned upright.
 * EXIF orientations and [MediaEdit]s are both expressed as one.
 */
internal data class Orientation(val flip: Boolean = false, val rotation: Int = 0) {

    /** This, then [next]. */
    fun then(next: Orientation): Orientation =
        // A rotation followed by a flip is the flip followed by the opposite rotation.
        if (next.flip) Orientation(!flip, normalize(next.rotation - rotation))
        else Orientation(flip, normalize(rotation + next.rotation))

    fun inverse(): Orientation =
        if (flip) this else Orientation(false, normalize(-rotation))

    /** Whether width and height trade places. */
    val swapsSides: Boolean get() = rotation % 180 != 0

    /** Where the fractional point (x, y) of the image ends up. */
    fun map(x: Float, y: Float): Pair<Float, Float> {
        var px = if (flip) 1f - x else x
        var py = y
        repeat(rotation / 90) {
            val nx = 1f - py
            py = px
            px = nx
        }
        return px to py
    }

    fun map(rect: CropRect): CropRect {
        val (x1, y1) = map(rect.left, rect.top)
        val (x2, y2) = map(rect.right, rect.bottom)
        return CropRect(min(x1, x2), min(y1, y2), max(x1, x2), max(y1, y2))
    }

    companion object {
        val Identity = Orientation()

        private fun normalize(degrees: Int) = ((degrees % 360) + 360) % 360

        /** From an `ExifInterface.TAG_ORIENTATION` value. */
        fun fromExif(value: Int): Orientation = when (value) {
            2 -> Orientation(flip = true, rotation = 0)
            3 -> Orientation(rotation = 180)
            4 -> Orientation(flip = true, rotation = 180)
            5 -> Orientation(flip = true, rotation = 270)
            6 -> Orientation(rotation = 90)
            7 -> Orientation(flip = true, rotation = 90)
            8 -> Orientation(rotation = 270)
            else -> Identity
        }
    }
}

internal val MediaEdit.orientation: Orientation get() = Orientation(flipHorizontal, rotation)

/** Rotates the edit a quarter turn, keeping the same part of the image cropped. */
internal fun MediaEdit.rotated(clockwise: Boolean): MediaEdit {
    val turn = Orientation(rotation = if (clockwise) 90 else 270)
    val next = orientation.then(turn)
    return copy(
        rotation = next.rotation,
        flipHorizontal = next.flip,
        crop = turn.map(crop),
        // A locked ratio turns with the image: 4:3 becomes 3:4.
        aspectRatio = if (aspectRatio.isFree) aspectRatio
        else AspectRatio(aspectRatio.height, aspectRatio.width),
    )
}

/** Mirrors the edit left to right, keeping the same part of the image cropped. */
internal fun MediaEdit.flipped(): MediaEdit {
    // Mirroring the displayed image is the same as flipping before a rotation that is
    // reversed: F R(r) F = R(-r).
    val mirror = Orientation(flip = true)
    val next = orientation.then(mirror)
    return copy(rotation = next.rotation, flipHorizontal = next.flip, crop = mirror.map(crop))
}

/** The edges or corner a crop handle moves. */
internal enum class CropHandle(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    TopLeft(true, true, false, false),
    Top(false, true, false, false),
    TopRight(false, true, true, false),
    Right(false, false, true, false),
    BottomRight(false, false, true, true),
    Bottom(false, false, false, true),
    BottomLeft(true, false, false, true),
    Left(true, false, false, false);

    val isCorner: Boolean get() = (left || right) && (top || bottom)
}

/**
 * Limits for crop changes. Sizes are fractions of the image.
 *
 * @param ratio The crop's width over its height in these fractions, or null if free. For an
 * image [imageAspect] wide per unit of height, a pixel ratio r is r / imageAspect here.
 * @param limits Where the crop's edges may go: the whole image, or the part of it on screen.
 */
internal data class CropBounds(
    val minWidth: Float,
    val minHeight: Float,
    val ratio: Float?,
    val limits: CropRect = CropRect.Full,
)

internal fun normalizedRatio(aspectRatio: AspectRatio, imageAspect: Float): Float? =
    aspectRatio.value?.let { it / imageAspect }

/** The largest rectangle of [ratio] centered in [rect]. */
internal fun CropRect.fitRatio(ratio: Float?): CropRect {
    if (ratio == null) return this
    val w = min(width, height * ratio)
    val h = w / ratio
    val cx = (left + right) / 2
    val cy = (top + bottom) / 2
    return CropRect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
}

/** Moves the crop by (dx, dy), staying inside the image. */
internal fun CropRect.moved(dx: Float, dy: Float): CropRect {
    val x = dx.coerceIn(-left, 1f - right)
    val y = dy.coerceIn(-top, 1f - bottom)
    return CropRect(left + x, top + y, right + x, bottom + y)
}

/**
 * Drags [handle] by (dx, dy). The crop stays inside the image and at least the minimum size.
 * With a locked ratio only corners resize, about the opposite corner.
 */
internal fun CropRect.resized(handle: CropHandle, dx: Float, dy: Float, bounds: CropBounds): CropRect {
    val ratio = bounds.ratio
    if (ratio == null) {
        var l = left
        var t = top
        var r = right
        var b = bottom
        val lim = bounds.limits
        if (handle.left) l = (left + dx).coerceIn(min(lim.left, left), max(left, right - bounds.minWidth))
        if (handle.right) r = (right + dx).coerceIn(min(right, left + bounds.minWidth), max(lim.right, right))
        if (handle.top) t = (top + dy).coerceIn(min(lim.top, top), max(top, bottom - bounds.minHeight))
        if (handle.bottom) b = (bottom + dy).coerceIn(min(bottom, top + bounds.minHeight), max(lim.bottom, bottom))
        return CropRect(l, t, r, b)
    }
    if (!handle.isCorner) return this

    // The opposite corner stays put; the size follows the drag along whichever axis moved more.
    val anchorX = if (handle.left) right else left
    val anchorY = if (handle.top) bottom else top
    val proposedW = if (handle.left) width - dx else width + dx
    val proposedH = if (handle.top) height - dy else height + dy
    val lim = bounds.limits
    val maxW = max(width, if (handle.left) anchorX - lim.left else lim.right - anchorX)
    val maxH = max(height, if (handle.top) anchorY - lim.top else lim.bottom - anchorY)
    val minW = max(bounds.minWidth, bounds.minHeight * ratio)

    val w = max(proposedW, proposedH * ratio)
        .coerceAtMost(min(maxW, maxH * ratio))
        .coerceAtLeast(min(minW, min(maxW, maxH * ratio)))
    val h = w / ratio
    val l = if (handle.left) anchorX - w else anchorX
    val t = if (handle.top) anchorY - h else anchorY
    return CropRect(l, t, l + w, t + h)
}

/**
 * The edit of a media not edited before: the whole image, cropped to [initialRatio] if it is
 * not free. [imageAspect] is the upright image's width over height.
 */
internal fun startingEdit(initialRatio: AspectRatio, imageAspect: Float): MediaEdit =
    MediaEdit().withAspectRatio(initialRatio, imageAspect)

/**
 * The edit locked to [ratio], with the largest such crop fitted and centered in the image;
 * freeing the ratio keeps the crop. [imageAspect] is the shown image's width over height.
 */
internal fun MediaEdit.withAspectRatio(ratio: AspectRatio, imageAspect: Float): MediaEdit = copy(
    aspectRatio = ratio,
    crop = if (ratio.isFree) crop else CropRect.Full.fitRatio(normalizedRatio(ratio, imageAspect)),
)
