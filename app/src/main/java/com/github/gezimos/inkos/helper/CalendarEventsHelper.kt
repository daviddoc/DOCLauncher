package com.github.gezimos.inkos.helper

import android.content.Context
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CalendarEventsHelper {

    data class CalendarEvent(
        val eventId: Long,
        val title: String,
        val location: String?,
        val beginTime: Long,
        val endTime: Long,
        val isAllDay: Boolean = false
    )

    data class CalendarDayGroup(
        val dayKey: Int,
        val isToday: Boolean,
        val headerLabel: String,
        val events: List<CalendarEvent>
    )

    fun hasCalendarPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CALENDAR
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    fun loadCalendars(context: Context): List<Pair<Long, String>> {
        if (!hasCalendarPermission(context)) return emptyList()
        val cr = context.contentResolver
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1"
        val uri = CalendarContract.Calendars.CONTENT_URI
        return try {
            cr.query(uri, projection, selection, null, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " ASC")
                ?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                    val nameIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                    if (idIdx < 0 || nameIdx < 0) return emptyList()
                    val list = mutableListOf<Pair<Long, String>>()
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idIdx)
                        val name = cursor.getString(nameIdx) ?: "Calendar $id"
                        list.add(id to name)
                    }
                    list
                } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Sentinel for "All calendars" - load events from all visible calendars. */
    const val ALL_CALENDARS_ID: Long = -2

    fun loadUpcomingEvents(context: Context, calendarId: Long, filterIndex: Int): List<CalendarEvent> {
        if (!hasCalendarPermission(context)) return emptyList()
        if (calendarId == -1L) return emptyList()
        val days = when (filterIndex) {
            0 -> 1
            1 -> 7
            2 -> 14
            3 -> 30
            else -> 7
        }
        val now = System.currentTimeMillis()
        val endMillis = now + (days * 24L * 60 * 60 * 1000)
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, now)
        android.content.ContentUris.appendId(builder, endMillis)
        val uri = builder.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )
        val (selection, selectionArgs) = if (calendarId == ALL_CALENDARS_ID) {
            null to null
        } else {
            "${CalendarContract.Instances.CALENDAR_ID} = ?" to arrayOf(calendarId.toString())
        }
        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"
        return try {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                if (eventIdIdx < 0 || titleIdx < 0 || beginIdx < 0 || endIdx < 0) return emptyList()
                val list = mutableListOf<CalendarEvent>()
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(eventIdIdx)
                    val title = cursor.getString(titleIdx) ?: ""
                    val location = if (locIdx >= 0) cursor.getString(locIdx)?.takeIf { it.isNotBlank() } else null
                    val begin = cursor.getLong(beginIdx)
                    val end = cursor.getLong(endIdx)
                    val isAllDay = allDayIdx >= 0 && cursor.getInt(allDayIdx) != 0
                    list.add(
                        CalendarEvent(
                            eventId = eventId,
                            title = title,
                            location = location,
                            beginTime = begin,
                            endTime = end,
                            isAllDay = isAllDay
                        )
                    )
                }
                list
            } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Groups upcoming events by calendar day, formatting localized uppercase headers
     * such as "JUEVES 23 ENERO 2026" and marking today's section explicitly.
     */
    fun groupEventsByDay(
        events: List<CalendarEvent>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): List<CalendarDayGroup> {
        if (events.isEmpty()) return emptyList()

        val todayCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val todayYear = todayCal.get(Calendar.YEAR)
        val todayMonth = todayCal.get(Calendar.MONTH)
        val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
        val todayKey = toDayKey(todayYear, todayMonth, todayDay)

        val utcTz = TimeZone.getTimeZone("UTC")
        val headerFormat = SimpleDateFormat("EEEE d MMMM yyyy", locale).apply {
            this.timeZone = timeZone
        }

        val grouped = linkedMapOf<Int, MutableList<CalendarEvent>>()
        val dayTripleByKey = mutableMapOf<Int, Triple<Int, Int, Int>>()

        for (event in events) {
            val cal = Calendar.getInstance(if (event.isAllDay) utcTz else timeZone).apply {
                timeInMillis = event.beginTime
            }
            var year = cal.get(Calendar.YEAR)
            var month = cal.get(Calendar.MONTH)
            var day = cal.get(Calendar.DAY_OF_MONTH)
            var key = toDayKey(year, month, day)

            // Ongoing multi-day events that began before today should surface under Today.
            if (key < todayKey && event.endTime > nowMillis) {
                year = todayYear
                month = todayMonth
                day = todayDay
                key = todayKey
            }

            grouped.getOrPut(key) { mutableListOf() }.add(event)
            dayTripleByKey.putIfAbsent(key, Triple(year, month, day))
        }

        return grouped.entries
            .sortedBy { it.key }
            .map { (dayKey, dayEvents) ->
                val (year, month, day) = dayTripleByKey.getValue(dayKey)
                val middayCal = Calendar.getInstance(timeZone).apply {
                    clear()
                    set(year, month, day, 12, 0, 0)
                }
                val rawHeader = headerFormat.format(Date(middayCal.timeInMillis))
                val cleanHeader = rawHeader
                    .replace(",", "")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .uppercase(locale)

                val sortedEvents = dayEvents.sortedWith(
                    compareBy<CalendarEvent>(
                        { !it.isAllDay },
                        { it.beginTime },
                        { it.title.lowercase(locale) }
                    )
                )
                CalendarDayGroup(
                    dayKey = dayKey,
                    isToday = dayKey == todayKey,
                    headerLabel = cleanHeader,
                    events = sortedEvents
                )
            }
    }

    fun formatEventTime(
        event: CalendarEvent,
        is24Hour: Boolean,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        if (event.isAllDay) return ""
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        val fmt = SimpleDateFormat(pattern, locale).apply {
            this.timeZone = timeZone
        }
        return fmt.format(Date(event.beginTime))
    }

    private fun toDayKey(year: Int, monthZeroBased: Int, dayOfMonth: Int): Int {
        return year * 10000 + (monthZeroBased + 1) * 100 + dayOfMonth
    }
}
