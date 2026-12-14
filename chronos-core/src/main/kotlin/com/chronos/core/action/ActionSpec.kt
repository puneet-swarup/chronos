package com.chronos.core.action

// What a schedule should *do* when it fires. A type plus flat string parameters:
// flat because it has to survive a database column and a JSON round trip without a
// schema migration every time an action gains a field.
data class ActionSpec(
    val type: String,
    val params: Map<String, String> = emptyMap(),
) {
    fun toParameters(): ActionParameters = ActionParameters(params)

    companion object {
        const val NOTIFICATION = "notification"
        const val OPEN_URL = "open_url"
        const val LAUNCH_APP = "launch_app"
        const val DELAY = "delay"

        fun notification(message: String): ActionSpec =
            ActionSpec(NOTIFICATION, mapOf("message" to message))

        fun openUrl(url: String): ActionSpec = ActionSpec(OPEN_URL, mapOf("url" to url))

        fun launchApp(packageName: String): ActionSpec =
            ActionSpec(LAUNCH_APP, mapOf("package" to packageName))
    }
}
