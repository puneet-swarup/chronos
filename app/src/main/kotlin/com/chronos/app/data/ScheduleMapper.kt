package com.chronos.app.data

import com.chronos.core.action.ActionSpec
import com.chronos.core.scheduling.Schedule
import com.chronos.core.scheduling.ScheduleKind
import java.time.LocalDateTime
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

// Maps between the Room row and the domain model. The domain model is the one that
// knows how to compute occurrences, so persistence never reasons about time.
object ScheduleMapper {

    private val json = Json { ignoreUnknownKeys = true }
    private val paramsSerializer = MapSerializer(String.serializer(), String.serializer())

    fun toDomain(entity: ScheduleEntity): Schedule {
        val kind = try {
            ScheduleKind.valueOf(entity.kind)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException(
                "Unknown schedule kind '" + entity.kind + "' for schedule " + entity.id,
                e,
            )
        }
        return Schedule(
            id = entity.id,
            name = entity.name,
            kind = kind,
            recurrence = entity.recurrenceJson?.let { RecurrenceCodec.decode(it) },
            fixedDateTime = entity.fixedDateTime?.let { LocalDateTime.parse(it) },
            enabled = entity.enabled,
            nextRun = entity.nextRun?.let { LocalDateTime.parse(it) },
            action = actionOf(entity),
        )
    }

    // Read on its own as well: the executor needs the action even when the
    // recurrence is unreadable, and one bad column should not hide the other.
    fun actionOf(entity: ScheduleEntity): ActionSpec {
        val params = entity.actionParamsJson?.let { raw ->
            runCatching { json.decodeFromString(paramsSerializer, raw) }.getOrElse { emptyMap() }
        } ?: emptyMap()
        val type = entity.actionType.ifBlank { ActionSpec.NOTIFICATION }
        return ActionSpec(type, params)
    }

    fun toEntity(schedule: Schedule): ScheduleEntity {
        val action = schedule.action
        return ScheduleEntity(
            id = schedule.id,
            name = schedule.name,
            kind = schedule.kind.name,
            recurrenceJson = schedule.recurrence?.let { RecurrenceCodec.encode(it) },
            fixedDateTime = schedule.fixedDateTime?.toString(),
            enabled = schedule.enabled,
            nextRun = schedule.nextRun?.toString(),
            actionType = action?.type ?: ActionSpec.NOTIFICATION,
            actionParamsJson = action?.params
                ?.takeIf { it.isNotEmpty() }
                ?.let { json.encodeToString(paramsSerializer, it) },
        )
    }
}
