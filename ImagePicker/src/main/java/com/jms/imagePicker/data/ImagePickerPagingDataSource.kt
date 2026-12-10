package com.jms.imagePicker.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.jms.imagePicker.extensions.MEDIA_PROJECTION
import com.jms.imagePicker.extensions.toMediaContent
import com.jms.imagePicker.manager.MediaContentManager
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaSeekKey


internal class ImagePickerPagingDataSource(
    private val contentManager: MediaContentManager,
    private val albumId: String?
) : PagingSource<MediaSeekKey, MediaContent>() {

    companion object {
        const val DEFAULT_PAGE_LIMIT = 30
    }

    private val observer = contentManager.registerObserver { invalidate() }
    private val seenIds = SeenKeys<Long>()

    init {
        registerInvalidatedCallback { contentManager.unregisterObserver(observer) }
    }

    override fun getRefreshKey(state: PagingState<MediaSeekKey, MediaContent>): MediaSeekKey? = null

    override suspend fun load(params: LoadParams<MediaSeekKey>): LoadResult<MediaSeekKey, MediaContent> {
        return try {
            val limit = params.loadSize

            contentManager.getCursor(
                seekKey = params.key,
                albumId = albumId,
                limit = limit,
                projection = MEDIA_PROJECTION
            )?.use { cursor ->
                val list = buildList {
                    while (cursor.moveToNext()) add(cursor.toMediaContent())
                }

                // The next page continues after the last row read, whether or not it is shown.
                val nextKey = if (list.size == limit) {
                    list.lastOrNull()?.let { MediaSeekKey(dateMillis = it.dateTakenMillis, id = it.id) }
                } else null

                LoadResult.Page(
                    data = seenIds.filterNew(list) { it.id },
                    prevKey = null,
                    nextKey = nextKey
                )
            } ?: LoadResult.Error(throwable = Exception("Empty Gallery"))
        } catch (e: Exception) {
            LoadResult.Error(throwable = e)
        }
    }
}
