package com.chronos.app.data

import com.chronos.core.action.ActionSpec
import com.chronos.core.scheduling.Recurrence
import com.chronos.core.action.ActionSpec
import com.chronos.core.scheduling.RecurrenceType
import com.chronos.core.scheduling.Schedule
import com.chronos.core.scheduling.ScheduleKind
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleMapperTest {

    @Test
    fun `fixed schedule maps from the row`() {
        val entity = ScheduleEntity(
            id = "s1",
            name = "Standup",
            kind = ScheduleKind.FIXED.name,
            recurrenceJson = null,
            fixedDateTime = "2026-12-15T08:00",
            enabled = true,
            nextRun = null,
        )
        val domain = ScheduleMapper.toDomain(entity)

        assertEquals("s1", domain.id)
        assertEquals(ScheduleKind.FIXED, domain.kind)
        assertEquals(LocalDateTime.of(2026, 12, 15, 8, 0), domain.fixedDateTime)
    }

    @Test
    fun `recurring schedule decodes its recurrence JSON`() {
        val entity = ScheduleEntity(
            id = "s2",
            name = "Daily",
            kind = ScheduleKind.RECURRENCE.name,
            recurrenceJson = RecurrenceCodec.encode(
                Recurrence(type = RecurrenceType.DAILY, time = LocalTime.of(8, 0)),
            ),
            fixedDateTime = null,
            enabled = true,
            nextRun = "2026-11-25T08:00",
        )
        val domain = ScheduleMapper.toDomain(entity)

        assertEquals(ScheduleKind.RECURRENCE, domain.kind)
        assertEquals(RecurrenceType.DAILY, domain.recurrence!!.type)
        assertEquals(LocalDateTime.of(2026, 11, 25, 8, 0), domain.nextRun)
    }

    @Test
    fun `domain round-trips through the row`() {
        val original = Schedule(
            id = "s3",
            name = "Weekdays",
            kind = ScheduleKind.RECURRENCE,
            recurrence = Recurrence(type = RecurrenceType.DAILY, time = LocalTime.of(7, 45)),
            enabled = false,
            nextRun = LocalDateTime.of(2026, 11, 26, 7, 45),
        )
        val roundTripped = ScheduleMapper.toDomain(ScheduleMapper.toEntity(original))

        assertEquals(original.id, roundTripped.id)
        assertEquals(original.name, roundTripped.name)
        assertEquals(original.kind, roundTripped.kind)
        assertEquals(original.recurrence, roundTripped.recurrence)
        assertEquals(original.enabled, roundTripped.enabled)
        assertEquals(original.nextRun, roundTripped.nextRun)
    }

    @Test
    fun `an unknown kind fails loudly instead of defaulting`() {
        val entity = ScheduleEntity(
            id = "bad",
            name = "Broken",
            kind = "WHENEVER",
            recurrenceJson = null,
            fixedDateTime = null,
            enabled = true,
            nextRun = null,
        )
        val error = runCatching { ScheduleMapper.toDomain(entity) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error!!.message!!.contains("WHENEVER"))
    }

    @Test
    fun `unreadable recurrence JSON is reported, not silently dropped`() {
        val entity = ScheduleEntity(
            id = "bad",
            name = "Broken",
            kind = ScheduleKind.RECURRENCE.name,
            recurrenceJson = "{oops",
            fixedDateTime = null,
            enabled = true,
            nextRun = null,
        )
        val error = runCatching { ScheduleMapper.toDomain(entity) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `the action survives a round trip through the row`() {
        val original = Schedule(
            id = "s4",
            name = "Open dashboard",
            kind = ScheduleKind.RECURRENCE,
            recurrence = Recurrence(type = RecurrenceType.DAILY, time = LocalTime.of(9, 0)),
            action = ActionSpec.openUrl("https://example.com/dashboard"),
        )
        val roundTripped = ScheduleMapper.toDomain(ScheduleMapper.toEntity(original))
        assertEquals(ActionSpec.OPEN_URL, roundTripped.action!!.type)
        assertEquals("https://example.com/dashboard", roundTripped.action.params["url"])
    }

    @Test
    fun `a row written before schema 2 defaults to a notification action`() {
        val entity = ScheduleEntity(
            id = "old",
            name = "Legacy",
            kind = ScheduleKind.FIXED.name,
            recurrenceJson = null,
            fixedDateTime = "2026-12-15T08:00",
            enabled = true,
            nextRun = null,
        )
        assertEquals(ActionSpec.NOTIFICATION, ScheduleMapper.actionOf(entity).type)
    }

    @Test
    fun `unreadable action params degrade to an empty map rather than crashing`() {
        val entity = ScheduleEntity(
            id = "bad",
            name = "Bad",
            kind = ScheduleKind.FIXED.name,
            recurrenceJson = null,
            fixedDateTime = "2026-12-15T08:00",
            enabled = true,
            nextRun = null,
            actionType = ActionSpec.OPEN_URL,
            actionParamsJson = "{not json",
        )
        val action = ScheduleMapper.actionOf(entity)
        assertEquals(ActionSpec.OPEN_URL, action.type)
        assertTrue(action.params.isEmpty())
    }
}
