package io.github.dickofn.otpaste.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.PackageManagerCompat
import io.github.dickofn.otpaste.R
import io.github.dickofn.otpaste.settings.AppLocale
import io.github.dickofn.otpaste.settings.Prefs
import io.github.dickofn.otpaste.sms.CodeNotifier

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs

    private var permissions by mutableStateOf(PermissionState(false, false, false))
    private var notificationNeed = NotificationFix.RequestPermission
    private var unusedRestricted by mutableStateOf(false)
    private var unusedStatusRequest = 0
    private var notificationMinutes by mutableIntStateOf(Prefs.DEFAULT_NOTIFICATION_MINUTES)
    private var clipboardClearMinutes by mutableIntStateOf(Prefs.DEFAULT_CLIPBOARD_CLEAR_MINUTES)

    private val smsRequest = registerForActivityResult(RequestPermission()) { granted ->
        // Spec 4.3: denied without a rationale means the dialog can no longer help (restricted
        // settings on a sideloaded APK, or "don't ask again"), so App info is the way forward.
        // Kept in Prefs, so after process death the help still shows without another denial.
        prefs.smsDeniedSilently = !granted && !shouldShowRequestPermissionRationale(Manifest.permission.RECEIVE_SMS)
        refreshPermissions()
    }

    private val notificationRequest = registerForActivityResult(RequestPermission()) { granted ->
        // Kept in Prefs, so in a fresh process the first Allow tap opens the notification settings
        // instead of a request that Android denies at once.
        prefs.notificationsDeniedSilently = !granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        refreshPermissions()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The tryout field can hold a pasted SMS; keep it out of the recents thumbnail. Not
        // FLAG_SECURE, which would also block the user's own screenshots.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        prefs = Prefs(this)
        notificationMinutes = prefs.notificationMinutes
        clipboardClearMinutes = prefs.clipboardClearMinutes
        refreshPermissions()

        setContent {
            OtpasteTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(stringResource(R.string.app_name)) },
                            actions = { LanguageButton(currentLanguageTag(), ::pickLanguage) },
                        )
                    },
                ) { inner ->
                    val body = Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .consumeWindowInsets(inner)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)
                    if (permissions.ready) {
                        Box(body) {
                            HomeScreen(
                                showUnusedWarning = unusedRestricted,
                                onOpenUnusedSettings = ::openUnusedAppSettings,
                                notificationMinutes = notificationMinutes,
                                onNotificationMinutes = {
                                    prefs.notificationMinutes = it
                                    notificationMinutes = it
                                },
                                clipboardClearMinutes = clipboardClearMinutes,
                                onClipboardClearMinutes = {
                                    prefs.clipboardClearMinutes = it
                                    clipboardClearMinutes = it
                                },
                            )
                        }
                    } else {
                        Box(body) {
                            SetupScreen(
                                state = permissions,
                                onAllowSms = { smsRequest.launch(Manifest.permission.RECEIVE_SMS) },
                                onAllowNotifications = ::allowNotifications,
                                onOpenAppInfo = ::openAppInfo,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        refreshUnusedAppRestrictions()
    }

    private fun refreshPermissions() {
        val sms = granted(Manifest.permission.RECEIVE_SMS)
        if (sms && prefs.smsDeniedSilently) prefs.smsDeniedSilently = false
        val manager = NotificationManagerCompat.from(this)
        val channel = manager.getNotificationChannelCompat(CodeNotifier.CHANNEL_ID)
        notificationNeed = notificationFix(
            sdk = Build.VERSION.SDK_INT,
            permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                granted(Manifest.permission.POST_NOTIFICATIONS),
            deniedSilently = prefs.notificationsDeniedSilently,
            appEnabled = manager.areNotificationsEnabled(),
            channelBlocked = channel != null && channel.importance == NotificationManagerCompat.IMPORTANCE_NONE,
        )
        val notifications = notificationNeed == NotificationFix.None
        if (notifications && prefs.notificationsDeniedSilently) prefs.notificationsDeniedSilently = false
        permissions = PermissionState(sms, notifications, prefs.smsDeniedSilently)
    }

    /**
     * Android 11+ can pause an app that has not been opened for months, and OTPaste is set up once
     * and then left alone. The status comes back asynchronously; it is read again on every resume,
     * so turning the setting off clears the warning on return. Only the latest request's answer
     * counts: an older one that finishes last would otherwise bring back a stale warning.
     */
    private fun refreshUnusedAppRestrictions() {
        val request = ++unusedStatusRequest
        val future = PackageManagerCompat.getUnusedAppRestrictionsStatus(this)
        future.addListener(
            {
                if (request != unusedStatusRequest) return@addListener
                unusedRestricted = try {
                    warnAboutUnusedAppRestrictions(future.get())
                } catch (_: Exception) {
                    false
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    private fun openUnusedAppSettings() {
        startSafely(IntentCompat.createManageUnusedAppRestrictionsIntent(this, packageName))
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    /**
     * Asks for the permission while the dialog can still show. Otherwise (the dialog will no longer
     * show, notifications are off for the app, or the codes channel is blocked) the Allow button
     * opens the matching settings screen instead of doing nothing.
     */
    private fun allowNotifications() {
        when (notificationNeed) {
            NotificationFix.None -> Unit
            NotificationFix.RequestPermission ->
                // notificationFix gives this only on Android 13+; the check is for lint and safety.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            NotificationFix.AppSettings -> startSafely(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
            NotificationFix.ChannelSettings -> startSafely(
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, CodeNotifier.CHANNEL_ID),
            )
        }
    }

    /** In its own task, so the launcher icon does not show App info while it is open. */
    private fun openAppInfo() {
        startSafely(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun startSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // No such settings screen on this phone; nothing more the app can do.
        }
    }

    /**
     * The language in effect, read from AppCompat so a choice made in system Settings shows here
     * too. Indonesian can come back under its legacy code "in".
     */
    private fun currentLanguageTag(): String? {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return null
        return when (val language = locales[0]?.language) {
            "in", "id" -> "id"
            "en", "zh" -> language
            else -> null
        }
    }

    private fun pickLanguage(tag: String?) {
        prefs.languageTag = tag
        AppLocale.apply(tag) // AppCompat recreates the activity in the new language.
    }
}
