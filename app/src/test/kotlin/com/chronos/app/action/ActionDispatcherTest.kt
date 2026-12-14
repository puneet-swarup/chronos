package com.chronos.app.action

import com.chronos.core.action.ActionRegistry
import com.chronos.core.action.ActionSpec
import com.chronos.core.action.DefaultActions
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePerformer(var outcome: PerformOutcome = PerformOutcome.Done) : PlatformPerformer {
    var performed: ActionSpec? = null
    var title: String? = null
    override fun perform(spec: ActionSpec, title: String): PerformOutcome {
        performed = spec
        this.title = title
        return outcome
    }
}

class ActionDispatcherTest {

    private val registry: ActionRegistry = DefaultActions.registry()
    private val now = LocalDateTime.of(2026, 12, 14, 7, 0)

    private fun dispatch(spec: ActionSpec, performer: FakePerformer = FakePerformer()): Pair<DispatchOutcome, FakePerformer> =
        runBlocking { ActionDispatcher(registry, performer).dispatch(spec, "Morning run", now) } to performer

    @Test
    fun `a valid notification action reaches the platform performer`() {
        val (outcome, performer) = dispatch(ActionSpec.notification("Time to run"))
        assertEquals(DispatchOutcome.Done, outcome)
        assertEquals("notification", performer.performed!!.type)
        assertEquals("Morning run", performer.title)
    }

    @Test
    fun `an unknown action type is rejected, not silently ignored`() {
        val (outcome, _) = dispatch(ActionSpec("teleport"))
        val failure = outcome as DispatchOutcome.Failed
        assertEquals("UNKNOWN_ACTION", failure.errorCode)
    }

    @Test
    fun `an action with invalid parameters fails before the platform is touched`() {
        val performer = FakePerformer()
        val (outcome, _) = dispatch(ActionSpec.openUrl("ftp://example.com"), performer)
        val failure = outcome as DispatchOutcome.Failed
        assertEquals("INVALID_PARAMS", failure.errorCode)
        // The platform must not be asked to open something the validator rejected.
        assertEquals(null, performer.performed)
    }

    @Test
    fun `a valid link is opened`() {
        val (outcome, performer) = dispatch(ActionSpec.openUrl("https://example.com"))
        assertEquals(DispatchOutcome.Done, outcome)
        assertEquals("open_url", performer.performed!!.type)
    }

    @Test
    fun `a platform that cannot perform reports skipped, not done`() {
        val performer = FakePerformer(PerformOutcome.Unavailable("Android blocked it"))
        val (outcome, _) = dispatch(ActionSpec.launchApp("com.example"), performer)
        val skipped = outcome as DispatchOutcome.Skipped
        assertTrue(skipped.reason.contains("blocked"))
    }

    @Test
    fun `a platform failure keeps its error code`() {
        val performer = FakePerformer(PerformOutcome.Failed("NOTIFICATION_PERMISSION", "denied"))
        val (outcome, _) = dispatch(ActionSpec.notification("hi"), performer)
        assertEquals("NOTIFICATION_PERMISSION", (outcome as DispatchOutcome.Failed).errorCode)
    }

    @Test
    fun `the registry is consulted by type, not by a hard-coded list`() {
        assertTrue(registry.contains(ActionSpec.NOTIFICATION))
        assertTrue(registry.contains(ActionSpec.OPEN_URL))
        assertTrue(registry.contains(ActionSpec.LAUNCH_APP))
        assertTrue(registry.contains(ActionSpec.DELAY))
    }
}
