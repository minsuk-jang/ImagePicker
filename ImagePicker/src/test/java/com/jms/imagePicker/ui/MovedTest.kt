package com.jms.imagePicker.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MovedTest {
    private val list = listOf("a", "b", "c", "d")

    @Test
    fun `moves forward`() {
        assertEquals(listOf("b", "c", "a", "d"), list.moved(from = 0, to = 2))
    }

    @Test
    fun `moves backward`() {
        assertEquals(listOf("d", "a", "b", "c"), list.moved(from = 3, to = 0))
    }

    @Test
    fun `out of range or same index leaves the list unchanged`() {
        assertSame(list, list.moved(from = -1, to = 2))
        assertSame(list, list.moved(from = 0, to = 4))
        assertSame(list, list.moved(from = 1, to = 1))
    }
}
