package io.github.dickofn.otpaste.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PrefsDefaultsTest {
    @Test
    fun notificationDefaultIsFiveMinutes() {
        assertEquals(5, Prefs.DEFAULT_NOTIFICATION_MINUTES)
    }

    @Test
    fun clipboardClearIsOffBecauseOwnershipCannotBeChecked() {
        // Spike: OWN_CLIP_CHECK = no, so cleanup defaults to off.
        assertEquals(0, Prefs.DEFAULT_CLIPBOARD_CLEAR_MINUTES)
    }
}
