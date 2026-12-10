package com.jms.imagePicker.manager

import android.net.Uri
import android.provider.MediaStore
import com.jms.imagePicker.model.MediaType

/**
 * Describes which rows of the MediaStore `Files` collection the picker shows.
 *
 * Every query (grid, albums, selection lookup) is built from [selection] and [selectionArgs],
 * so the grid, the album counts and the selected items always agree on what is visible.
 */
internal data class MediaQuery(
    val mediaTypes: Set<MediaType> = setOf(MediaType.Image),
    val excludeMimeTypes: Set<String> = setOf(MIME_TYPE_GIF),
) {
    init {
        require(mediaTypes.isNotEmpty()) { "mediaTypes must not be empty" }
    }

    val selection: String = buildString {
        append(MediaStore.Files.FileColumns.MEDIA_TYPE)
        append(" IN (")
        append(mediaTypes.joinToString(",") { "?" })
        append(")")
        if (excludeMimeTypes.isNotEmpty()) {
            append(" AND ")
            append(MediaStore.MediaColumns.MIME_TYPE)
            append(" NOT IN (")
            append(excludeMimeTypes.joinToString(",") { "?" })
            append(")")
        }
    }

    val selectionArgs: List<String> =
        mediaTypes.map { it.mediaStoreValue.toString() } + excludeMimeTypes

    /** Collections to observe for changes: one per media type. */
    val observedUris: List<Uri> get() = mediaTypes.map { it.contentUri }

    companion object {
        const val MIME_TYPE_GIF = "image/gif"

        /** The `Files` collection holds images and videos in a single table with shared ids. */
        val collectionUri: Uri get() = MediaStore.Files.getContentUri("external")
    }
}

internal val MediaType.mediaStoreValue: Int
    get() = when (this) {
        MediaType.Image -> MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
        MediaType.Video -> MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
    }

internal val MediaType.contentUri: Uri
    get() = when (this) {
        MediaType.Image -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        MediaType.Video -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }

internal fun mediaTypeOf(mediaStoreValue: Int): MediaType? = when (mediaStoreValue) {
    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaType.Image
    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaType.Video
    else -> null
}
