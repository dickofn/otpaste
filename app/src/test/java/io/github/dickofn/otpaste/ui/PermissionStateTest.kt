package io.github.dickofn.otpaste.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStateTest {
    @Test
    fun readyWhenBothPermissionsAreHeld() {
        assertTrue(PermissionState(sms = true, notifications = true, smsRequestDeniedSilently = false).ready)
    }

    @Test
    fun notReadyWhenEitherIsMissing() {
        assertFalse(PermissionState(true, false, false).ready)
        assertFalse(PermissionState(false, true, false).ready)
        assertFalse(PermissionState(false, false, false).ready)
    }

    @Test
    fun stepsLeftCountsMissingPermissions() {
        assertEquals(0, PermissionState(true, true, false).stepsLeft)
        assertEquals(1, PermissionState(true, false, false).stepsLeft)
        assertEquals(1, PermissionState(false, true, false).stepsLeft)
        assertEquals(2, PermissionState(false, false, false).stepsLeft)
    }

    @Test
    fun restrictedHelpOnlyAfterASilentDenialWhileSmsIsMissing() {
        for (sms in listOf(true, false)) {
            for (notifications in listOf(true, false)) {
                for (silent in listOf(true, false)) {
                    val state = PermissionState(sms, notifications, silent)
                    assertEquals(state.toString(), !sms && silent, state.showRestrictedHelp)
                }
            }
        }
    }

    @Test
    fun notificationFixOnAndroid13AndLater() {
        val sdk = 33
        assertEquals(NotificationFix.None, notificationFix(sdk, true, false, true, false))
        assertEquals(NotificationFix.RequestPermission, notificationFix(sdk, false, false, false, false))
        assertEquals(NotificationFix.AppSettings, notificationFix(sdk, false, true, false, false))
        assertEquals(NotificationFix.AppSettings, notificationFix(sdk, true, false, false, false))
        assertEquals(NotificationFix.ChannelSettings, notificationFix(sdk, true, false, true, true))
    }

    @Test
    fun notificationFixBelowAndroid13IgnoresThePermission() {
        val sdk = 31
        assertEquals(NotificationFix.None, notificationFix(sdk, false, false, true, false))
        assertEquals(NotificationFix.AppSettings, notificationFix(sdk, false, false, false, false))
        assertEquals(NotificationFix.ChannelSettings, notificationFix(sdk, false, false, true, true))
    }
}
