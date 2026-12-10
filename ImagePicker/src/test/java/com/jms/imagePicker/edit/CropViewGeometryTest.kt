package com.jms.imagePicker.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropViewGeometryTest {
    private val area = Rect(0f, 0f, 1000f, 1000f)
    private val image = Size(2000f, 1000f)

    private fun assertRect(expected: CropRect, actual: CropRect, delta: Float = 1e-4f) {
        listOf(
            expected.left to actual.left, expected.top to actual.top,
            expected.right to actual.right, expected.bottom to actual.bottom,
        ).forEach { (e, a) -> assertEquals("$expected vs $actual", e, a, delta) }
    }

    @Test
    fun `resting frame has the crop's shape, fitted and centered`() {
        // The left half of a 2:1 image is square.
        val frame = restingFrame(CropRect(0f, 0f, 0.5f, 1f), image, area)
        assertEquals(Rect(0f, 0f, 1000f, 1000f), frame)

        // The whole 2:1 image is wide: full width, centered vertically.
        assertEquals(Rect(0f, 250f, 1000f, 750f), restingFrame(CropRect.Full, image, area))
    }

    @Test
    fun `crop, frame and image round trip`() {
        val crop = CropRect(0.2f, 0.1f, 0.6f, 0.7f)
        val frame = restingFrame(crop, image, area)
        val placed = imageRectFor(crop, frame)
        assertRect(crop, cropFor(frame, placed))
        assertEquals(frame.left, frameFor(crop, placed).left, 1e-3f)
        assertEquals(frame.bottom, frameFor(crop, placed).bottom, 1e-3f)
    }

    @Test
    fun `zooming in about the center halves the crop around its center`() {
        val crop = CropRect(0.25f, 0.25f, 0.75f, 0.75f)
        val frame = Rect(0f, 0f, 1000f, 1000f)
        val zoomed = crop.transformedUnder(frame, 2f, frame.center, Offset.Zero, 0.01f, 0.01f)
        assertRect(CropRect(0.375f, 0.375f, 0.625f, 0.625f), zoomed)
    }

    @Test
    fun `zooming out stops at the whole image and stays inside it`() {
        val crop = CropRect(0.6f, 0.6f, 0.9f, 0.9f)
        val frame = Rect(0f, 0f, 1000f, 1000f)
        val zoomed = crop.transformedUnder(frame, 0.1f, frame.center, Offset.Zero, 0.01f, 0.01f)
        assertRect(CropRect.Full, zoomed)
    }

    @Test
    fun `zooming in stops at the minimum size`() {
        val crop = CropRect(0f, 0f, 1f, 1f)
        val frame = Rect(0f, 0f, 1000f, 1000f)
        val zoomed = crop.transformedUnder(frame, 100f, frame.center, Offset.Zero, 0.1f, 0.2f)
        assertEquals(0.2f, zoomed.height, 1e-4f)
        assertTrue(zoomed.width >= 0.1f)
    }

    @Test
    fun `dragging the image right shows more of its left`() {
        val crop = CropRect(0.5f, 0f, 1f, 1f)
        val frame = Rect(0f, 0f, 500f, 1000f) // image is 1000 wide on screen
        val panned = crop.transformedUnder(frame, 1f, frame.center, Offset(100f, 0f), 0.01f, 0.01f)
        assertRect(CropRect(0.4f, 0f, 0.9f, 1f), panned)
        // Past the edge it stops.
        val far = crop.transformedUnder(frame, 1f, frame.center, Offset(-900f, 0f), 0.01f, 0.01f)
        assertRect(CropRect(0.5f, 0f, 1f, 1f), far)
    }

    @Test
    fun `reachable bounds are the visible part of the image`() {
        // The image hangs off the area on the left by a quarter.
        val placed = Rect(-500f, 0f, 1500f, 1000f)
        assertRect(CropRect(0.25f, 0f, 0.75f, 1f), reachableBounds(placed, area))
    }

    @Test
    fun `resize respects narrower limits`() {
        val bounds = CropBounds(0.1f, 0.1f, null, limits = CropRect(0.25f, 0f, 0.75f, 1f))
        val resized = CropRect(0.3f, 0.2f, 0.7f, 0.8f).resized(CropHandle.Left, -0.5f, 0f, bounds)
        assertEquals(0.25f, resized.left, 1e-5f)
    }

    @Test
    fun `blending both rects alike keeps the crop`() {
        val crop = CropRect(0.2f, 0.1f, 0.6f, 0.7f)
        val startFrame = Rect(100f, 100f, 300f, 400f)
        val startImage = imageRectFor(crop, startFrame)
        val endFrame = restingFrame(crop, image, area)
        val endImage = imageRectFor(crop, endFrame)
        for (t in listOf(0.25f, 0.5f, 0.9f)) {
            val img = lerp(startImage, endImage, t)
            assertRect(crop, cropFor(frameFor(crop, img), img))
            assertRect(crop, cropFor(lerp(startFrame, endFrame, t), img), 1e-3f)
        }
    }
}

class ClampZoomOffsetTest {
    @Test
    fun `a wide picture in a tall page cannot pan vertically until it outgrows the page`() {
        // Page 1000x2000, picture 2:1 is fitted to 1000x500.
        val at2x = com.jms.imagePicker.ui.preview.clampZoomOffset(Offset(900f, 900f), 2f, 1000f, 2000f, 2f)
        assertEquals(500f, at2x.x, 1e-3f)   // (2000 - 1000) / 2
        assertEquals(0f, at2x.y, 1e-3f)     // 1000 tall at 2x: still inside the 2000 page

        val at5x = com.jms.imagePicker.ui.preview.clampZoomOffset(Offset(0f, 900f), 5f, 1000f, 2000f, 2f)
        assertEquals(250f, at5x.y, 1e-3f)   // (2500 - 2000) / 2
    }

    @Test
    fun `unknown aspect clamps to the page`() {
        val clamped = com.jms.imagePicker.ui.preview.clampZoomOffset(Offset(900f, -900f), 2f, 1000f, 2000f, null)
        assertEquals(Offset(500f, -900f), clamped)
    }
}
