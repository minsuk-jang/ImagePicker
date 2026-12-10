package com.jms.imagePicker.ui.edit

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import com.jms.imagePicker.edit.imageRectFor
import com.jms.imagePicker.edit.lerp
import com.jms.imagePicker.edit.reachableBounds
import com.jms.imagePicker.edit.resized
import com.jms.imagePicker.edit.restingFrame
import com.jms.imagePicker.edit.transformedUnder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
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

    /** The frame and the image on screen for [c]. */
    fun layout(c: CropRect, size: Size): Pair<Rect, Rect> {
        val pinned = pinnedImage
        if (pinned != null) return frameFor(c, pinned) to pinned
        val frame = restingFrame(c, imageSize, area(size))
        return frame to imageRectFor(c, frame)
    }

    // A crop no smaller than this many pixels of the shown image: a limit on zooming in.
    val minCropPx = 64f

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

                var c = currentCrop
                val (frame, placed) = layout(c, viewSize)
                val handle = hitHandle(down.position, frame, touchSlop, locked = currentRatio != null)

                if (handle != null) {
                    // Resize the frame over a still image.
                    pinnedImage = placed
                    val bounds = CropBounds(
                        minWidth = min(1f, minFramePx / placed.width),
                        minHeight = min(1f, minFramePx / placed.height),
                        ratio = currentRatio,
                        limits = reachableBounds(placed, area(viewSize)),
                    )
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            change.consume()
                            c = c.resized(handle, delta.x / placed.width, delta.y / placed.height, bounds)
                            currentOnCropChange(c)
                        }
                    } while (change.pressed)
                    interacting = false

                    // Grow the frame and the image back together: the crop stays as it is.
                    val rest = restingFrame(c, imageSize, area(viewSize))
                    val end = imageRectFor(c, rest)
                    settle = scope.launch {
                        try {
                            animate(0f, 1f, animationSpec = tween(SETTLE_MS)) { value, _ ->
                                pinnedImage = lerp(placed, end, value)
                            }
                        } finally {
                            pinnedImage = null
                        }
                    }
                } else {
                    // Zoom and move the image under the still frame.
                    do {
                        val event = awaitPointerEvent()
                        val centroid = event.calculateCentroid(useCurrent = true)
                        if (centroid.isSpecified) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                val rest = restingFrame(c, imageSize, area(viewSize))
                                c = c.transformedUnder(
                                    frame = rest,
                                    zoom = zoom,
                                    centroid = centroid,
                                    pan = pan,
                                    minWidth = min(1f, minCropPx / imageSize.width),
                                    minHeight = min(1f, minCropPx / imageSize.height),
                                )
                                currentOnCropChange(c)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    interacting = false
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

private const val SETTLE_MS = 250
private const val GRID_FADE_MS = 150

/** The handle at [point]: corners first, then edges (not while the ratio is locked). */
private fun hitHandle(point: Offset, frame: Rect, slop: Float, locked: Boolean): CropHandle? {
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

/**
 * The frame: a thin border, thick corner brackets just outside it so the corners stand apart
 * from the border, short bars at the middle of each edge when edges resize ([edgeHandles]),
 * and the thirds grid at [gridAlpha].
 */
private fun DrawScope.drawCropFrame(frame: Rect, gridAlpha: Float, edgeHandles: Boolean) {
    // Dim everything outside the frame.
    val outside = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addRect(frame)
    }
    drawPath(outside, Color.Black.copy(alpha = 0.6f))

    if (gridAlpha > 0f) {
        val gridColor = Color.White.copy(alpha = 0.45f * gridAlpha)
        val line = 1.dp.toPx()
        for (i in 1..2) {
            val x = frame.left + frame.width * i / 3
            val y = frame.top + frame.height * i / 3
            drawLine(gridColor, Offset(x, frame.top), Offset(x, frame.bottom), line)
            drawLine(gridColor, Offset(frame.left, y), Offset(frame.right, y), line)
        }
    }

    val border = 1.dp.toPx()
    drawRect(Color.White.copy(alpha = 0.8f), frame.topLeft, frame.size, style = Stroke(border))

    val thick = 4.dp.toPx()
    val shadow = Stroke(thick + 2.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val stroke = Stroke(thick, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val shadowColor = Color.Black.copy(alpha = 0.3f)
    // Centered half a stroke outside the border: the brackets wrap the corners, not cover them.
    val out = thick / 2 + border / 2
    val bracket = min(24.dp.toPx(), min(frame.width, frame.height) / 2)

    val corners = Path().apply {
        listOf(
            Triple(frame.topLeft, -1f, -1f),
            Triple(frame.topRight, 1f, -1f),
            Triple(frame.bottomRight, 1f, 1f),
            Triple(frame.bottomLeft, -1f, 1f),
        ).forEach { (corner, sx, sy) ->
            val x = corner.x + sx * out
            val y = corner.y + sy * out
            moveTo(x - sx * (bracket + out), y)
            lineTo(x, y)
            lineTo(x, y - sy * (bracket + out))
        }
    }
    drawPath(corners, shadowColor, style = shadow)
    drawPath(corners, Color.White, style = stroke)

    if (edgeHandles) {
        val half = min(10.dp.toPx(), min(frame.width, frame.height) / 6)
        val bars = Path().apply {
            val cx = frame.center.x
            val cy = frame.center.y
            moveTo(cx - half, frame.top - out); lineTo(cx + half, frame.top - out)
            moveTo(cx - half, frame.bottom + out); lineTo(cx + half, frame.bottom + out)
            moveTo(frame.left - out, cy - half); lineTo(frame.left - out, cy + half)
            moveTo(frame.right + out, cy - half); lineTo(frame.right + out, cy + half)
        }
        drawPath(bars, shadowColor, style = shadow)
        drawPath(bars, Color.White, style = stroke)
    }
}
