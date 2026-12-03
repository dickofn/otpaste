package io.github.dickofn.otpaste.sms

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.dickofn.otpaste.R
import io.github.dickofn.otpaste.settings.AppLocale
import io.github.dickofn.otpaste.settings.Prefs
import io.github.dickofn.otpaste.ui.MainActivity

object CodeNotifier {
    const val CHANNEL_ID = "codes"
    const val NOTIFICATION_ID = 1

    private const val REQUEST_CODE = 0
    private const val PENDING_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /**
     * Posts (or replaces) the one code notification. The code is the title, so it also sits in
     * the notification. When the phone hides sensitive lock-screen content, the lock screen shows
     * the public version, which has no code; with "show all content" Android shows the full
     * notification there, as it does for the SMS itself. If notifications are not allowed,
     * nothing is posted; the copy itself has already happened.
     */
    fun show(context: Context, code: String, sender: String?, copied: Boolean) {
        val text = AppLocale.wrap(context)
        val manager = NotificationManagerCompat.from(context)

        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(text.getString(R.string.notif_channel))
                .build(),
        )

        val allowed = manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED)
        if (!allowed) return

        val open = PendingIntent.getActivity(
            context, REQUEST_CODE, Intent(context, MainActivity::class.java), PENDING_FLAGS,
        )
        // The code rides as an extra on this Intent, which the system keeps in memory only.
        // Same request code and UPDATE_CURRENT: a replaced notification's action carries the new code.
        val again = PendingIntent.getBroadcast(
            context, REQUEST_CODE,
            Intent(context, CopyAgainReceiver::class.java).putExtra(CopyAgainReceiver.EXTRA_CODE, code),
            PENDING_FLAGS,
        )

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(text.getString(R.string.notif_public))
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(code)
            .setContentText(
                text.getString(if (copied) R.string.notif_copied else R.string.notif_tap_to_copy),
            )
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Tapping opens OTPaste but leaves the notification (and Copy again) up until its timeout.
            .setAutoCancel(false)
            .setContentIntent(open)
            .setTimeoutAfter(Prefs(context).notificationMinutes * 60_000L)
            .addAction(0, text.getString(R.string.action_copy_again), again)
        if (!sender.isNullOrBlank()) {
            builder.setSubText(text.getString(R.string.notif_from, sender))
        }

        manager.notify(NOTIFICATION_ID, builder.build())
    }
}
