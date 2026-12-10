package com.jms.imagePicker.ui.picker

import com.jms.imagePicker.model.DateUnit
import com.jms.imagePicker.model.MediaDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class DateHeaderTest {
    private val seoul = TimeZone.getTimeZone("Asia/Seoul")

    // 2026-03-01 23:30 and 2026-03-02 00:30 in Seoul, both 2026-03-01 in UTC.
    private val lateMarch1 = media(1_772_375_400_000L)
    private val earlyMarch2 = media(1_772_379_000_000L)
    private val april = media(1_775_000_000_000L)

    @Test
    fun `first media gets a header`() {
        assertEquals(
            MediaDate(2026, 3, 1),
            headerBetween(null, lateMarch1, DateUnit.Day, seoul)
        )
    }

    @Test
    fun `days are split in the given time zone`() {
        assertEquals(
            MediaDate(2026, 3, 2),
            headerBetween(lateMarch1, earlyMarch2, DateUnit.Day, seoul)
        )
        assertNull(headerBetween(lateMarch1, earlyMarch2, DateUnit.Day, TimeZone.getTimeZone("UTC")))
    }

    @Test
    fun `month unit groups days and reports the first day`() {
        assertNull(headerBetween(lateMarch1, earlyMarch2, DateUnit.Month, seoul))
        assertEquals(MediaDate(2026, 4, 1), headerBetween(earlyMarch2, april, DateUnit.Month, seoul))
    }

    @Test
    fun `nothing after the last media`() {
        assertNull(headerBetween(april, null, DateUnit.Day, seoul))
    }

    private fun media(dateTakenMillis: Long) = dateTakenMillis
}
