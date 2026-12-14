package com.chronos.app.action

import com.chronos.core.action.ActionRegistry
import com.chronos.core.action.ActionResult
import com.chronos.core.action.ActionSpec
import com.chronos.core.action.CapabilityContext
import com.chronos.core.action.ExecutionContext
import java.time.LocalDateTime

// Runs one action: look it up, validate it, execute it, then let the platform
// perform it. Kept free of Android types so the order of those steps, and what
// happens when each fails, is unit-tested.
class ActionDispatcher(
    private val registry: ActionRegistry,
    private val performer: PlatformPerformer,
) {

    suspend fun dispatch(spec: ActionSpec, title: String, now: LocalDateTime = LocalDateTime.now()): DispatchOutcome {
        val action = registry.get(spec.type)
            ?: return DispatchOutcome.Failed("UNKNOWN_ACTION", "No action registered for '" + spec.type + "'")

        val parameters = spec.toParameters()
        val validation = action.validate(parameters, CapabilityContext())
        if (!validation.isValid) {
            val problems = (validation as? com.chronos.core.action.ValidationResult.Invalid)
                ?.errors
                ?.joinToString("; ")
                ?: "invalid parameters"
            return DispatchOutcome.Failed("INVALID_PARAMS", problems)
        }

        val result = try {
            action.execute(ExecutionContext(now = now), parameters)
        } catch (t: Throwable) {
            return DispatchOutcome.Failed("ACTION_THREW", t.message ?: t::class.java.simpleName)
        }

        return when (result) {
            is ActionResult.Success -> when (val performed = performer.perform(spec, title)) {
                is PerformOutcome.Done -> DispatchOutcome.Done
                is PerformOutcome.Unavailable -> DispatchOutcome.Skipped(performed.reason)
                is PerformOutcome.Failed -> DispatchOutcome.Failed(performed.errorCode, performed.message)
            }

            is ActionResult.Failure -> DispatchOutcome.Failed(result.errorCode, result.message)
            is ActionResult.Skipped -> DispatchOutcome.Skipped(result.reason)
        }
    }
}

sealed class DispatchOutcome {
    data object Done : DispatchOutcome()
    data class Skipped(val reason: String) : DispatchOutcome()
    data class Failed(val errorCode: String, val message: String) : DispatchOutcome()
}
