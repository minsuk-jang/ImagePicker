package com.jms.imagePicker.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditGeometryTest {
    private val all = listOf(false, true).flatMap { f -> listOf(0, 90, 180, 270).map { Orientation(f, it) } }

    private fun assertRect(expected: CropRect, actual: CropRect) {
        listOf(
            expected.left to actual.left, expected.top to actual.top,
            expected.right to actual.right, expected.bottom to actual.bottom,
        ).forEach { (e, a) -> assertEquals("$expected vs $actual", e, a, 1e-4f) }
    }

    @Test
    fun `quarter turn clockwise moves top left to top right`() {
        assertEquals(1f to 0f, Orientation(rotation = 90).map(0f, 0f))
        assertEquals(1f to 1f, Orientation(rotation = 90).map(1f, 0f))
    }

    @Test
    fun `then composes like applying one after the other`() {
        val point = 0.2f to 0.7f
        for (a in all) for (b in all) {
            val (x1, y1) = a.map(point.first, point.second)
            val stepwise = b.map(x1, y1)
            val composed = a.then(b).map(point.first, point.second)
            assertEquals("$a then $b", stepwise.first, composed.first, 1e-5f)
            assertEquals("$a then $b", stepwise.second, composed.second, 1e-5f)
        }
    }

    @Test
    fun `inverse undoes every orientation`() {
        for (o in all) assertEquals(Orientation.Identity, o.then(o.inverse()))
    }

    @Test
    fun `exif orientations match their meaning`() {
        // 6: the stored image must turn 90 degrees clockwise to be upright.
        assertEquals(Orientation(rotation = 90), Orientation.fromExif(6))
        // 5 is a transpose: (x, y) -> (y, x).
        val (tx, ty) = Orientation.fromExif(5).map(0.2f, 0.7f)
        assertEquals(0.7f, tx, 1e-5f)
        assertEquals(0.2f, ty, 1e-5f)
        // 7 is the other diagonal: (x, y) -> (1 - y, 1 - x).
        val (x, y) = Orientation.fromExif(7).map(0.2f, 0.7f)
        assertEquals(0.3f, x, 1e-5f)
        assertEquals(0.8f, y, 1e-5f)
    }

    @Test
    fun `rotating keeps the same part of the image`() {
        val edit = MediaEdit(crop = CropRect(0.1f, 0.2f, 0.5f, 0.6f), aspectRatio = AspectRatio(4, 3))
        val turned = edit.rotated(clockwise = true)

        assertEquals(90, turned.rotation)
        assertRect(CropRect(0.4f, 0.1f, 0.8f, 0.5f), turned.crop)
        assertEquals(AspectRatio(3, 4), turned.aspectRatio)
        // Four turns come back to the start.
        val back = (1..3).fold(turned) { e, _ -> e.rotated(clockwise = true) }
        assertEquals(0, back.rotation)
        assertRect(edit.crop, back.crop)
    }

    @Test
    fun `flipping twice is a no-op, also when rotated`() {
        val edit = MediaEdit(rotation = 90, crop = CropRect(0.1f, 0.2f, 0.5f, 0.6f))
        val once = edit.flipped()
        assertRect(CropRect(0.5f, 0.2f, 0.9f, 0.6f), once.crop)
        val twice = once.flipped()
        assertEquals(edit.rotation, twice.rotation)
        assertEquals(edit.flipHorizontal, twice.flipHorizontal)
        assertRect(edit.crop, twice.crop)
    }

    @Test
    fun `displayed crop maps back to the source`() {
        // The displayed image is the source turned 90 degrees clockwise. Its left half is the
        // source's bottom half.
        val toDisplay = Orientation(rotation = 90)
        val source = toDisplay.inverse().map(CropRect(0f, 0f, 0.5f, 1f))
        assertRect(CropRect(0f, 0.5f, 1f, 1f), source)
    }

    @Test
    fun `free resize stays inside the image and above the minimum`() {
        val bounds = CropBounds(minWidth = 0.1f, minHeight = 0.1f, ratio = null)
        val rect = CropRect(0.2f, 0.2f, 0.8f, 0.8f)

        assertRect(CropRect(0f, 0.2f, 0.8f, 0.8f), rect.resized(CropHandle.Left, -0.5f, 0f, bounds))
        assertRect(CropRect(0.2f, 0.2f, 0.3f, 0.8f), rect.resized(CropHandle.Right, -0.9f, 0f, bounds))
    }

    @Test
    fun `locked resize keeps the ratio and the opposite corner`() {
        val bounds = CropBounds(minWidth = 0.1f, minHeight = 0.1f, ratio = 2f)
        val rect = CropRect(0.2f, 0.2f, 0.6f, 0.4f)
        val resized = rect.resized(CropHandle.BottomRight, 0.2f, 0f, bounds)

        assertEquals(0.2f, resized.left, 1e-5f)
        assertEquals(0.2f, resized.top, 1e-5f)
        assertEquals(2f, resized.width / resized.height, 1e-4f)
        assertTrue(resized.right <= 1f && resized.bottom <= 1f)
        // Edges do nothing while locked.
        assertEquals(rect, rect.resized(CropHandle.Right, 0.1f, 0f, bounds))
    }

    @Test
    fun `locked resize is limited by the nearest image edge`() {
        val bounds = CropBounds(minWidth = 0.1f, minHeight = 0.1f, ratio = 1f)
        val resized = CropRect(0.5f, 0.8f, 0.6f, 0.9f).resized(CropHandle.BottomRight, 0.4f, 0.4f, bounds)
        assertRect(CropRect(0.5f, 0.8f, 0.7f, 1f), resized)
    }

    @Test
    fun `fit ratio centers the largest rectangle`() {
        assertRect(CropRect(0.25f, 0f, 0.75f, 1f), CropRect.Full.fitRatio(0.5f))
    }

    @Test
    fun `move stays inside the image`() {
        assertRect(CropRect(0.6f, 0f, 1f, 0.4f), CropRect(0.1f, 0.1f, 0.5f, 0.5f).moved(0.9f, -0.5f))
    }
}

