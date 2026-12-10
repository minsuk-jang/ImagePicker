package com.jms.imagePicker.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SeenKeysTest {
    private data class Item(val id: Long, val name: String)

    @Test
    fun `an item shifted into the next page is not returned twice`() {
        val seen = SeenKeys<Long>()
        val page1 = listOf(Item(5, "e"), Item(4, "d"), Item(3, "c"))
        // A change between the loads moved item 3 behind the seek key.
        val page2 = listOf(Item(3, "c"), Item(2, "b"), Item(1, "a"))

        assertEquals(page1, seen.filterNew(page1) { it.id })
        assertEquals(listOf(Item(2, "b"), Item(1, "a")), seen.filterNew(page2) { it.id })
    }

    @Test
    fun `duplicates inside one batch are dropped`() {
        val seen = SeenKeys<Long>()
        val page = listOf(Item(1, "a"), Item(1, "a"), Item(2, "b"))

        assertEquals(listOf(Item(1, "a"), Item(2, "b")), seen.filterNew(page) { it.id })
    }
}
