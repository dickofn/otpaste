package io.github.dickofn.otpaste.update

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val RELEASES_URL = "https://api.github.com/repos/dickofn/otpaste/releases/latest"

private const val ASSET_PREFIX = "https://github.com/"

sealed interface UpdateState {
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: String, val apkUrl: String, val apkSize: Long) : UpdateState
    data object Offline : UpdateState
    data object RateLimited : UpdateState

    /** [reason] is a short untranslated string such as `HTTP 404` or `no APK in release`. */
    data class Failed(val reason: String) : UpdateState
}

/**
 * Turns one GitHub response into a state. Anything that is not a clear "newer APK" or a clear
 * "same or older, and an APK exists" is Failed, so a 404 or an empty release never reads as
 * "up to date".
 */
fun decide(installed: String, httpStatus: Int, body: String?): UpdateState {
    if (httpStatus == 403 || httpStatus == 429) return UpdateState.RateLimited
    if (httpStatus != 200) return UpdateState.Failed("HTTP $httpStatus")
    val release = body?.let { ReleaseParser.parse(it) } ?: return UpdateState.Failed("bad response")
    val remote = Semver.parse(release.tag) ?: return UpdateState.Failed("bad version tag")
    val apkUrl = release.apkUrl
    if (release.apkName == null || apkUrl == null) return UpdateState.Failed("no APK in release")
    if (!apkUrl.startsWith(ASSET_PREFIX)) return UpdateState.Failed("bad asset url")
    val local = Semver.parse(installed) ?: Semver(0, 0, 0)
    return if (remote <= local) {
        UpdateState.UpToDate
    } else {
        UpdateState.Available(release.tag.removePrefix("v"), apkUrl, release.apkSize)
    }
}

object UpdateChecker {
    private const val TIMEOUT_MS = 10_000

    suspend fun check(installed: String): UpdateState = withContext(Dispatchers.IO) {
        try {
            val connection = URL(RELEASES_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                val status = connection.responseCode
                val body = if (status == 200) connection.inputStream.bufferedReader().use { it.readText() } else null
                decide(installed, status, body)
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            // DNS failure, refused or timed-out connect, a dropped link: all "no connection".
            UpdateState.Offline
        }
    }
}
