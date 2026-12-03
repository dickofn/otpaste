package io.github.dickofn.otpaste.update

import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val RELEASES_URL = "https://api.github.com/repos/dickofn/otpaste/releases/latest"

/** Only this repo's own release downloads are accepted, not any github.com URL. */
private const val ASSET_PREFIX = "https://github.com/dickofn/otpaste/releases/download/"

/**
 * Sent on every request instead of the default Dalvik one, which names the phone model and
 * Android build. [appVersion] is passed in so this stays testable on the JVM.
 */
fun userAgent(appVersion: String): String = "OTPaste/$appVersion"

sealed interface UpdateState {
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: String, val apkUrl: String, val apkSize: Long) : UpdateState
    data object Offline : UpdateState
    /** [minutes] until GitHub lifts the limit, when the response said; otherwise null. */
    data class RateLimited(val minutes: Int?) : UpdateState

    /** [reason] is a short untranslated string such as `HTTP 404` or `no APK in release`. */
    data class Failed(val reason: String) : UpdateState
}

/**
 * Turns one GitHub response into a state. Anything that is not a clear "newer APK" or a clear
 * "same or older, and an APK exists" is Failed, so a 404 or an empty release never reads as
 * "up to date". [rateLimitReset] is the raw `X-RateLimit-Reset` header (epoch seconds) of a 403
 * or 429, and [nowMillis] the current time, both passed in so this stays pure.
 */
fun decide(
    installed: String,
    httpStatus: Int,
    body: String?,
    rateLimitReset: String?,
    nowMillis: Long,
): UpdateState {
    if (httpStatus == 403 || httpStatus == 429) {
        return UpdateState.RateLimited(minutesUntilReset(rateLimitReset, nowMillis))
    }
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
        UpdateState.Available(release.tag.trim().removePrefix("v"), apkUrl, release.apkSize)
    }
}

/**
 * Whole minutes from [nowMillis] until the epoch-seconds [reset], rounded up, at least 1. GitHub's
 * window is one hour, so more than 60 means the phone clock is off: null, the generic message.
 */
private fun minutesUntilReset(reset: String?, nowMillis: Long): Int? {
    val resetSeconds = reset?.trim()?.toLongOrNull() ?: return null
    val leftMillis = resetSeconds * 1000 - nowMillis
    val minutes = ((leftMillis + 59_999) / 60_000).coerceAtLeast(1L)
    return if (minutes > MAX_RESET_MINUTES) null else minutes.toInt()
}

private const val MAX_RESET_MINUTES = 60L

/**
 * Maps a failed request to a state. Only "could not reach GitHub" is Offline: DNS, a refused or
 * unroutable connect, or a timeout before any response arrived. A TLS failure (often a wrong
 * phone clock) and anything after the response started are Failed, so the user is not told
 * "no connection" while online.
 */
fun stateForFailure(error: IOException, responded: Boolean): UpdateState = when {
    error is SSLException -> UpdateState.Failed("TLS error")
    error is UnknownHostException || error is ConnectException || error is NoRouteToHostException ->
        UpdateState.Offline
    error is SocketTimeoutException && !responded -> UpdateState.Offline
    else -> UpdateState.Failed("network error")
}

object UpdateChecker {
    private const val TIMEOUT_MS = 10_000

    suspend fun check(installed: String): UpdateState = withContext(Dispatchers.IO) {
        var responded = false
        try {
            val connection = URL(RELEASES_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", userAgent(installed))
                val status = connection.responseCode
                responded = true
                val body = if (status == 200) connection.inputStream.bufferedReader().use { it.readText() } else null
                val reset = connection.getHeaderField("X-RateLimit-Reset")
                decide(installed, status, body, reset, System.currentTimeMillis())
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            stateForFailure(e, responded)
        }
    }
}
