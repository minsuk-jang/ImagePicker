package com.jms.imagePicker.model

import androidx.compose.runtime.Immutable

/**
 * How albums are listed.
 *
 * @param allAlbumName Name of the first album, the one with all media (its `id` is null).
 * @param sort Order of the other albums. The album of all media always comes first.
 */
@Immutable
data class AlbumOptions(
    val allAlbumName: String = "total",
    val sort: AlbumSort = AlbumSort.Recent,
)

enum class AlbumSort {
    /** The album with the most recent media first. */
    Recent,

    /** By name, A to Z, ignoring case. */
    Name,

    /** The album with the most media first. */
    Count,
}
