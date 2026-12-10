package com.jms.imagePicker.model

import android.net.Uri

/**
 *
 * Album
 * @param id: album id (when id is null, the album of all media)
 * @param name: album name, as the folder is named on the device
 * @param count: number of media in the album that the picker shows
 * @param coverUri: the album's most recent media, to show as its cover
 */
data class Album(
    val id: String? = null,
    val name: String = "",
    val count: Int = 0,
    val coverUri: Uri? = null,
)
