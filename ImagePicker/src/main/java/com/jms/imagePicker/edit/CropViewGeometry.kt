package com.jms.imagePicker.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The editor shows a crop frame over the image. Both are screen rectangles; the crop is the
 * frame's place in the image, in fractions of the image. Any two of crop, frame and image
 * give the third.
 *
 * At rest the frame is as large as fits in the area, centered, and the image is placed around
 * it. While a handle is dragged the image stays put and the frame changes; when it is let go
 * both move together back to rest, which leaves the crop as it is.
 */

/** The frame at rest: the crop's shape, as large as fits in [area], centered. */
internal fun restingFrame(crop: CropRect, imageSize: Size, area: Rect): Rect {
    val cropW = crop.width * imageSize.width
    val cropH = crop.height * imageSize.height
    val scale = min(area.width / cropW, area.height / cropH)
    val size = Size(cropW * scale, cropH * scale)
    return Rect(
        Offset(area.center.x - size.width / 2, area.center.y - size.height / 2),
        size,
    )
}

/** Where the image is, for the frame to show [crop]. */
internal fun imageRectFor(crop: CropRect, frame: Rect): Rect {
    val w = frame.width / crop.width
    val h = frame.height / crop.height
    val left = frame.left - crop.left * w
    val top = frame.top - crop.top * h
    return Rect(left, top, left + w, top + h)
}

/** The crop the frame shows of the image at [image]. */
internal fun cropFor(frame: Rect, image: Rect) = CropRect(
    (frame.left - image.left) / image.width,
    (frame.top - image.top) / image.height,
    (frame.right - image.left) / image.width,
    (frame.bottom - image.top) / image.height,
)

/** The frame showing [crop] of the image at [image]. */
internal fun frameFor(crop: CropRect, image: Rect) = Rect(
    image.left + crop.left * image.width,
    image.top + crop.top * image.height,
    image.left + crop.right * image.width,
    image.top + crop.bottom * image.height,
)

/**
 * Zooms the image under a still frame by [zoom] about [centroid], then moves it by [pan]
 * (both on screen). The image keeps covering the frame, and the crop stays at least
 * [minWidth] by [minHeight] of the image, which limits zooming in.
 */
internal fun CropRect.transformedUnder(
    frame: Rect,
    zoom: Float,
    centroid: Offset,
    pan: Offset,
    minWidth: Float,
    minHeight: Float,
): CropRect {
    val image = imageRectFor(this, frame)
    // Zooming in shrinks the crop: keep it at least the minimum, and at most the whole image.
    val maxZoom = min(width / minWidth, height / minHeight).coerceAtLeast(1f)
    val minZoom = max(width, height)
    val z = zoom.coerceIn(min(minZoom, 1f), max(maxZoom, 1f))

    // The image point under the centroid stays under it.
    val fx = (centroid.x - image.left) / image.width
    val fy = (centroid.y - image.top) / image.height
    val w = image.width * z
    val h = image.height * z
    val left = centroid.x - fx * w + pan.x
    val top = centroid.y - fy * h + pan.y
    val zoomed = cropFor(frame, Rect(left, top, left + w, top + h))
    return zoomed.keptInside()
}

/** Moved back inside the image if it went past an edge; shrunk if it is larger. */
internal fun CropRect.keptInside(): CropRect {
    val w = min(width, 1f)
    val h = min(height, 1f)
    val l = left.coerceIn(0f, 1f - w)
    val t = top.coerceIn(0f, 1f - h)
    return CropRect(l, t, l + w, t + h)
}

/**
 * What a handle may reach while the image stays put: the image, within the visible [area].
 * In image fractions.
 */
internal fun reachableBounds(image: Rect, area: Rect): CropRect {
    val visible = area.intersect(image)
    return CropRect(
        ((visible.left - image.left) / image.width).coerceIn(0f, 1f),
        ((visible.top - image.top) / image.height).coerceIn(0f, 1f),
        ((visible.right - image.left) / image.width).coerceIn(0f, 1f),
        ((visible.bottom - image.top) / image.height).coerceIn(0f, 1f),
    )
}

/** Linear blend from [start] to [stop]. */
internal fun lerp(start: Rect, stop: Rect, fraction: Float) = Rect(
    start.left + (stop.left - start.left) * fraction,
    start.top + (stop.top - start.top) * fraction,
    start.right + (stop.right - start.right) * fraction,
    start.bottom + (stop.bottom - start.bottom) * fraction,
)

/**
 * The handle of [frame] at [point], within [slop] of it: corners first, then edges, which
 * do not resize while the ratio is [locked].
 */
internal fun hitHandle(point: Offset, frame: Rect, slop: Float, locked: Boolean): CropHandle? {
    val nearLeft = abs(point.x - frame.left) <= slop
    val nearRight = abs(point.x - frame.right) <= slop
    val nearTop = abs(point.y - frame.top) <= slop
    val nearBottom = abs(point.y - frame.bottom) <= slop
    val withinX = point.x in (frame.left - slop)..(frame.right + slop)
    val withinY = point.y in (frame.top - slop)..(frame.bottom + slop)

    val corner = when {
        nearLeft && nearTop -> CropHandle.TopLeft
        nearRight && nearTop -> CropHandle.TopRight
        nearRight && nearBottom -> CropHandle.BottomRight
        nearLeft && nearBottom -> CropHandle.BottomLeft
        else -> null
    }
    if (corner != null || locked) return corner
    return when {
        nearLeft && withinY -> CropHandle.Left
        nearRight && withinY -> CropHandle.Right
        nearTop && withinX -> CropHandle.Top
        nearBottom && withinX -> CropHandle.Bottom
        else -> null
    }
}
