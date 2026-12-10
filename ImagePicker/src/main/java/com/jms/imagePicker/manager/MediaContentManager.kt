package com.jms.imagePicker.manager

import android.content.ContentResolver
import android.database.ContentObserver
import android.database.Cursor
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.jms.imagePicker.extensions.getColumnString
import com.jms.imagePicker.model.Album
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

    fun getAlbums(): List<Album> {
        val projection = arrayOf(
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.BUCKET_ID
        )
        val map = mutableMapOf<Pair<String, String>, Int>()

        getAlbumCursor(projection = projection)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getColumnString(index = MediaStore.MediaColumns.BUCKET_ID)
                val title = cursor.getColumnString(
                    index = MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
                )?.lowercase()

                if (id == null || title == null) continue

                map[id to title] = (map[id to title] ?: 0) + 1
            }
        }

        return buildAlbumList(map)
    }

    private fun buildAlbumList(map: Map<Pair<String, String>, Int>): List<Album> {
        return map.toList().map {
            Album(id = it.first.first, name = it.first.second, count = it.second)
        }.toMutableList().apply {
            add(0, Album(id = null, name = "total", count = sumOf { it.count }))
        }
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
