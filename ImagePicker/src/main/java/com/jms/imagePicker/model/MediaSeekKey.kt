package com.jms.imagePicker.model

/** Where the next page starts: after the row with this sort date and id. */
internal data class MediaSeekKey(
    val dateMillis: Long,
    val id: Long
)
