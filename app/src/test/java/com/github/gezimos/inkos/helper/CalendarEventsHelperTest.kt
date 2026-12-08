package com.github.gezimos.inkos.helper

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarEventsHelperTest {

    private val esLocale = Locale("es", "ES")

    private fun millis(
        year: Int,
        monthZeroBased: Int,
        day: Int,
        hour: Int,
        minute: Int,
        tz: TimeZone
    ): Long {
        return Calendar.getInstance(tz).apply {
            clear()
            set(year, monthZeroBased, day, hour, minute, 0)
        }.timeInMillis
    }

    @Test
    fun groupEventsByDay_groupsChronologicallyAndMarksToday() {
        val tz = TimeZone.getTimeZone("Europe/Madrid")
        val now = millis(2026, Calendar.JANUARY, 22, 9, 0, tz) // Thursday 22 Jan 2026

        val events = listOf(
            CalendarEventsHelper.CalendarEvent(
                eventId = 3L,
                title = "Evento futuro",
                location = null,
                beginTime = millis(2026, Calendar.JANUARY, 23, 11, 0, tz),
                endTime = millis(2026, Calendar.JANUARY, 23, 12, 0, tz)
            ),
            CalendarEventsHelper.CalendarEvent(
                eventId = 2L,
                title = "Evento 2",
                location = "Sala B",
                beginTime = millis(2026, Calendar.JANUARY, 22, 16, 30, tz),
                endTime = millis(2026, Calendar.JANUARY, 22, 17, 30, tz)
            ),
            CalendarEventsHelper.CalendarEvent(
                eventId = 1L,
                title = "Evento 1",
                location = null,
                beginTime = millis(2026, Calendar.JANUARY, 22, 10, 0, tz),
                endTime = millis(2026, Calendar.JANUARY, 22, 11, 0, tz)
            )
        )

        val groups = CalendarEventsHelper.groupEventsByDay(
            events = events,
            nowMillis = now,
            timeZone = tz,
            locale = esLocale
        )

        assertEquals(2, groups.size)

        val todayGroup = groups[0]
        assertTrue(todayGroup.isToday)
        assertEquals(20260122, todayGroup.dayKey)
        assertEquals("JUEVES 22 ENERO 2026", todayGroup.headerLabel)
        assertEquals(listOf("Evento 1", "Evento 2"), todayGroup.events.map { it.title })

        val tomorrowGroup = groups[1]
        assertFalse(tomorrowGroup.isToday)
        assertEquals(20260123, tomorrowGroup.dayKey)
        assertEquals("VIERNES 23 ENERO 2026", tomorrowGroup.headerLabel)
        assertEquals(listOf("Evento futuro"), tomorrowGroup.events.map { it.title })
    }

    @Test
    fun groupEventsByDay_allDayEventsUseUtcAndSortBeforeTimedEvents() {
        val localTz = TimeZone.getTimeZone("America/Los_Angeles")
        val utcTz = TimeZone.getTimeZone("UTC")
        val now = millis(2026, Calendar.JANUARY, 23, 8, 0, localTz)

        val allDayEvent = CalendarEventsHelper.CalendarEvent(
            eventId = 10L,
            title = "Festivo",
            location = null,
            beginTime = millis(2026, Calendar.JANUARY, 23, 0, 0, utcTz),
            endTime = millis(2026, Calendar.JANUARY, 24, 0, 0, utcTz),
            isAllDay = true
        )
        val timedEvent = CalendarEventsHelper.CalendarEvent(
            eventId = 11L,
            title = "Reunión",
            location = null,
            beginTime = millis(2026, Calendar.JANUARY, 23, 9, 30, localTz),
            endTime = millis(2026, Calendar.JANUARY, 23, 10, 30, localTz),
            isAllDay = false
        )

        val groups = CalendarEventsHelper.groupEventsByDay(
            events = listOf(timedEvent, allDayEvent),
            nowMillis = now,
            timeZone = localTz,
            locale = esLocale
        )

        assertEquals(1, groups.size)
        assertTrue(groups[0].isToday)
        assertEquals(20260123, groups[0].dayKey)
        assertEquals(listOf("Festivo", "Reunión"), groups[0].events.map { it.title })
    }

    @Test
    fun groupEventsByDay_ongoingMultiDayEventSurfacesUnderToday() {
        val tz = TimeZone.getTimeZone("Europe/Madrid")
        val now = millis(2026, Calendar.JANUARY, 23, 10, 0, tz)

        val ongoingEvent = CalendarEventsHelper.CalendarEvent(
            eventId = 20L,
            title = "Conferencia",
            location = null,
            beginTime = millis(2026, Calendar.JANUARY, 21, 9, 0, tz),
            endTime = millis(2026, Calendar.JANUARY, 24, 18, 0, tz)
        )

        val groups = CalendarEventsHelper.groupEventsByDay(
            events = listOf(ongoingEvent),
            nowMillis = now,
            timeZone = tz,
            locale = esLocale
        )

        assertEquals(1, groups.size)
        assertTrue(groups[0].isToday)
        assertEquals(20260123, groups[0].dayKey)
    }

    @Test
    fun formatEventTime_handlesAllDayAnd24HourClock() {
        val tz = TimeZone.getTimeZone("Europe/Madrid")
        val allDay = CalendarEventsHelper.CalendarEvent(
            eventId = 1L,
            title = "Todo el día",
            location = null,
            beginTime = millis(2026, Calendar.JANUARY, 23, 0, 0, TimeZone.getTimeZone("UTC")),
            endTime = millis(2026, Calendar.JANUARY, 24, 0, 0, TimeZone.getTimeZone("UTC")),
            isAllDay = true
        )
        val timed = CalendarEventsHelper.CalendarEvent(
            eventId = 2L,
            title = "Cita",
            location = null,
            beginTime = millis(2026, Calendar.JANUARY, 23, 14, 5, tz),
            endTime = millis(2026, Calendar.JANUARY, 23, 15, 0, tz),
            isAllDay = false
        )

        assertEquals("", CalendarEventsHelper.formatEventTime(allDay, is24Hour = true, timeZone = tz, locale = esLocale))
        assertEquals("14:05", CalendarEventsHelper.formatEventTime(timed, is24Hour = true, timeZone = tz, locale = esLocale))
    }
}
