package com.jms.imagePicker.ui.picker

import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.insertSeparators
import androidx.paging.map
import com.jms.imagePicker.model.DateUnit
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaDate
import com.jms.imagePicker.model.mediaDateOf
import java.util.TimeZone

/** A cell of the picker's grid: a date header, or a media. */
internal sealed interface GridItem {
    val key: Any

    data class Header(val date: MediaDate) : GridItem {
        override val key: Any get() = "image_picker_header_$date"
    }

    data class Media(val content: MediaContent) : GridItem {
        override val key: Any get() = content.uri
    }
}

/** The media loaded so far, in grid order, without the headers. */
internal fun LazyPagingItems<GridItem>.loadedMedia(): List<MediaContent> =
    itemSnapshotList.items.filterIsInstance<GridItem.Media>().map { it.content }

/**
 * The grid's cells: the media, with a header before the first media of each date when
 * [dateUnit] is set. The media come sorted by the same date, so each date has one header.
 */
internal fun PagingData<MediaContent>.toGridItems(dateUnit: DateUnit?): PagingData<GridItem> {
    val items = map<MediaContent, GridItem> { GridItem.Media(it) }
    if (dateUnit == null) return items
    return items.insertSeparators { before, after ->
        headerBetween(
            beforeMillis = (before as? GridItem.Media)?.content?.dateTakenMillis,
            afterMillis = (after as? GridItem.Media)?.content?.dateTakenMillis,
            unit = dateUnit,
        )?.let { GridItem.Header(it) }
    }
}

/**
 * The date of the header to put between media taken at [beforeMillis] and [afterMillis], or
 * null if none belongs there. A null time means there is no media on that side.
 */
internal fun headerBetween(
    beforeMillis: Long?,
    afterMillis: Long?,
    unit: DateUnit,
    timeZone: TimeZone = TimeZone.getDefault(),
): MediaDate? {
    if (afterMillis == null) return null
    val date = mediaDateOf(afterMillis, unit, timeZone)
    val previous = beforeMillis?.let { mediaDateOf(it, unit, timeZone) }
    return if (date != previous) date else null
}
