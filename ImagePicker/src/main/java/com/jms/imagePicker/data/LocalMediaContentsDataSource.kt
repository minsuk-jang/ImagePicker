package com.jms.imagePicker.data

import android.net.Uri
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.jms.imagePicker.extensions.MEDIA_PROJECTION
import com.jms.imagePicker.extensions.toMediaContent
import com.jms.imagePicker.manager.MediaContentManager
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 *
 * Local Gallery data source
 */
internal class LocalMediaContentsDataSource(
    private val contentManager: MediaContentManager
) {
    val mediaTypes: Set<MediaType> get() = contentManager.query.mediaTypes

    /** Emits whenever media of the picker's types is added, changed or removed. */
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val observer = contentManager.registerObserver { trySend(Unit) }
        awaitClose { contentManager.unregisterObserver(observer) }
    }

    fun getAlbums(options: AlbumOptions): List<Album> {
        return contentManager.getAlbums(options)
    }

    fun getMediaContents(
        albumId: String?
    ): Flow<PagingData<MediaContent>> {
        return Pager(
            config = PagingConfig(
                pageSize = ImagePickerPagingDataSource.DEFAULT_PAGE_LIMIT,
                initialLoadSize = 20,
            )
        ) {
            ImagePickerPagingDataSource(
                contentManager = contentManager,
                albumId = albumId
            )
        }.flow
    }

    /**
     * Looks up the given uris by MediaStore id and returns the visible ones in the same order,
     * each with the picker's own uri. Uris that are missing, filtered out or not accessible
     * are dropped, so the result can be used to clean up a selection.
     */
    fun getMediaContents(uris: List<Uri>): List<MediaContent> {
        if (uris.isEmpty()) return emptyList()

        val ids = uris.mapNotNull { it.lastPathSegment?.toLongOrNull() }.distinct()
        if (ids.isEmpty()) return emptyList()

        val mediaMap = mutableMapOf<Long, MediaContent>()
        ids.chunked(MAX_QUERY_ARGS).forEach { chunk ->
            contentManager.getCursorByIds(
                projection = MEDIA_PROJECTION,
                ids = chunk
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val item = cursor.toMediaContent()
                    mediaMap[item.id] = item
                }
            }
        }

        return ids.mapNotNull { mediaMap[it] }
    }

    private companion object {
        // SQLite allows 999 bound arguments; leave room for the base selection's own.
        const val MAX_QUERY_ARGS = 900
    }
}