class ExactSizeTest {
    @Test
    fun `square ratio trims the longer side`() {
        assertEquals(1081 to 1081, exactSize(1082, 1081, 1f))
        assertEquals(1081 to 1081, exactSize(1081, 1082, 1f))
    }

    @Test
    fun `exact sizes are kept`() {
        assertEquals(1600 to 1200, exactSize(1600, 1200, 4f / 3))
    }
}

class StartingEditTest {
    @Test
    fun `free start is the untouched image`() {
        assertEquals(MediaEdit(), startingEdit(AspectRatio.Free, 1.5f))
    }

    @Test
    fun `initial ratio crops the whole image, centered`() {
        // A 2:1 image cropped square keeps its middle half.
        val edit = startingEdit(AspectRatio.Square, 2f)
        assertEquals(AspectRatio.Square, edit.aspectRatio)
        assertEquals(CropRect(0.25f, 0f, 0.75f, 1f), edit.crop)
    }

    @Test
    fun `freeing the ratio keeps the crop and the rest of the edit`() {
        val locked = MediaEdit(rotation = 90, aspectRatio = AspectRatio.Square, crop = CropRect(0.1f, 0.2f, 0.5f, 0.6f))
        assertEquals(locked.copy(aspectRatio = AspectRatio.Free), locked.withAspectRatio(AspectRatio.Free, 2f))
    }

    @Test
    fun `an edit survives saving`() {
        val edit = MediaEdit(270, true, CropRect(0.1f, 0.2f, 0.7f, 0.9f), AspectRatio(4, 3))
        assertEquals(edit, com.jms.imagePicker.ui.state.restoreEdit(com.jms.imagePicker.ui.state.saveEdit(edit)))
    }
}

class HitHandleTest {
    private val frame = androidx.compose.ui.geometry.Rect(100f, 100f, 500f, 400f)
    private fun hit(x: Float, y: Float, locked: Boolean = false) =
        hitHandle(androidx.compose.ui.geometry.Offset(x, y), frame, slop = 20f, locked = locked)

    @Test
    fun `corners win over edges`() {
        assertEquals(CropHandle.TopLeft, hit(110f, 95f))
        assertEquals(CropHandle.BottomRight, hit(505f, 390f))
    }

    @Test
    fun `edges resize only while the ratio is free`() {
        assertEquals(CropHandle.Left, hit(95f, 250f))
        assertEquals(CropHandle.Bottom, hit(300f, 410f))
        assertEquals(null, hit(95f, 250f, locked = true))
    }

    @Test
    fun `the inside and far outside hit nothing`() {
        assertEquals(null, hit(300f, 250f))
        assertEquals(null, hit(50f, 250f))
    }
}
