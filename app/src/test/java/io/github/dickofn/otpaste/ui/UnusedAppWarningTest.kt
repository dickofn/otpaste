package io.github.dickofn.otpaste.ui

import androidx.core.content.UnusedAppRestrictionsConstants.API_30
import androidx.core.content.UnusedAppRestrictionsConstants.API_30_BACKPORT
import androidx.core.content.UnusedAppRestrictionsConstants.API_31
import androidx.core.content.UnusedAppRestrictionsConstants.DISABLED
import androidx.core.content.UnusedAppRestrictionsConstants.ERROR
import androidx.core.content.UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE
import org.junit.Assert.assertEquals
import org.junit.Test

class UnusedAppWarningTest {
    @Test
    fun warnsOnlyWhileAndroidMayPauseTheApp() {
        val expected = mapOf(
            ERROR to false,
            FEATURE_NOT_AVAILABLE to false,
            DISABLED to false,
            API_30_BACKPORT to true,
            API_30 to true,
            API_31 to true,
        )
        for ((status, warn) in expected) {
            assertEquals("status $status", warn, warnAboutUnusedAppRestrictions(status))
        }
    }

    @Test
    fun anUnknownStatusDoesNotWarn() {
        assertEquals(false, warnAboutUnusedAppRestrictions(99))
    }
}
