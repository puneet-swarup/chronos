package com.chronos.app.action

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.chronos.app.notifications.ExecutionNotifier
import com.chronos.core.action.ActionSpec

// Turns a validated action into something the phone does. Every branch reports a
// failure instead of swallowing it: an automation that did nothing and said nothing
// is worse than one that admits it could not run.
class AndroidPlatformPerformer(
    private val context: Context,
    private val notifier: ExecutionNotifier,
) : PlatformPerformer {

    override fun perform(spec: ActionSpec, title: String): PerformOutcome {
        return when (spec.type) {
            ActionSpec.NOTIFICATION -> performNotification(spec, title)
            ActionSpec.OPEN_URL -> performOpenUrl(spec)
            ActionSpec.LAUNCH_APP -> performLaunchApp(spec)
            // Sequencing is the workflow engine's job, not the device's.
            ActionSpec.DELAY -> PerformOutcome.Done
            else -> PerformOutcome.Unavailable("No device behaviour for action '" + spec.type + "'")
        }
    }

    private fun performNotification(spec: ActionSpec, title: String): PerformOutcome {
        val message = spec.params["message"].orEmpty().ifBlank { title }
        return runCatching { notifier.notify(title, message) }.fold(
            onSuccess = { PerformOutcome.Done },
            onFailure = { error ->
                // The usual cause is POST_NOTIFICATIONS being denied.
                if (error is SecurityException) {
                    PerformOutcome.Failed(
                        "NOTIFICATION_PERMISSION",
                        "Notification permission is not granted",
                    )
                } else {
                    PerformOutcome.Failed(
                        "NOTIFY_FAILED",
                        error.message ?: "Could not post the notification",
                    )
                }
            },
        )
    }

    private fun performOpenUrl(spec: ActionSpec): PerformOutcome {
        val url = spec.params["url"].orEmpty()
        if (url.isBlank()) {
            return PerformOutcome.Failed("INVALID_URL", "No URL was stored for this action")
        }
        return startIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun performLaunchApp(spec: ActionSpec): PerformOutcome {
        val packageName = spec.params["package"].orEmpty()
        if (packageName.isBlank()) {
            return PerformOutcome.Failed("INVALID_PACKAGE", "No package was stored for this action")
        }
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return PerformOutcome.Unavailable(
                "Android will not let Chronos launch " + packageName + " directly",
            )
        return startIntent(launch)
    }

    private fun startIntent(intent: Intent): PerformOutcome = runCatching {
        // Background activity starts are restricted on modern Android; when this
        // throws, the caller records an honest failure rather than a silent no-op.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.fold(
        onSuccess = { PerformOutcome.Done },
        onFailure = { error ->
            Log.w(TAG, "could not start activity", error)
            PerformOutcome.Unavailable(
                "Android blocked opening another app: " + (error.message ?: "unknown"),
            )
        },
    )

    private companion object {
        const val TAG = "ChronosPerformer"
    }
}
