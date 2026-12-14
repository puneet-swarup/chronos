package com.chronos.app.ui.schedule

import com.chronos.core.action.ActionSpec
import com.chronos.core.scheduling.RecurrenceType
import com.chronos.core.scheduling.ScheduleKind
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleDraftTest {

    private val now = LocalDateTime.of(2026, 11, 25, 9, 30) // a Wednesday

    @Test
    fun `a blank name is rejected before anything is armed`() {
        val errors = ScheduleDraft(name = "   ").validate()
        assertEquals(listOf("Give the schedule a name"), errors)
    }

    @Test
    fun `a complete draft has no errors`() {
        assertTrue(ScheduleDraft(name = "Morning run").validate().isEmpty())
    }

    @Test
    fun `a daily draft becomes a daily recurrence at the chosen time`() {
        val schedule = ScheduleDraft(name = "Morning run", hour = 6, minute = 15, repeat = RepeatOption.DAILY)
            .toSchedule("id-1", now)

        assertEquals(ScheduleKind.RECURRENCE, schedule.kind)
        val recurrence = schedule.recurrence!!
        assertEquals(RecurrenceType.DAILY, recurrence.type)
        assertEquals(LocalTime.of(6, 15), recurrence.time)
        assertEquals("Morning run", schedule.name)
        assertEquals("id-1", schedule.id)
    }

    @Test
    fun `weekdays covers monday to friday`() {
        val schedule = ScheduleDraft(name = "Standup", repeat = RepeatOption.WEEKDAYS).toSchedule("id-2", now)
        val weekdays = schedule.recurrence!!.weekdays
        assertEquals(
            setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            ),
            weekdays,
        )
    }

    @Test
    fun `weekly uses the weekday the draft was created on`() {
        val schedule = ScheduleDraft(name = "Review", repeat = RepeatOption.WEEKLY).toSchedule("id-3", now)
        val weekdays = schedule.recurrence!!.weekdays
        assertEquals(setOf(DayOfWeek.WEDNESDAY), weekdays)
    }

    @Test
    fun `a one-off later today stays today`() {
        val schedule = ScheduleDraft(name = "Call", hour = 18, minute = 0, repeat = RepeatOption.ONCE)
            .toSchedule("id-4", now)
        assertEquals(ScheduleKind.FIXED, schedule.kind)
        assertEquals(LocalDateTime.of(2026, 11, 25, 18, 0), schedule.fixedDateTime)
        assertNull(schedule.recurrence)
    }

    @Test
    fun `a one-off whose time has passed moves to tomorrow`() {
        val schedule = ScheduleDraft(name = "Call", hour = 7, minute = 0, repeat = RepeatOption.ONCE)
            .toSchedule("id-5", now)
        assertEquals(LocalDateTime.of(2026, 11, 26, 7, 0), schedule.fixedDateTime)
    }

    @Test
    fun `stepping wraps instead of leaving the valid range`() {
        val draft = ScheduleDraft(hour = 23, minute = 55)
        assertEquals(0, draft.withHourStep(1).hour)
        assertEquals(0, draft.withMinuteStep(5).minute)
    }

    @Test
    fun `the time label is zero padded`() {
        assertEquals("07:05", ScheduleDraft(hour = 7, minute = 5).timeLabel)
    }

    @Test
    fun `a notification schedule carries the name as its message`() {
        val schedule = ScheduleDraft(name = "Morning run").toSchedule("id-6", now)
        val action = schedule.action!!
        assertEquals(ActionSpec.NOTIFICATION, action.type)
        assertEquals("Morning run", action.params["message"])
    }

    @Test
    fun `an open-link schedule carries the url`() {
        val schedule = ScheduleDraft(
            name = "Open the dashboard",
            action = ActionOption.OPEN_LINK,
            url = "https://example.com/dashboard",
        ).toSchedule("id-7", now)
        val action = schedule.action!!
        assertEquals(ActionSpec.OPEN_URL, action.type)
        assertEquals("https://example.com/dashboard", action.params["url"])
    }

    @Test
    fun `an open-link schedule without a link is rejected`() {
        val errors = ScheduleDraft(name = "x", action = ActionOption.OPEN_LINK, url = "").validate()
        assertEquals(listOf("Enter a link to open"), errors)
    }

    @Test
    fun `an open-link schedule rejects a non-http link`() {
        val errors = ScheduleDraft(name = "x", action = ActionOption.OPEN_LINK, url = "ftp://nope").validate()
        assertEquals(listOf("The link must start with http:// or https://"), errors)
    }

    @Test
    fun `a blank name still gets a usable notification message`() {
        val spec = ScheduleDraft(name = "  ").toActionSpec()
        assertEquals("Chronos schedule", spec.params["message"])
    }

    @Test
    fun `an interval draft becomes interval recurrence`() {
        val schedule = ScheduleDraft(name = "Check inbox", repeat = RepeatOption.INTERVAL, intervalMinutes = 90)
            .toSchedule("id-8", now)

        assertEquals(ScheduleKind.INTERVAL, schedule.kind)
        val recurrence = schedule.recurrence!!
        assertEquals(RecurrenceType.INTERVAL, recurrence.type)
        assertEquals(90L, recurrence.intervalMinutes)
    }

    @Test
    fun `an interval below the floor is rejected`() {
        val errors = ScheduleDraft(name = "Too often", repeat = RepeatOption.INTERVAL, intervalMinutes = 1).validate()
        assertTrue(errors.any { it.contains("between 5 and 1440") })
    }

    @Test
    fun `interval stepping clamps instead of leaving the range`() {
        val draft = ScheduleDraft(repeat = RepeatOption.INTERVAL, intervalMinutes = 5)
        assertEquals(5, draft.withIntervalStep(-5).intervalMinutes)
        val high = ScheduleDraft(repeat = RepeatOption.INTERVAL, intervalMinutes = 1440)
        assertEquals(1440, high.withIntervalStep(5).intervalMinutes)
    }
}
