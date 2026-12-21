package com.nessuno6.spotlight.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionCommandProviderTest {

    @Test
    fun parsesTimers() {
        assertEquals(300, ActionCommandProvider.parseTimerCommand("timer 5m"))
        assertEquals(300, ActionCommandProvider.parseTimerCommand("timer 5"))
        assertEquals(45, ActionCommandProvider.parseTimerCommand("timer 45s"))
        assertEquals(5400, ActionCommandProvider.parseTimerCommand("timer 1h 30m"))
        assertNull(ActionCommandProvider.parseTimerCommand("brightness 50"))
    }

    @Test
    fun parsesAlarms() {
        assertEquals(7 to 30, ActionCommandProvider.parseAlarmCommand("alarm 7:30"))
        assertEquals(19 to 30, ActionCommandProvider.parseAlarmCommand("alarm 7:30pm"))
        assertEquals(8 to 0, ActionCommandProvider.parseAlarmCommand("alarm 8am"))
        assertEquals(0 to 15, ActionCommandProvider.parseAlarmCommand("alarm 12:15am"))
        assertNull(ActionCommandProvider.parseAlarmCommand("alarm 25:00"))
    }

    @Test
    fun detectsUrlsAndPhoneNumbers() {
        assertTrue(ActionCommandProvider.looksLikeUrl("github.com"))
        assertTrue(ActionCommandProvider.looksLikeUrl("https://news.ycombinator.com/newest"))
        assertFalse(ActionCommandProvider.looksLikeUrl("call mom"))
        assertTrue(ActionCommandProvider.looksLikePhoneNumber("+39 333 123 4567"))
        assertFalse(ActionCommandProvider.looksLikePhoneNumber("mom"))
    }
}
