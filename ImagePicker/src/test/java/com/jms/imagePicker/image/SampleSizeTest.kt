package com.jms.imagePicker.image

import org.junit.Assert.assertEquals
import org.junit.Test

class SampleSizeTest {

    @Test
    fun `keeps the longer side at least the requested size`() {
        // 4000 / 4 = 1000 >= 1000, 4000 / 8 = 500 < 1000
        assertEquals(4, MediaBitmapLoader.sampleSize(4000, 3000, 1000))
    }

    @Test
    fun `small images are not subsampled`() {
        assertEquals(1, MediaBitmapLoader.sampleSize(800, 600, 1000))
    }

    @Test
    fun `unknown sizes decode at full size`() {
        assertEquals(1, MediaBitmapLoader.sampleSize(0, 0, 1000))
    }
}
