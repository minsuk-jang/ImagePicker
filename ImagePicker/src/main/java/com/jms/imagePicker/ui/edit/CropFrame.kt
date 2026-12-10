package com.jms.imagePicker.ui.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * The crop frame over the image: everything outside it dimmed, a thin border, thick corner
 * brackets just outside the border so the corners stand apart from it, short bars at the
 * middle of each edge when edges resize ([edgeHandles]), and the thirds grid at [gridAlpha].
 */
internal fun DrawScope.drawCropFrame(frame: Rect, gridAlpha: Float, edgeHandles: Boolean) {
    drawDimOutside(frame)
    if (gridAlpha > 0f) drawThirds(frame, gridAlpha)

    val border = 1.dp.toPx()
    drawRect(BorderColor, frame.topLeft, frame.size, style = Stroke(border))

    val thick = 4.dp.toPx()
    // Centered half a stroke outside the border: the handles wrap the frame, not cover it.
    val out = thick / 2 + border / 2
    val shortSide = min(frame.width, frame.height)

    drawHandles(cornerBrackets(frame, out, min(24.dp.toPx(), shortSide / 2)), thick)
    if (edgeHandles) drawHandles(edgeBars(frame, out, min(10.dp.toPx(), shortSide / 6)), thick)
}

private fun DrawScope.drawDimOutside(frame: Rect) {
    val outside = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addRect(frame)
    }
    drawPath(outside, DimColor)
}

private fun DrawScope.drawThirds(frame: Rect, alpha: Float) {
    val color = GridColor.copy(alpha = GridColor.alpha * alpha)
    val line = 1.dp.toPx()
    for (i in 1..2) {
        val x = frame.left + frame.width * i / 3
        val y = frame.top + frame.height * i / 3
        drawLine(color, Offset(x, frame.top), Offset(x, frame.bottom), line)
        drawLine(color, Offset(frame.left, y), Offset(frame.right, y), line)
    }
}

/** Draws [handles] white, over a faint shadow so they show on bright images. */
private fun DrawScope.drawHandles(handles: Path, thick: Float) {
    val shadow = Stroke(thick + 2.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val stroke = Stroke(thick, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    drawPath(handles, ShadowColor, style = shadow)
    drawPath(handles, Color.White, style = stroke)
}

/** An L at each corner, [out] outside the frame, its arms [length] along the frame. */
private fun cornerBrackets(frame: Rect, out: Float, length: Float) = Path().apply {
    listOf(
        Triple(frame.topLeft, -1f, -1f),
        Triple(frame.topRight, 1f, -1f),
        Triple(frame.bottomRight, 1f, 1f),
        Triple(frame.bottomLeft, -1f, 1f),
    ).forEach { (corner, sx, sy) ->
        val x = corner.x + sx * out
        val y = corner.y + sy * out
        moveTo(x - sx * (length + out), y)
        lineTo(x, y)
        lineTo(x, y - sy * (length + out))
    }
}

/** A bar [half] each way from the middle of each edge, [out] outside the frame. */
private fun edgeBars(frame: Rect, out: Float, half: Float) = Path().apply {
    val cx = frame.center.x
    val cy = frame.center.y
    moveTo(cx - half, frame.top - out); lineTo(cx + half, frame.top - out)
    moveTo(cx - half, frame.bottom + out); lineTo(cx + half, frame.bottom + out)
    moveTo(frame.left - out, cy - half); lineTo(frame.left - out, cy + half)
    moveTo(frame.right + out, cy - half); lineTo(frame.right + out, cy + half)
}

private val DimColor = Color.Black.copy(alpha = 0.6f)
private val GridColor = Color.White.copy(alpha = 0.45f)
private val BorderColor = Color.White.copy(alpha = 0.8f)
private val ShadowColor = Color.Black.copy(alpha = 0.3f)
