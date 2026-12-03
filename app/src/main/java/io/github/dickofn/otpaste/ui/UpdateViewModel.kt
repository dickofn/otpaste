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
import io.github.dickofn.otpaste.update.outranks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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

    // The download and the folder scan both touch cacheDir/updates; one at a time, so a scan's
    // cleanup never deletes the `.part` of a download in progress.
    private val disk = Mutex()

    var check: UpdateState? by mutableStateOf(null)
        private set
    var download: DownloadUi by mutableStateOf(DownloadUi.None)
        private set

    init {
        findDownloaded()
    }

    /**
     * The one automatic check per app start, and only when 24 h have passed since the last check
     * that got an answer. A failed or offline check is not counted, so the next start tries again.
     */
    fun autoCheck() {
        if (autoChecked) return
        autoChecked = true
        val last = prefs.lastUpdateCheckMillis
        val now = System.currentTimeMillis()
        if (last == 0L || now < last || now - last >= DAY_MILLIS) checkNow()
    }

    fun checkNow() {
        if (check == UpdateState.Checking || download is DownloadUi.Running) return
        // A failed download would otherwise hide this check's result.
        if (download == DownloadUi.Failed) download = DownloadUi.None
        check = UpdateState.Checking
        viewModelScope.launch {
            val result = UpdateChecker.check(BuildConfig.VERSION_NAME)
            if (result == UpdateState.UpToDate || result is UpdateState.Available) {
                prefs.lastUpdateCheckMillis = System.currentTimeMillis()
            }
            check = result
            if (result is UpdateState.Available) dropStaleApk(result)
        }
    }

    fun startDownload(available: UpdateState.Available) {
        if (download is DownloadUi.Running) return
        download = DownloadUi.Running(0)
        viewModelScope.launch {
            val apk = disk.withLock {
                ApkDownloader.download(getApplication(), available, BuildConfig.VERSION_NAME) { percent ->
                    download = DownloadUi.Running(percent)
                }
            }
            download = if (apk != null) DownloadUi.Ready(apk) else DownloadUi.Failed
        }
    }

    /** Installs the ready APK, or sends the user to allow "install unknown apps" first. */
    fun install(context: Context) {
        val apk = readyApk() ?: return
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

    private fun readyApk(): ReadyApk? =
        (download as? DownloadUi.Ready)?.apk ?: (download as? DownloadUi.NeedsPermission)?.apk

    /** A downloaded APK older than a version the check just found is no longer worth installing. */
    private suspend fun dropStaleApk(available: UpdateState.Available) {
        val apk = readyApk() ?: return
        if (!outranks(available.version, apk.version)) return
        download = DownloadUi.None
        disk.withLock { withContext(Dispatchers.IO) { ApkDownloader.discard(apk) } }
    }

    private fun findDownloaded() {
        viewModelScope.launch {
            val apk = disk.withLock {
                withContext(Dispatchers.IO) { ApkDownloader.findReady(getApplication(), BuildConfig.VERSION_NAME) }
            }
            // A download that started while the folder was read decides the state itself.
            if (download is DownloadUi.Running) return@launch
            val available = check as? UpdateState.Available
            if (apk != null && available != null && outranks(available.version, apk.version)) {
                disk.withLock { withContext(Dispatchers.IO) { ApkDownloader.discard(apk) } }
                if (readyApk() != null) download = DownloadUi.None
                return@launch
            }
            if (apk != null) {
                download = DownloadUi.Ready(apk)
            } else if (readyApk() != null) {
                download = DownloadUi.None
            }
        }
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
