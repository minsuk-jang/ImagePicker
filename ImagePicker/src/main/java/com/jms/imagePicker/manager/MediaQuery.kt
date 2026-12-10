package com.jms.imagePicker.manager

import android.net.Uri
import android.provider.MediaStore
import com.jms.imagePicker.model.MediaFilter
import com.jms.imagePicker.model.MediaSeekKey
import com.jms.imagePicker.model.MediaType

/**
 * Describes which rows of the MediaStore `Files` collection the picker shows.
 *
 * Every query (grid, albums, selection lookup) is built from [selection] and [selectionArgs],
 * so the grid, the album counts and the selected items always agree on what is visible.
 */
internal data class MediaQuery(
    val filter: MediaFilter = MediaFilter(),
) {
    val mediaTypes: Set<MediaType> get() = filter.mediaTypes

    val selection: String = buildString {
        append(MediaStore.Files.FileColumns.MEDIA_TYPE)
        append(" IN (")
        append(mediaTypes.joinToString(",") { "?" })
        append(")")
        if (filter.excludeMimeTypes.isNotEmpty()) {
            append(" AND ")
            append(MediaStore.MediaColumns.MIME_TYPE)
            append(" NOT IN (")
            append(filter.excludeMimeTypes.joinToString(",") { "?" })
            append(")")
        }
        if (filter.includeMimeTypes.isNotEmpty()) {
            append(" AND ")
            append(MediaStore.MediaColumns.MIME_TYPE)
            append(" IN (")
            append(filter.includeMimeTypes.joinToString(",") { "?" })
            append(")")
        }
        if (filter.maxVideoDurationMillis != null) {
            append(" AND (")
            append(MediaStore.Files.FileColumns.MEDIA_TYPE)
            append(" != ? OR ")
            append(MediaStore.Video.VideoColumns.DURATION)
            append(" <= ?)")
        }
    }

    val selectionArgs: List<String> = buildList {
        mediaTypes.forEach { add(it.mediaStoreValue.toString()) }
        addAll(filter.excludeMimeTypes)
        addAll(filter.includeMimeTypes)
        filter.maxVideoDurationMillis?.let {
            add(MediaType.Video.mediaStoreValue.toString())
            add(it.toString())
        }
    }

    /** Newest first. The grid, the album covers and the paging seek key all use this order. */
    val sortOrder: String = "$DATE_EXPRESSION DESC, ${MediaStore.MediaColumns._ID} DESC"

    /**
     * Rows after [key] in [sortOrder]. The values are our own numbers, written in the clause
     * rather than bound: a bound argument is text, and text never compares as less than the
     * number [DATE_EXPRESSION] gives, as it has no column type to convert it.
     */
    fun seekClause(key: MediaSeekKey): String =
        "($DATE_EXPRESSION < ${key.dateMillis} OR " +
                "($DATE_EXPRESSION = ${key.dateMillis} AND ${MediaStore.MediaColumns._ID} < ${key.id}))"

    /** Collections to observe for changes: one per media type. */
    val observedUris: List<Uri> get() = mediaTypes.map { it.contentUri }

    companion object {
        /**
         * When the media was taken, in milliseconds: `datetaken`, or for media without one
         * (such as some downloads and edits) when the file was last modified. [sortDateMillis]
         * reads the same from a row.
         */
        const val DATE_EXPRESSION =
            "COALESCE(NULLIF(${MediaStore.MediaColumns.DATE_TAKEN}, 0), " +
                    "${MediaStore.MediaColumns.DATE_MODIFIED} * 1000)"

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

/** What [MediaQuery.DATE_EXPRESSION] gives for a row's `datetaken` and `date_modified`. */
internal fun sortDateMillis(dateTakenMillis: Long?, dateModifiedSeconds: Long): Long =
    dateTakenMillis?.takeIf { it != 0L } ?: (dateModifiedSeconds * 1000)
