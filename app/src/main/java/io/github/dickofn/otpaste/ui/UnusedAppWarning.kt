package io.github.dickofn.otpaste.ui

import androidx.core.content.UnusedAppRestrictionsConstants

/**
 * True while Android may pause OTPaste for not being opened (revoke its permissions on 11+,
 * hibernate it on 12+ so no SMS broadcast reaches it). Users set the app up once and never open
 * it again, so this would silently stop all copying. ERROR, FEATURE_NOT_AVAILABLE and DISABLED
 * (and any status this code does not know) show nothing.
 */
fun warnAboutUnusedAppRestrictions(status: Int): Boolean = when (status) {
    UnusedAppRestrictionsConstants.API_30_BACKPORT,
    UnusedAppRestrictionsConstants.API_30,
    UnusedAppRestrictionsConstants.API_31,
    -> true
    else -> false
}
