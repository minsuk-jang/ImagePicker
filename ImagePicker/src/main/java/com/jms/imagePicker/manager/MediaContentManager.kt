package com.jms.imagePicker.manager

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.database.Cursor
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.jms.imagePicker.extensions.getColumnString
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.MediaType
import com.jms.imagePicker.model.MediaSeekKey

internal abstract class MediaContentManager(
    val query: MediaQuery,
) {
    protected val baseSelectionClause: String get() = query.selection
    protected val baseSelectionArgs: List<String> get() = query.selectionArgs

    protected abstract val contentResolver: ContentResolver

    /**
     * Observes every collection of [query] and calls [onChange] when any of them changes.
     */
    fun registerObserver(onChange: () -> Unit): ContentObserver {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = onChange()
        }
        query.observedUris.forEach {
            contentResolver.registerContentObserver(it, true, observer)
        }
        return observer
    }

    fun unregisterObserver(observer: ContentObserver) {
        contentResolver.unregisterContentObserver(observer)
    }

    fun getAlbums(options: AlbumOptions): List<Album> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.BUCKET_ID
        )
        val rows = ArrayList<AlbumRow>()

        // Newest first, in the grid's order: the first row of each folder is its cover.
        getAlbumCursor(projection = projection)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val typeIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            while (cursor.moveToNext()) {
                val type = mediaTypeOf(cursor.getInt(typeIndex)) ?: MediaType.Image
                rows += AlbumRow(
                    bucketId = cursor.getColumnString(index = MediaStore.MediaColumns.BUCKET_ID),
                    bucketName = cursor.getColumnString(
                        index = MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
                    ),
                    uri = ContentUris.withAppendedId(type.contentUri, cursor.getLong(idIndex)),
                )
            }
        }

        return buildAlbums(rows, options)
    }

    abstract fun getCursor(
        projection: Array<String>,
        albumId: String?,
        seekKey: MediaSeekKey?,
        limit: Int,
    ): Cursor?

    abstract fun getAlbumCursor(projection: Array<String>): Cursor?

    abstract fun getCursorByIds(projection: Array<String>, ids: List<Long>): Cursor?
}
