package com.jms.imagePicker.extensions

import android.content.ContentUris
import android.database.Cursor
import android.provider.MediaStore
import com.jms.imagePicker.manager.contentUri
import com.jms.imagePicker.manager.mediaTypeOf
import com.jms.imagePicker.manager.sortDateMillis
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaType

/** Columns read by [toMediaContent]. */
internal val MEDIA_PROJECTION = arrayOf(
    MediaStore.MediaColumns._ID,
    MediaStore.MediaColumns.TITLE,
    MediaStore.MediaColumns.DATE_MODIFIED,
    MediaStore.MediaColumns.DATE_TAKEN,
    MediaStore.MediaColumns.DATA,
    MediaStore.MediaColumns.MIME_TYPE,
    MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
    MediaStore.MediaColumns.BUCKET_ID,
    MediaStore.Files.FileColumns.MEDIA_TYPE,
    MediaStore.Video.VideoColumns.DURATION,
)

/**
 *
 * get column string
 */
internal fun Cursor.getColumnString(index: String): String? {
    val columnIndex = getColumnIndex(index)
    return if (columnIndex != -1)
        getString(columnIndex)
    else null
}

/**
 * Reads the current row of a `Files` collection cursor queried with [MEDIA_PROJECTION].
 * The uri is built from the row's media type, so it matches the image or video collection.
 */
internal fun Cursor.toMediaContent(): MediaContent {
    val id = getLong(getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
    val title = getColumnString(index = MediaStore.MediaColumns.TITLE).orEmpty()
    val dateAt = getLong(getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED))
    val dateTaken = getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN).let { index ->
        if (index != -1 && !isNull(index)) getLong(index) else null
    }
    val mimeType = getColumnString(index = MediaStore.MediaColumns.MIME_TYPE).orEmpty()
    val mediaType = mediaTypeOf(
        getInt(getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE))
    ) ?: MediaType.Image
    val uri = ContentUris.withAppendedId(mediaType.contentUri, id)
    val durationMillis = if (mediaType == MediaType.Video) {
        val index = getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        if (index != -1 && !isNull(index)) getLong(index) else null
    } else null
    val data = getColumnString(index = MediaStore.MediaColumns.DATA).orEmpty()
    val album = getColumnString(index = MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
    val albumId = getColumnString(index = MediaStore.MediaColumns.BUCKET_ID)

    return MediaContent(
        id = id,
        title = title,
        dateAt = dateAt,
        data = data,
        uri = uri,
        mimeType = mimeType,
        album = album,
        albumId = albumId,
        mediaType = mediaType,
        durationMillis = durationMillis,
        dateTakenMillis = sortDateMillis(dateTaken, dateAt),
    )
}
