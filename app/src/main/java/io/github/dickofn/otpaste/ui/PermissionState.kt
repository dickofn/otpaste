package io.github.dickofn.otpaste.ui

/**
 * What the setup screen needs to know. Pure: the activity reads the permissions and passes them in.
 * [smsRequestDeniedSilently] is set when an SMS request came back denied while the system would no
 * longer show a rationale (restricted settings on a sideloaded APK, or "don't ask again"), spec 4.3.
 */
data class PermissionState(
    val sms: Boolean,
    val notifications: Boolean,
    val smsRequestDeniedSilently: Boolean,
) {
    /** Both permissions held: the home state. */
    val ready: Boolean get() = sms && notifications

    /** Setup steps still to do, 0 to 2. */
    val stepsLeft: Int get() = (if (sms) 0 else 1) + (if (notifications) 0 else 1)

    /** The App info help shows only after a silent SMS denial, and only while SMS is still missing. */
    val showRestrictedHelp: Boolean get() = !sms && smsRequestDeniedSilently
}
