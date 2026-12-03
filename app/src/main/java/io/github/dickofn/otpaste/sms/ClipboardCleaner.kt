package io.github.dickofn.otpaste.sms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import io.github.dickofn.otpaste.settings.Prefs

/**
 * Clears the clipboard some minutes after a copy, when the user turned that on. The app cannot
 * read the clip back from the background (spike: OWN_CLIP_CHECK = no), so it cannot tell whether
 * the clip is still its own: it clears whatever is there. Timing is inexact on purpose.
 */
class ClipboardCleaner : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Prefs(context).clipboardClearMinutes == 0) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    companion object {
        private const val REQUEST_CODE = 0

        fun schedule(context: Context) {
            val minutes = Prefs(context).clipboardClearMinutes
            if (minutes == 0) return
            val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ClipboardCleaner::class.java)
            val pending = PendingIntent.getBroadcast(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            // Same PendingIntent as before, so a newer copy replaces the older alarm.
            alarms.set(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + minutes * 60_000L,
                pending,
            )
        }
    }
}
