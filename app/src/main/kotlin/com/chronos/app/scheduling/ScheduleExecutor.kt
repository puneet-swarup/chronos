package com.chronos.app.scheduling

import com.chronos.app.action.ActionDispatcher
import com.chronos.app.action.DispatchOutcome
import com.chronos.app.data.ExecutionEntity
import com.chronos.app.data.ScheduleMapper
import com.chronos.app.data.ScheduleRepository
import java.time.Clock

// Runs one schedule after its alarm or work item fires: perform the action, record
// the attempt, then re-arm the next occurrence.
//
// Every outcome is written to the executions table, including the ones where the
// action could not be performed. An automation that fails silently is worse than
// one that does not run.
class ScheduleExecutor(
    private val repository: ScheduleRepository,
    private val dispatcher: ActionDispatcher,
    private val reconciler: ScheduleReconciler,
    private val clock: Clock = Clock.systemDefaultZone(),
) {

    suspend fun execute(scheduleId: String) {
        val firedAt = clock.millis()
        val entity = repository.get(scheduleId)

        if (entity == null) {
            record(
                scheduleId = scheduleId,
                state = STATE_SKIPPED,
                firedAt = firedAt,
                errorCode = "SCHEDULE_MISSING",
                errorMessage = "No schedule with id " + scheduleId,
            )
            return
        }

        val spec = ScheduleMapper.actionOf(entity)
        val title = entity.name.ifBlank { entity.id }
        try {
            when (val outcome = dispatcher.dispatch(spec, title)) {
                is DispatchOutcome.Done -> record(scheduleId, STATE_FIRED, firedAt)
                is DispatchOutcome.Skipped -> record(
                    scheduleId = scheduleId,
                    state = STATE_SKIPPED,
                    firedAt = firedAt,
                    errorCode = "ACTION_UNAVAILABLE",
                    errorMessage = outcome.reason,
                )

                is DispatchOutcome.Failed -> record(
                    scheduleId = scheduleId,
                    state = STATE_FAILED,
                    firedAt = firedAt,
                    errorCode = outcome.errorCode,
                    errorMessage = outcome.message,
                )
            }
        } catch (t: Throwable) {
            record(
                scheduleId = scheduleId,
                state = STATE_FAILED,
                firedAt = firedAt,
                errorCode = "EXECUTION_FAILED",
                errorMessage = t.message ?: t::class.java.simpleName,
            )
        } finally {
            // Re-arm regardless: the next occurrence must not depend on whether this
            // one succeeded.
            reconciler.reconcile()
        }
    }

    private suspend fun record(
        scheduleId: String,
        state: String,
        firedAt: Long,
        errorCode: String? = null,
        errorMessage: String? = null,
    ) {
        repository.recordExecution(
            ExecutionEntity(
                scheduleId = scheduleId,
                state = state,
                scheduledAt = firedAt,
                startedAt = firedAt,
                finishedAt = clock.millis(),
                errorCode = errorCode,
                errorMessage = errorMessage,
            ),
        )
    }

    companion object {
        const val STATE_FIRED = "FIRED"
        const val STATE_FAILED = "FAILED"
        const val STATE_SKIPPED = "SKIPPED"
    }
}
