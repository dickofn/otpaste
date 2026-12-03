package io.github.dickofn.otpaste.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.dickofn.otpaste.BuildConfig
import io.github.dickofn.otpaste.settings.Prefs
import io.github.dickofn.otpaste.update.ApkDownloader
import io.github.dickofn.otpaste.update.ApkInstaller
import io.github.dickofn.otpaste.update.ReadyApk
import io.github.dickofn.otpaste.update.UpdateChecker
import io.github.dickofn.otpaste.update.UpdateState
import kotlinx.coroutines.launch

/** What the download half of the update section is doing. */
sealed interface DownloadUi {
    data object None : DownloadUi
    data class Running(val percent: Int) : DownloadUi
    data object Failed : DownloadUi

    /** A complete APK is on disk and can be installed. */
    data class Ready(val apk: ReadyApk) : DownloadUi

    /** "Install unknown apps" is not allowed yet; the settings screen is open or about to be. */
    data class NeedsPermission(val apk: ReadyApk) : DownloadUi
}

/**
 * Holds the update state so it survives rotation and a language change (both recreate the
 * activity), which would otherwise cancel a running download.
 */
class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private var autoChecked = false

    var check: UpdateState? by mutableStateOf(null)
        private set
    var download: DownloadUi by mutableStateOf(DownloadUi.None)
        private set

    init {
        findDownloaded()
    }

    /** The one automatic check per app start, and only when 24 h have passed since the last. */
    fun autoCheck() {
        if (autoChecked) return
        autoChecked = true
        val last = prefs.lastUpdateCheckMillis
        val now = System.currentTimeMillis()
        if (last == 0L || now < last || now - last >= DAY_MILLIS) checkNow()
    }

    fun checkNow() {
        if (check == UpdateState.Checking || download is DownloadUi.Running) return
        check = UpdateState.Checking
        viewModelScope.launch {
            val result = UpdateChecker.check(BuildConfig.VERSION_NAME)
            prefs.lastUpdateCheckMillis = System.currentTimeMillis()
            check = result
        }
    }

    fun startDownload(available: UpdateState.Available) {
        if (download is DownloadUi.Running) return
        download = DownloadUi.Running(0)
        viewModelScope.launch {
            val apk = ApkDownloader.download(getApplication(), available) { percent ->
                download = DownloadUi.Running(percent)
            }
            download = if (apk != null) DownloadUi.Ready(apk) else DownloadUi.Failed
        }
    }

    /** Installs the ready APK, or sends the user to allow "install unknown apps" first. */
    fun install(context: Context) {
        val apk = (download as? DownloadUi.Ready)?.apk ?: (download as? DownloadUi.NeedsPermission)?.apk ?: return
        if (ApkInstaller.canInstall(context)) {
            ApkInstaller.install(context, apk.file)
        } else {
            download = DownloadUi.NeedsPermission(apk)
            ApkInstaller.openPermissionSettings(context)
        }
    }

    /**
     * Granting "install unknown apps" can kill the app, so on every resume a complete APK of a
     * newer version on disk is offered straight away.
     */
    fun onResume(context: Context) {
        val current = download
        if (current is DownloadUi.Running) return
        if (current is DownloadUi.NeedsPermission && !ApkInstaller.canInstall(context)) return
        findDownloaded()
    }

    private fun findDownloaded() {
        val apk = ApkDownloader.findReady(getApplication(), BuildConfig.VERSION_NAME)
        if (apk != null) {
            download = DownloadUi.Ready(apk)
        } else if (download is DownloadUi.Ready || download is DownloadUi.NeedsPermission) {
            download = DownloadUi.None
        }
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
