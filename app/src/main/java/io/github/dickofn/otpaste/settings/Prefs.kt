package io.github.dickofn.otpaste.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The app's only stored settings. Never holds a message, a sender or a code.
 * Validation of the allowed values belongs to the UI; an out-of-range stored value
 * reads back as the default.
 */
class Prefs(context: Context) {
    private val store: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** How long the code notification stays: 1, 5 or 15 minutes. */
    var notificationMinutes: Int
        get() = store.getInt(KEY_NOTIFICATION_MINUTES, DEFAULT_NOTIFICATION_MINUTES)
            .takeIf { it in ALLOWED_NOTIFICATION_MINUTES } ?: DEFAULT_NOTIFICATION_MINUTES
        set(value) = store.edit().putInt(KEY_NOTIFICATION_MINUTES, value).apply()

    /** Minutes until the clipboard is cleared: 0 (off), 1, 3 or 5. */
    var clipboardClearMinutes: Int
        get() = store.getInt(KEY_CLIPBOARD_CLEAR_MINUTES, DEFAULT_CLIPBOARD_CLEAR_MINUTES)
            .takeIf { it in ALLOWED_CLIPBOARD_CLEAR_MINUTES } ?: DEFAULT_CLIPBOARD_CLEAR_MINUTES
        set(value) = store.edit().putInt(KEY_CLIPBOARD_CLEAR_MINUTES, value).apply()

    /** null follows the phone; otherwise "en", "id" or "zh". */
    var languageTag: String?
        get() = store.getString(KEY_LANGUAGE_TAG, null)?.takeIf { it.isNotBlank() }
        set(value) {
            val edit = store.edit()
            if (value == null) edit.remove(KEY_LANGUAGE_TAG) else edit.putString(KEY_LANGUAGE_TAG, value)
            edit.apply()
        }

    var lastUpdateCheckMillis: Long
        get() = store.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = store.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    /**
     * The SMS permission request came back denied while Android would no longer show a rationale
     * (restricted settings, or "don't ask again"), spec 4.3. Kept here rather than in the saved
     * instance state so a fresh process still knows; cleared once the permission is granted.
     */
    var smsDeniedSilently: Boolean
        get() = store.getBoolean(KEY_SMS_DENIED_SILENTLY, false)
        set(value) = store.edit().putBoolean(KEY_SMS_DENIED_SILENTLY, value).apply()

    /** The same for the notification permission: Allow then opens the notification settings. */
    var notificationsDeniedSilently: Boolean
        get() = store.getBoolean(KEY_NOTIFICATIONS_DENIED_SILENTLY, false)
        set(value) = store.edit().putBoolean(KEY_NOTIFICATIONS_DENIED_SILENTLY, value).apply()

    companion object {
        const val DEFAULT_NOTIFICATION_MINUTES = 5

        // The spike found the app cannot check that the clipboard still holds its own clip
        // (OWN_CLIP_CHECK = no), so clearing is off until the user turns it on.
        const val DEFAULT_CLIPBOARD_CLEAR_MINUTES = 0

        private const val FILE = "otpaste"
        private const val KEY_NOTIFICATION_MINUTES = "notification_minutes"
        private const val KEY_CLIPBOARD_CLEAR_MINUTES = "clipboard_clear_minutes"
        private const val KEY_LANGUAGE_TAG = "language_tag"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_millis"
        private const val KEY_SMS_DENIED_SILENTLY = "sms_denied_silently"
        private const val KEY_NOTIFICATIONS_DENIED_SILENTLY = "notifications_denied_silently"

        private val ALLOWED_NOTIFICATION_MINUTES = setOf(1, 5, 15)
        private val ALLOWED_CLIPBOARD_CLEAR_MINUTES = setOf(0, 1, 3, 5)
    }
}
