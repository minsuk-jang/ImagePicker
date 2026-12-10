package com.jms.imagePicker.manager

import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.AlbumSort
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumBuilderTest {
    // Newest first, as the album query reads them.
    private val rows = listOf(
        AlbumRow(bucketId = "2", bucketName = "Camera", uri = null),
        AlbumRow(bucketId = null, bucketName = null, uri = null),
        AlbumRow(bucketId = "1", bucketName = "Screenshots", uri = null),
        AlbumRow(bucketId = "1", bucketName = "Screenshots", uri = null),
        AlbumRow(bucketId = "3", bucketName = "apps", uri = null),
        AlbumRow(bucketId = "1", bucketName = "Screenshots", uri = null),
    )

    @Test
    fun `album of all media counts every row, even without a folder name`() {
        val all = buildAlbums(rows, AlbumOptions(allAlbumName = "All")).first()

        assertEquals(null, all.id)
        assertEquals("All", all.name)
        assertEquals(6, all.count)
    }

    @Test
    fun `recent sort keeps the folder with the newest media first`() {
        val albums = buildAlbums(rows, AlbumOptions(sort = AlbumSort.Recent)).drop(1)

        assertEquals(listOf("Camera", "Screenshots", "apps"), albums.map { it.name })
        assertEquals(listOf(1, 3, 1), albums.map { it.count })
    }

    @Test
    fun `names keep their case and sort ignoring it`() {
        val albums = buildAlbums(rows, AlbumOptions(sort = AlbumSort.Name)).drop(1)

        assertEquals(listOf("apps", "Camera", "Screenshots"), albums.map { it.name })
    }

    @Test
    fun `count sort puts the largest album first`() {
        val albums = buildAlbums(rows, AlbumOptions(sort = AlbumSort.Count)).drop(1)

        assertEquals("Screenshots", albums.first().name)
    }
}
