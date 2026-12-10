package com.jms.imagePicker.ui.preview

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch

/** Zoom and pan of one preview page. Offsets are from the page's center. */
@Stable
internal class ZoomState(
    private val maxScale: Float = 5f,
    private val doubleTapScale: Float = 2.5f,
) {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var size = IntSize.Zero

    /**
     * Width over height of what is drawn fitted in the page, if known. Panning then stops at the
     * picture's edges rather than the page's, so no letterbox comes into view.
     */
    var contentAspect: Float? = null

    val isZoomed: Boolean get() = scale > 1f

    /** Zooms by [zoom] about [centroid] (in page coordinates), then moves by [pan]. */
    fun transform(zoom: Float, pan: Offset, centroid: Offset) {
        val newScale = (scale * zoom).coerceIn(1f, maxScale)
        val point = centroid - center
        // Keep the content under the fingers where it is: point = content * scale + offset.
        val newOffset = point - (point - offset) * (newScale / scale) + pan
        scale = newScale
        offset = clamp(newOffset, newScale)
    }

    /** Zooms in about [tap] when not zoomed, and back out when zoomed. */
    suspend fun toggle(tap: Offset) {
        val fromScale = scale
        val fromOffset = offset
        val toScale = if (isZoomed) 1f else doubleTapScale
        val point = tap - center
        val toOffset = if (toScale == 1f) Offset.Zero else clamp(point - point * toScale, toScale)
        animate(0f, 1f) { fraction, _ ->
            scale = fromScale + (toScale - fromScale) * fraction
            offset = fromOffset + (toOffset - fromOffset) * fraction
        }
    }

    private val center get() = Offset(size.width / 2f, size.height / 2f)

    private fun clamp(offset: Offset, scale: Float): Offset =
        clampZoomOffset(offset, scale, size.width.toFloat(), size.height.toFloat(), contentAspect)
}

@Composable
internal fun rememberZoomState(): ZoomState = remember { ZoomState() }

/**
 * Pinch to zoom, drag to pan while zoomed, double tap to zoom in or out.
 *
 * One finger is left to the parent while not zoomed, so a pager around it still swipes.
 */
internal fun Modifier.zoomable(state: ZoomState, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    return this
        .onSizeChanged { state.size = it }
        .pointerInput(state) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.count { it.pressed }
                    // The last event, as the fingers lift, has no centroid: nothing to apply.
                    val centroid = event.calculateCentroid(useCurrent = true)
                    if ((pressed > 1 || state.isZoomed) && centroid.isSpecified) {
                        state.transform(
                            zoom = event.calculateZoom(),
                            pan = event.calculatePan(),
                            centroid = centroid,
                        )
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
        .zoomDoubleTap(state)
        .graphicsLayer {
            scaleX = state.scale
            scaleY = state.scale
            translationX = state.offset.x
            translationY = state.offset.y
        }
}

private fun Modifier.zoomDoubleTap(state: ZoomState): Modifier = this.then(
    Modifier.pointerInput(state) {
        kotlinx.coroutines.coroutineScope {
            detectTapGestures(onDoubleTap = { tap -> launch { state.toggle(tap) } })
        }
    }
)

/**
 * The pan [offset] limited so the zoomed picture keeps covering the page where it is larger
 * than the page, and stays centered where it is not. The picture is fitted in the page at
 * [contentAspect] (width over height), or fills it when that is unknown.
 */
internal fun clampZoomOffset(
    offset: Offset,
    scale: Float,
    pageWidth: Float,
    pageHeight: Float,
    contentAspect: Float?,
): Offset {
    var contentW = pageWidth
    var contentH = pageHeight
    if (contentAspect != null && pageWidth > 0f && pageHeight > 0f) {
        if (pageWidth / pageHeight > contentAspect) contentW = pageHeight * contentAspect
        else contentH = pageWidth / contentAspect
    }
    val maxX = ((contentW * scale - pageWidth) / 2f).coerceAtLeast(0f)
    val maxY = ((contentH * scale - pageHeight) / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}
