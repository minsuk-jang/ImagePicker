package com.jms.imagePicker.manager

import com.jms.imagePicker.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaQueryTest {

    @Test
    fun `default query shows images without gifs`() {
        val query = MediaQuery()

        assertEquals("media_type IN (?) AND mime_type NOT IN (?)", query.selection)
        assertEquals(listOf("1", "image/gif"), query.selectionArgs)
    }

    @Test
    fun `images and videos without exclusions`() {
        val query = MediaQuery(
            mediaTypes = setOf(MediaType.Image, MediaType.Video),
            excludeMimeTypes = emptySet(),
        )

        assertEquals("media_type IN (?,?)", query.selection)
        assertEquals(listOf("1", "3"), query.selectionArgs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty media types are rejected`() {
        MediaQuery(mediaTypes = emptySet())
    }
}
