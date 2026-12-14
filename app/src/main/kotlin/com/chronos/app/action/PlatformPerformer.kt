package com.chronos.app.action

import com.chronos.core.action.ActionSpec

// The core actions are deliberately pure: they validate parameters and return a
// result, but they cannot touch a phone. This interface is where a validated action
// becomes a real device effect, and it exists so the dispatch logic can be tested
// with a fake.
interface PlatformPerformer {
    fun perform(spec: ActionSpec, title: String): PerformOutcome
}

sealed class PerformOutcome {
    data object Done : PerformOutcome()
    data class Unavailable(val reason: String) : PerformOutcome()
    data class Failed(val errorCode: String, val message: String) : PerformOutcome()
}
