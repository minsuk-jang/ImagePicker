package com.jms.imagePicker.model

import androidx.compose.runtime.Immutable
import java.util.Calendar
import java.util.TimeZone

/**
 * A calendar date in the device's time zone, as the grid's date headers group media.
 *
 * @param month 1 to 12.
 * @param day 1 to 31. Always 1 when grouped by [DateUnit.Month].
 */
@Immutable
data class MediaDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    /** Milliseconds since the epoch at the start of this date in the device's time zone. */
    fun toEpochMillis(timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone).run {
            clear()
            set(year, month - 1, day)
            timeInMillis
        }
}

/** How the grid's date headers group media. */
enum class DateUnit { Day, Month }

internal fun mediaDateOf(
    epochMillis: Long,
    unit: DateUnit,
    timeZone: TimeZone = TimeZone.getDefault(),
): MediaDate {
    val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
    return MediaDate(
        year = calendar.get(Calendar.YEAR),
        month = calendar.get(Calendar.MONTH) + 1,
        day = if (unit == DateUnit.Day) calendar.get(Calendar.DAY_OF_MONTH) else 1,
    )
}
