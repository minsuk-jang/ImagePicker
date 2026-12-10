package com.jms.imagePicker.manager

import com.jms.imagePicker.model.MediaFilter
import com.jms.imagePicker.model.MediaSeekKey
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
            MediaFilter(
                mediaTypes = setOf(MediaType.Image, MediaType.Video),
                excludeMimeTypes = emptySet(),
            )
        )

        assertEquals("media_type IN (?,?)", query.selection)
        assertEquals(listOf("1", "3"), query.selectionArgs)
    }

    @Test
    fun `included mime types and video length limit`() {
        val query = MediaQuery(
            MediaFilter(
                mediaTypes = setOf(MediaType.Image, MediaType.Video),
                excludeMimeTypes = emptySet(),
                includeMimeTypes = setOf("image/jpeg", "video/mp4"),
                maxVideoDurationMillis = 60_000L,
            )
        )

        assertEquals(
            "media_type IN (?,?) AND mime_type IN (?,?) AND (media_type != ? OR duration <= ?)",
            query.selection
        )
        assertEquals(
            listOf("1", "3", "image/jpeg", "video/mp4", "3", "60000"),
            query.selectionArgs
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty media types are rejected`() {
        MediaFilter(mediaTypes = emptySet())
    }

    @Test
    fun `seek continues after the key in sort order`() {
        val clause = MediaQuery().seekClause(MediaSeekKey(dateMillis = 1000L, id = 7L))
        val date = MediaQuery.DATE_EXPRESSION

        assertEquals("($date < 1000 OR ($date = 1000 AND _id < 7))", clause)
    }

    @Test
    fun `sort date falls back to modified time`() {
        assertEquals(5_000L, sortDateMillis(dateTakenMillis = 5_000L, dateModifiedSeconds = 9L))
        assertEquals(9_000L, sortDateMillis(dateTakenMillis = null, dateModifiedSeconds = 9L))
        assertEquals(9_000L, sortDateMillis(dateTakenMillis = 0L, dateModifiedSeconds = 9L))
    }
}
