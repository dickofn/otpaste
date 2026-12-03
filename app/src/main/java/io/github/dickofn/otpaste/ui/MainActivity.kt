package io.github.dickofn.otpaste.ui

import android.Manifest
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
import androidx.core.content.ContextCompat
import io.github.dickofn.otpaste.R
import io.github.dickofn.otpaste.settings.AppLocale
import io.github.dickofn.otpaste.settings.Prefs

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs

    private var smsDeniedSilently = false
    private var notificationsDeniedSilently = false

    private var permissions by mutableStateOf(PermissionState(false, false, false))
    private var notificationMinutes by mutableIntStateOf(Prefs.DEFAULT_NOTIFICATION_MINUTES)
    private var clipboardClearMinutes by mutableIntStateOf(Prefs.DEFAULT_CLIPBOARD_CLEAR_MINUTES)

    private val smsRequest = registerForActivityResult(RequestPermission()) { granted ->
        // Spec 4.3: denied without a rationale means the dialog can no longer help (restricted
        // settings on a sideloaded APK, or "don't ask again"), so App info is the way forward.
        smsDeniedSilently = !granted && !shouldShowRequestPermissionRationale(Manifest.permission.RECEIVE_SMS)
        refreshPermissions()
    }

    private val notificationRequest = registerForActivityResult(RequestPermission()) { granted ->
        notificationsDeniedSilently = !granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        refreshPermissions()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        notificationMinutes = prefs.notificationMinutes
        clipboardClearMinutes = prefs.clipboardClearMinutes
        // Only these two flags are kept across a rotation; nothing about a message is.
        smsDeniedSilently = savedInstanceState?.getBoolean(KEY_SMS_SILENT) ?: false
        notificationsDeniedSilently = savedInstanceState?.getBoolean(KEY_NOTIF_SILENT) ?: false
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
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SMS_SILENT, smsDeniedSilently)
        outState.putBoolean(KEY_NOTIF_SILENT, notificationsDeniedSilently)
    }

    private fun refreshPermissions() {
        val sms = granted(Manifest.permission.RECEIVE_SMS)
        if (sms) smsDeniedSilently = false
        val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            granted(Manifest.permission.POST_NOTIFICATIONS)
        if (notifications) notificationsDeniedSilently = false
        permissions = PermissionState(sms, notifications, smsDeniedSilently)
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    /**
     * Once the notification dialog will no longer show, the Allow button opens the app's
     * notification settings instead of doing nothing.
     */
    private fun allowNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (notificationsDeniedSilently) {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        } else {
            notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openAppInfo() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
        )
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

    private companion object {
        const val KEY_SMS_SILENT = "sms_denied_silently"
        const val KEY_NOTIF_SILENT = "notifications_denied_silently"
    }
}
