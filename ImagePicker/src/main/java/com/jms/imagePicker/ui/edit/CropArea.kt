package com.jms.imagePicker.ui.edit

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jms.imagePicker.edit.CropBounds
import com.jms.imagePicker.edit.CropHandle
import com.jms.imagePicker.edit.CropRect
import com.jms.imagePicker.edit.frameFor
import com.jms.imagePicker.edit.hitHandle
import com.jms.imagePicker.edit.imageRectFor
import com.jms.imagePicker.edit.lerp
import com.jms.imagePicker.edit.reachableBounds
import com.jms.imagePicker.edit.resized
import com.jms.imagePicker.edit.restingFrame
import com.jms.imagePicker.edit.transformedUnder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The image under a crop frame.
 *
 * - Pinch to zoom the image, drag to move it: the frame stays, so what it covers changes.
 * - Drag a corner or an edge to resize the frame (only corners while the ratio is locked).
 *   When let go, the frame and the image grow back together to fill the area.
 *
 * [ratio] is the crop's locked width over height in image fractions, or null.
 */
@Composable
internal fun CropArea(
    bitmap: Bitmap,
    crop: CropRect,
    ratio: Float?,
    onCropChange: (CropRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val padding = with(density) { 24.dp.toPx() }
    val touchSlop = with(density) { 28.dp.toPx() }
    val minFramePx = with(density) { 48.dp.toPx() }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val imageSize = remember(bitmap) { Size(bitmap.width.toFloat(), bitmap.height.toFloat()) }
    // A crop no smaller than this many pixels of the shown image: a limit on zooming in.
    val minCropWidth = min(1f, MIN_CROP_PX / imageSize.width)
    val minCropHeight = min(1f, MIN_CROP_PX / imageSize.height)
    val scope = rememberCoroutineScope()

    // While a handle is dragged, and while the frame settles after it, the image is placed here
    // instead of around the resting frame.
    var pinnedImage by remember(bitmap) { mutableStateOf<Rect?>(null) }
    var settle by remember { mutableStateOf<Job?>(null) }
    // The thirds grid shows only while the user moves something, as a guide.
    var interacting by remember { mutableStateOf(false) }
    val gridAlpha by animateFloatAsState(
        targetValue = if (interacting) 1f else 0f,
        animationSpec = tween(GRID_FADE_MS),
        label = "cropGrid",
    )

    val currentCrop by rememberUpdatedState(crop)
    val currentRatio by rememberUpdatedState(ratio)
    val currentOnCropChange by rememberUpdatedState(onCropChange)

    fun area(size: Size) = Rect(padding, padding, size.width - padding, size.height - padding)

    fun restingFrame(c: CropRect, size: Size) = restingFrame(c, imageSize, area(size))

    /** The frame and the image on screen for [c]. */
    fun layout(c: CropRect, size: Size): Pair<Rect, Rect> {
        val pinned = pinnedImage
        if (pinned != null) return frameFor(c, pinned) to pinned
        val frame = restingFrame(c, size)
        return frame to imageRectFor(c, frame)
    }

    Canvas(
        modifier = modifier.pointerInput(bitmap) {
            // A gesture cut short (the image changed) must not leave the grid showing.
            try {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    interacting = true
                    val viewSize = Size(size.width.toFloat(), size.height.toFloat())
                    // Finish a settle at once: the gesture starts from where things will rest.
                    settle?.cancel()
                    pinnedImage = null

                    val start = currentCrop
                    val (frame, placed) = layout(start, viewSize)
                    val handle = hitHandle(down.position, frame, touchSlop, locked = currentRatio != null)

                    if (handle == null) {
                        transformImage(
                            start = start,
                            frameOf = { restingFrame(it, viewSize) },
                            minWidth = minCropWidth,
                            minHeight = minCropHeight,
                            onCropChange = currentOnCropChange,
                        )
                        interacting = false
                        return@awaitEachGesture
                    }

                    pinnedImage = placed
                    val bounds = CropBounds(
                        minWidth = min(1f, minFramePx / placed.width),
                        minHeight = min(1f, minFramePx / placed.height),
                        ratio = currentRatio,
                        limits = reachableBounds(placed, area(viewSize)),
                    )
                    val end = resizeFrame(down.id, handle, start, placed, bounds, currentOnCropChange)
                    interacting = false

                    // Grow the frame and the image back together: the crop stays as it is.
                    val restingImage = imageRectFor(end, restingFrame(end, viewSize))
                    settle = scope.launch {
                        try {
                            animate(0f, 1f, animationSpec = tween(SETTLE_MS)) { value, _ ->
                                pinnedImage = lerp(placed, restingImage, value)
                            }
                        } finally {
                            pinnedImage = null
                        }
                    }
                }
            } finally {
                interacting = false
            }
        }
    ) {
        val (frame, placed) = layout(crop, size)
        clipRect {
            drawImage(
                image = image,
                dstOffset = IntOffset(placed.left.roundToInt(), placed.top.roundToInt()),
                dstSize = IntSize(placed.width.roundToInt(), placed.height.roundToInt()),
                filterQuality = FilterQuality.High,
            )
        }
        drawCropFrame(frame, gridAlpha = gridAlpha, edgeHandles = ratio == null)
    }
}

/**
 * Resizes the frame by [handle] with the pointer [pointer] over the still image [placed],
 * until that pointer goes up. Returns the last crop.
 */
private suspend fun AwaitPointerEventScope.resizeFrame(
    pointer: PointerId,
    handle: CropHandle,
    start: CropRect,
    placed: Rect,
    bounds: CropBounds,
    onCropChange: (CropRect) -> Unit,
): CropRect {
    var crop = start
    do {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointer } ?: break
        val delta = change.positionChange()
        if (delta != Offset.Zero) {
            change.consume()
            crop = crop.resized(handle, delta.x / placed.width, delta.y / placed.height, bounds)
            onCropChange(crop)
        }
    } while (change.pressed)
    return crop
}

/**
 * Zooms and moves the image under the still frame, which [frameOf] places for a crop, until
 * every pointer goes up. The crop is kept at least [minWidth] by [minHeight].
 */
private suspend fun AwaitPointerEventScope.transformImage(
    start: CropRect,
    frameOf: (CropRect) -> Rect,
    minWidth: Float,
    minHeight: Float,
    onCropChange: (CropRect) -> Unit,
) {
    var crop = start
    do {
        val event = awaitPointerEvent()
        val centroid = event.calculateCentroid(useCurrent = true)
        if (!centroid.isSpecified) continue
        val zoom = event.calculateZoom()
        val pan = event.calculatePan()
        if (zoom == 1f && pan == Offset.Zero) continue

        crop = crop.transformedUnder(frameOf(crop), zoom, centroid, pan, minWidth, minHeight)
        onCropChange(crop)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}

private const val SETTLE_MS = 250
private const val GRID_FADE_MS = 150
private const val MIN_CROP_PX = 64f
