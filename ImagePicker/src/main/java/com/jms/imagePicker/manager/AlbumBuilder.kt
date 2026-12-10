package com.jms.imagePicker.manager

import android.net.Uri
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.AlbumSort

/** One media row as the album query reads it, newest first. */
internal data class AlbumRow(
    val bucketId: String?,
    val bucketName: String?,
    val uri: Uri?,
)

/**
 * Builds the album list from rows read newest first: the album of all media, then one album
 * per folder in [AlbumOptions.sort] order. Each album's cover is its newest media.
 *
 * Media in a folder with no name (such as the storage root) are counted in the album of all
 * media, since the grid shows them there, but get no album of their own.
 */
internal fun buildAlbums(rows: List<AlbumRow>, options: AlbumOptions): List<Album> {
    // Insertion order is the order of each folder's newest media: newest first.
    val albums = LinkedHashMap<String, Album>()
    rows.forEach { row ->
        val id = row.bucketId ?: return@forEach
        val name = row.bucketName ?: return@forEach
        val album = albums[id]
        albums[id] = album?.copy(count = album.count + 1)
            ?: Album(id = id, name = name, count = 1, coverUri = row.uri)
    }

    val sorted = when (options.sort) {
        AlbumSort.Recent -> albums.values.toList()
        AlbumSort.Name -> albums.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        AlbumSort.Count -> albums.values.sortedByDescending { it.count }
    }
    val all = Album(
        id = null,
        name = options.allAlbumName,
        count = rows.size,
        coverUri = rows.firstOrNull()?.uri,
    )
    return listOf(all) + sorted
}
