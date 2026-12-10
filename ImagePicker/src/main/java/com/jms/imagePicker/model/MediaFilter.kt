package com.jms.imagePicker.model

import androidx.compose.runtime.Immutable

/**
 * Which media the picker shows. The grid, the albums and their counts all follow it.
 *
 * Showing videos needs `READ_MEDIA_VIDEO` on Android 13+: declare and request it in your app.
 * The library does not declare it, so image-only apps are not asked to justify it.
 *
 * @param mediaTypes The kinds of media to show. Must not be empty.
 * @param excludeMimeTypes MIME types to hide, such as `image/gif`.
 * @param includeMimeTypes If not empty, only these MIME types are shown, such as `image/jpeg`.
 * @param maxVideoDurationMillis If set, only videos at most this long are shown.
 */
@Immutable
data class MediaFilter(
    val mediaTypes: Set<MediaType> = setOf(MediaType.Image),
    val excludeMimeTypes: Set<String> = setOf(MIME_TYPE_GIF),
    val includeMimeTypes: Set<String> = emptySet(),
    val maxVideoDurationMillis: Long? = null,
) {
    init {
        require(mediaTypes.isNotEmpty()) { "mediaTypes must not be empty" }
    }

    companion object {
        const val MIME_TYPE_GIF = "image/gif"

        /** Images, without GIFs. The default. */
        val ImageOnly = MediaFilter()

        /** Videos only. */
        val VideoOnly = MediaFilter(mediaTypes = setOf(MediaType.Video), excludeMimeTypes = emptySet())

        /** Images (without GIFs) and videos. */
        val All = MediaFilter(mediaTypes = setOf(MediaType.Image, MediaType.Video))
    }
}
