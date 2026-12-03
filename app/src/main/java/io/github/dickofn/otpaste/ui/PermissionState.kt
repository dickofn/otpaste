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

/** What the notification step needs before the code notification can show. */
enum class NotificationFix {
    /** Notifications can show: the step is done. */
    None,

    /** Android 13+: the permission dialog can still be shown. */
    RequestPermission,

    /** The app's notifications are off, or the dialog will no longer show: open the app's notification settings. */
    AppSettings,

    /** The app is allowed but the `codes` channel is blocked: open that channel's settings. */
    ChannelSettings,
}

/**
 * Pure: the activity reads the system state and passes it in. [channelBlocked] is true only when
 * the `codes` channel exists and its importance is NONE; below Android 13 there is no permission,
 * so [permissionGranted] and [deniedSilently] are ignored there.
 */
fun notificationFix(
    sdk: Int,
    permissionGranted: Boolean,
    deniedSilently: Boolean,
    appEnabled: Boolean,
    channelBlocked: Boolean,
): NotificationFix = when {
    sdk >= 33 && !permissionGranted ->
        if (deniedSilently) NotificationFix.AppSettings else NotificationFix.RequestPermission
    !appEnabled -> NotificationFix.AppSettings
    channelBlocked -> NotificationFix.ChannelSettings
    else -> NotificationFix.None
}
