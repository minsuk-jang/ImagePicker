package com.jms.imagePicker.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class MediaDateTest {
    @Test
    fun `round trips through epoch millis`() {
        val zone = TimeZone.getTimeZone("Asia/Seoul")
        val date = MediaDate(2026, 12, 10)
        assertEquals(date, mediaDateOf(date.toEpochMillis(zone), DateUnit.Day, zone))
    }
}
