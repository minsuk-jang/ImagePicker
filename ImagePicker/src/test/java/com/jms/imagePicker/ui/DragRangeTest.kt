package com.jms.imagePicker.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DragRangeTest {

    @Test
    fun `forward drag includes the item under the finger`() {
        assertEquals(listOf(0, 1, 2), dragRange(start = 0, end = 2, size = 10))
    }

    @Test
    fun `backward drag is in the order the finger passed`() {
        assertEquals(listOf(5, 4, 3), dragRange(start = 5, end = 3, size = 10))
    }

    @Test
    fun `range is clamped to the list`() {
        assertEquals(listOf(8, 9), dragRange(start = 8, end = 12, size = 10))
        assertNull(dragRange(start = 10, end = 12, size = 10))
    }
}
