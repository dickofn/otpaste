package io.github.dickofn.otpaste.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The "Copy again" notification action. Not exported: only our own PendingIntent reaches it. */
class CopyAgainReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getStringExtra(EXTRA_CODE) ?: return
        ClipboardWriter.copy(context, code)
        ClipboardCleaner.schedule(context)
    }

    companion object {
        const val EXTRA_CODE = "code"
    }
}
