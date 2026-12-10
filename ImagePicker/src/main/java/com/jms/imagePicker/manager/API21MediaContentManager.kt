package com.jms.imagePicker.manager

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.provider.MediaStore
import com.jms.imagePicker.model.MediaSeekKey

internal class API21MediaContentManager(
    private val context: Context,
    query: MediaQuery,
) : MediaContentManager(query) {
    override val contentResolver: ContentResolver get() = context.contentResolver

    override fun getCursor(
        projection: Array<String>,
        albumId: String?,
        seekKey: MediaSeekKey?,
        limit: Int
    ): Cursor? {
        val albumClause = if (albumId != null) " AND ${MediaStore.MediaColumns.BUCKET_ID} = ?" else ""
        val seekClause = if (seekKey != null) " AND ${query.seekClause(seekKey)}" else ""
""
        val selectionClause = baseSelectionClause + albumClause + seekClause

        val selectionArgs = baseSelectionArgs.toMutableList().apply {
            albumId?.let { add(it) }
        }.toTypedArray()

        return context.contentResolver.query(
            MediaQuery.collectionUri,
            projection,
            selectionClause,
            selectionArgs,
            "${query.sortOrder} LIMIT $limit"
        )
    }

    override fun getAlbumCursor(projection: Array<String>): Cursor? {
        return context.contentResolver.query(
            MediaQuery.collectionUri,
            projection,
            baseSelectionClause,
            baseSelectionArgs.toTypedArray(),
            query.sortOrder
        )
    }

    override fun getCursorByIds(projection: Array<String>, ids: List<Long>): Cursor? {
        if (ids.isEmpty()) return null
        val placeholders = ids.joinToString(",") { "?" }
        val selection = "$baseSelectionClause AND ${MediaStore.MediaColumns._ID} IN ($placeholders)"
        val selectionArgs = (baseSelectionArgs + ids.map { it.toString() }).toTypedArray()
        return context.contentResolver.query(MediaQuery.collectionUri, projection, selection, selectionArgs, null)
    }
}