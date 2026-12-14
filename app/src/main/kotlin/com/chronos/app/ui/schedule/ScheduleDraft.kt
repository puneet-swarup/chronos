package com.chronos.app.ui.schedule

import com.chronos.core.action.ActionSpec
import com.chronos.core.scheduling.Recurrence
import com.chronos.core.scheduling.RecurrenceType
import com.chronos.core.scheduling.Schedule
import com.chronos.core.scheduling.ScheduleKind
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

// What the user is filling in. Kept as plain data with no Android types, so the
// translation into a domain Schedule is unit-tested rather than trusted.
enum class RepeatOption(val label: String, val description: String) {
    ONCE("Once", "A single alarm, at the next time this clock reaches"),
    DAILY("Every day", "The same time, every day"),
    WEEKDAYS("Weekdays", "Monday to Friday"),
    WEEKLY("Weekly", "Once a week, on today's weekday"),
    INTERVAL("Every N minutes", "Repeats through the day at a fixed interval"),
}

// What the schedule does when it fires. Only the two actions the device can honour
// without extra discovery are offered; launch_app needs installed-app discovery
// (M6) and would otherwise be a button that always fails.
enum class ActionOption(val label: String, val description: String) {
    NOTIFY("Notification", "Post a notification with this name"),
    OPEN_LINK("Open a link", "Open a URL or app deep link"),
}

data class ScheduleDraft(
    val name: String = "",
    val hour: Int = 7,
    val minute: Int = 0,
    val repeat: RepeatOption = RepeatOption.DAILY,
    val action: ActionOption = ActionOption.NOTIFY,
    val url: String = "",
    val intervalMinutes: Int = 30,
) {
    val timeLabel: String get() = String.format("%02d:%02d", hour, minute)

    fun withIntervalStep(delta: Int): ScheduleDraft =
        copy(intervalMinutes = (intervalMinutes + delta).coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES))

    companion object {
        const val MIN_INTERVAL_MINUTES = 5
        const val MAX_INTERVAL_MINUTES = 1440
    }

    fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (name.isBlank()) errors.add("Give the schedule a name")
        if (hour !in 0..23) errors.add("Hour must be between 0 and 23")
        if (minute !in 0..59) errors.add("Minute must be between 0 and 59")
        if (repeat == RepeatOption.INTERVAL) {
            // Below five minutes an alarm storm is worse than the automation is worth.
            if (intervalMinutes !in MIN_INTERVAL_MINUTES..MAX_INTERVAL_MINUTES) {
                errors.add(
                    "Interval must be between " + MIN_INTERVAL_MINUTES + " and " +
                        MAX_INTERVAL_MINUTES + " minutes",
                )
            }
        }
        if (action == ActionOption.OPEN_LINK) {
            val link = url.trim()
            if (link.isBlank()) {
                errors.add("Enter a link to open")
            } else if (!link.startsWith("http://") && !link.startsWith("https://")) {
                errors.add("The link must start with http:// or https://")
            }
        }
        return errors
    }

    fun toActionSpec(): ActionSpec = when (action) {
        ActionOption.NOTIFY -> ActionSpec.notification(name.trim().ifBlank { "Chronos schedule" })
        ActionOption.OPEN_LINK -> ActionSpec.openUrl(url.trim())
    }

    fun withHourStep(delta: Int): ScheduleDraft = copy(hour = Math.floorMod(hour + delta, 24))

    fun withMinuteStep(delta: Int): ScheduleDraft = copy(minute = Math.floorMod(minute + delta, 60))

    // Turns the draft into something the scheduler can arm. `now` decides which
    // day a one-off lands on and which weekday a weekly repeat belongs to, so it is
    // a parameter rather than a call to the clock inside.
    fun toSchedule(id: String, now: LocalDateTime): Schedule {
        val time = LocalTime.of(hour, minute)
        val title = name.trim()
        return when (repeat) {
            RepeatOption.ONCE -> {
                var at = LocalDateTime.of(now.toLocalDate(), time)
                if (!at.isAfter(now)) at = at.plusDays(1)
                Schedule(
                    id = id,
                    name = title,
                    kind = ScheduleKind.FIXED,
                    fixedDateTime = at,
                    action = toActionSpec(),
                )
            }

            RepeatOption.DAILY -> Schedule(
                id = id,
                name = title,
                kind = ScheduleKind.RECURRENCE,
                recurrence = Recurrence(type = RecurrenceType.DAILY, time = time),
                action = toActionSpec(),
            )

            RepeatOption.WEEKDAYS -> Schedule(
                id = id,
                name = title,
                kind = ScheduleKind.RECURRENCE,
                recurrence = Recurrence(
                    type = RecurrenceType.WEEKLY,
                    time = time,
                    weekdays = setOf(
                        DayOfWeek.MONDAY,
                        DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY,
                    ),
                ),
                action = toActionSpec(),
            )

            RepeatOption.INTERVAL -> Schedule(
                id = id,
                name = title,
                kind = ScheduleKind.INTERVAL,
                recurrence = Recurrence(
                    type = RecurrenceType.INTERVAL,
                    intervalMinutes = intervalMinutes.toLong(),
                ),
                action = toActionSpec(),
            )

            RepeatOption.WEEKLY -> Schedule(
                id = id,
                name = title,
                kind = ScheduleKind.RECURRENCE,
                recurrence = Recurrence(
                    type = RecurrenceType.WEEKLY,
                    time = time,
                    weekdays = setOf(now.dayOfWeek),
                ),
                action = toActionSpec(),
            )
        }
    }
}

// One row in the schedule list.
data class ScheduleRow(
    val id: String,
    val name: String,
    val whenLabel: String,
    val repeatLabel: String,
    val enabled: Boolean,
)

data class ScheduleUiState(
    val rows: List<ScheduleRow> = emptyList(),
    // Non-null while the editor is open.
    val draft: ScheduleDraft? = null,
    val errors: List<String> = emptyList(),
    val saving: Boolean = false,
) {
    val isEditing: Boolean get() = draft != null
    val isEmpty: Boolean get() = rows.isEmpty()
}
