package com.jms.imagePicker.ui.edit

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jms.imagePicker.edit.CropBounds
import com.jms.imagePicker.edit.CropHandle
import com.jms.imagePicker.edit.CropRect
import com.jms.imagePicker.edit.moved
import com.jms.imagePicker.edit.resized
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The image with a crop frame over it. Drag a corner or an edge to resize the frame, or inside
 * it to move it. [ratio] is the crop's locked width over height in image fractions, or null.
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
    val minCropPx = with(density) { 48.dp.toPx() }
    val image = remember(bitmap) { bitmap.asImageBitmap() }

    val currentCrop by rememberUpdatedState(crop)
    val currentRatio by rememberUpdatedState(ratio)
    val currentOnCropChange by rememberUpdatedState(onCropChange)

    Canvas(
        modifier = modifier.pointerInput(bitmap) {
            var target: DragTarget? = null
            detectDragGestures(
                onDragStart = { position ->
                    val bounds = imageBounds(size.width.toFloat(), size.height.toFloat(), bitmap, padding)
                    target = hitTest(position, currentCrop.toPx(bounds), touchSlop, currentRatio != null)
                },
                onDragEnd = { target = null },
                onDragCancel = { target = null },
                onDrag = { change, drag ->
                    val hit = target ?: return@detectDragGestures
                    change.consume()
                    val bounds = imageBounds(size.width.toFloat(), size.height.toFloat(), bitmap, padding)
                    val dx = drag.x / bounds.width
                    val dy = drag.y / bounds.height
                    val next = when (hit) {
                        DragTarget.Move -> currentCrop.moved(dx, dy)
                        is DragTarget.Handle -> currentCrop.resized(
                            hit.handle, dx, dy,
                            CropBounds(
                                minWidth = min(1f, minCropPx / bounds.width),
                                minHeight = min(1f, minCropPx / bounds.height),
                                ratio = currentRatio,
                            )
                        )
                    }
                    currentOnCropChange(next)
                }
            )
        }
    ) {
        val bounds = imageBounds(size.width, size.height, bitmap, padding)
        drawImage(
            image = image,
            dstOffset = IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()),
            dstSize = IntSize(bounds.width.roundToInt(), bounds.height.roundToInt()),
            filterQuality = FilterQuality.High,
        )
        drawCropFrame(crop.toPx(bounds), bounds)
    }
}

private sealed interface DragTarget {
    data object Move : DragTarget
    data class Handle(val handle: CropHandle) : DragTarget
}

/** Where the image is drawn: fitted, centered, inside [padding]. */
private fun imageBounds(width: Float, height: Float, bitmap: Bitmap, padding: Float): Rect {
    val availableW = (width - padding * 2).coerceAtLeast(1f)
    val availableH = (height - padding * 2).coerceAtLeast(1f)
    val scale = min(availableW / bitmap.width, availableH / bitmap.height)
    val w = bitmap.width * scale
    val h = bitmap.height * scale
    return Rect(Offset((width - w) / 2, (height - h) / 2), Size(w, h))
}

private fun CropRect.toPx(bounds: Rect) = Rect(
    bounds.left + left * bounds.width,
    bounds.top + top * bounds.height,
    bounds.left + right * bounds.width,
    bounds.top + bottom * bounds.height,
)

/** Corners first, then edges (not while the ratio is locked), then the inside. */
private fun hitTest(point: Offset, crop: Rect, slop: Float, locked: Boolean): DragTarget? {
    val nearLeft = abs(point.x - crop.left) <= slop
    val nearRight = abs(point.x - crop.right) <= slop
    val nearTop = abs(point.y - crop.top) <= slop
    val nearBottom = abs(point.y - crop.bottom) <= slop
    val withinX = point.x in (crop.left - slop)..(crop.right + slop)
    val withinY = point.y in (crop.top - slop)..(crop.bottom + slop)

    val corner = when {
        nearLeft && nearTop -> CropHandle.TopLeft
        nearRight && nearTop -> CropHandle.TopRight
        nearRight && nearBottom -> CropHandle.BottomRight
        nearLeft && nearBottom -> CropHandle.BottomLeft
        else -> null
    }
    if (corner != null) return DragTarget.Handle(corner)

    if (!locked) {
        val edge = when {
            nearLeft && withinY -> CropHandle.Left
            nearRight && withinY -> CropHandle.Right
            nearTop && withinX -> CropHandle.Top
            nearBottom && withinX -> CropHandle.Bottom
            else -> null
        }
        if (edge != null) return DragTarget.Handle(edge)
    }
    return if (crop.contains(point)) DragTarget.Move else null
}

private fun DrawScope.drawCropFrame(crop: Rect, image: Rect) {
    // Dim the image outside the crop.
    val outside = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(image)
        addRect(crop)
    }
    drawPath(outside, Color.Black.copy(alpha = 0.6f))

    val line = 1.dp.toPx()
    val gridColor = Color.White.copy(alpha = 0.5f)
    for (i in 1..2) {
        val x = crop.left + crop.width * i / 3
        val y = crop.top + crop.height * i / 3
        drawLine(gridColor, Offset(x, crop.top), Offset(x, crop.bottom), line)
        drawLine(gridColor, Offset(crop.left, y), Offset(crop.right, y), line)
    }
    drawRect(Color.White, crop.topLeft, crop.size, style = Stroke(1.5.dp.toPx()))

    // Thick corner marks, drawn inside the frame.
    val length = min(20.dp.toPx(), min(crop.width, crop.height) / 2)
    val thick = 3.dp.toPx()
    val half = thick / 2
    listOf(
        Triple(crop.topLeft, 1f, 1f),
        Triple(crop.topRight, -1f, 1f),
        Triple(crop.bottomRight, -1f, -1f),
        Triple(crop.bottomLeft, 1f, -1f),
    ).forEach { (corner, sx, sy) ->
        val origin = Offset(corner.x + sx * half, corner.y + sy * half)
        drawLine(Color.White, origin, Offset(origin.x + sx * length, origin.y), thick)
        drawLine(Color.White, origin, Offset(origin.x, origin.y + sy * length), thick)
    }
}
