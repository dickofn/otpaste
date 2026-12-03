package io.github.dickofn.otpaste.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import io.github.dickofn.otpaste.detect.OtpExtractor

/**
 * Entry point for every incoming SMS. Nothing about a message is stored or logged: a message with
 * no code is dropped on the spot, and a code goes to the clipboard and the notification only.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val body = SmsParts.join(messages.map { it?.messageBody })
        val code = OtpExtractor.extract(body) ?: return
        val sender = messages.first()?.displayOriginatingAddress

        ClipboardWriter.copy(context, code)
        CodeNotifier.show(context, code, sender, copied = true)
        ClipboardCleaner.schedule(context)
    }
}
