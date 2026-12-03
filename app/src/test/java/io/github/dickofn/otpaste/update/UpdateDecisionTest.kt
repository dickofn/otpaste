package io.github.dickofn.otpaste.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateDecisionTest {
    private fun rel(tag: String, vararg assets: String, host: String = "https://github.com"): String {
        val list = assets.joinToString(",") {
            """{"name":"$it","size":100,"browser_download_url":"$host/dickofn/otpaste/releases/download/$tag/$it"}"""
        }
        return """{"tag_name":"$tag","assets":[$list]}"""
    }

    private fun failedReason(state: UpdateState): String = (state as UpdateState.Failed).reason

    /** A response with no `X-RateLimit-Reset` header. */
    private fun answer(installed: String, status: Int, body: String?): UpdateState =
        decide(installed, status, body, rateLimitReset = null, nowMillis = 1_700_000_000_000L)

    @Test
    fun sameOrOlderRemoteIsUpToDate() {
        assertEquals(UpdateState.UpToDate, answer("1.0.0", 200, rel("v1.0.0", "otpaste-1.0.0.apk")))
        assertEquals(UpdateState.UpToDate, answer("1.1.0", 200, rel("v1.0.0", "otpaste-1.0.0.apk")))
    }

    @Test
    fun newerRemoteIsAvailable() {
        val state = answer("1.0.0", 200, rel("v1.0.1", "otpaste-1.0.1.apk"))
        assertTrue(state is UpdateState.Available)
        state as UpdateState.Available
        assertEquals("1.0.1", state.version)
        assertEquals(100L, state.apkSize)
        assertTrue(state.apkUrl.startsWith("https://github.com/"))
    }

    @Test
    fun noApkIsFailedNeverUpToDate() {
        assertTrue(answer("1.0.0", 200, rel("v1.0.1")) is UpdateState.Failed)
        assertTrue(answer("1.0.0", 200, rel("v1.0.1", "notes.txt")) is UpdateState.Failed)
        assertEquals("no APK in release", failedReason(answer("1.0.0", 200, rel("v1.0.1"))))
        assertEquals("no APK in release", failedReason(answer("1.0.1", 200, rel("v1.0.1"))))
    }

    @Test
    fun badTagIsFailed() {
        assertEquals("bad version tag", failedReason(answer("1.0.0", 200, rel("nightly", "otpaste.apk"))))
    }

    @Test
    fun httpErrors() {
        assertEquals("HTTP 404", failedReason(answer("1.0.0", 404, null)))
        assertEquals("HTTP 500", failedReason(answer("1.0.0", 500, null)))
        assertEquals(UpdateState.RateLimited(null), answer("1.0.0", 403, null))
        assertEquals(UpdateState.RateLimited(null), answer("1.0.0", 429, null))
    }

    @Test
    fun rateLimitCarriesTheMinutesUntilReset() {
        val now = 1_700_000_000_000L // epoch millis
        val resetIn = { seconds: Long -> (now / 1000 + seconds).toString() }
        assertEquals(UpdateState.RateLimited(5), decide("1.0.0", 403, null, resetIn(300), now))
        assertEquals(UpdateState.RateLimited(5), decide("1.0.0", 429, null, resetIn(241), now))
        assertEquals(UpdateState.RateLimited(1), decide("1.0.0", 403, null, resetIn(10), now))
        assertEquals(UpdateState.RateLimited(60), decide("1.0.0", 403, null, resetIn(3600), now))
    }

    @Test
    fun resetMoreThanAnHourAwayGivesNoMinutes() {
        // GitHub's window is one hour, so more than that means the phone clock is off.
        val now = 1_700_000_000_000L
        val resetIn = { seconds: Long -> (now / 1000 + seconds).toString() }
        assertEquals(UpdateState.RateLimited(null), decide("1.0.0", 403, null, resetIn(3601), now))
        assertEquals(UpdateState.RateLimited(null), decide("1.0.0", 403, null, resetIn(3 * 3600), now))
    }

    @Test
    fun rateLimitResetInThePastIsAtLeastOneMinute() {
        val now = 1_700_000_000_000L
        assertEquals(UpdateState.RateLimited(1), decide("1.0.0", 403, null, (now / 1000 - 30).toString(), now))
    }

    @Test
    fun missingOrBadResetHeaderGivesNoMinutes() {
        val now = 1_700_000_000_000L
        assertEquals(UpdateState.RateLimited(null), decide("1.0.0", 403, null, null, now))
        assertEquals(UpdateState.RateLimited(null), decide("1.0.0", 403, null, "soon", now))
        assertEquals(UpdateState.RateLimited(null), decide("1.0.0", 403, null, "", now))
    }

    @Test
    fun unparseableBodyIsFailed() {
        assertEquals("bad response", failedReason(answer("1.0.0", 200, "not json")))
        assertEquals("bad response", failedReason(answer("1.0.0", 200, null)))
        assertEquals("bad response", failedReason(answer("1.0.0", 200, """{"assets":[]}""")))
    }

    @Test
    fun assetMustBeOnGithub() {
        val body = rel("v1.0.1", "otpaste-1.0.1.apk", host = "http://evil.example")
        assertEquals("bad asset url", failedReason(answer("1.0.0", 200, body)))
    }

    @Test
    fun assetMustBeInThisReposReleases() {
        val otherRepo = """{"tag_name":"v1.0.1","assets":[{"name":"otpaste-1.0.1.apk","size":100,""" +
            """"browser_download_url":"https://github.com/someone/else/releases/download/v1.0.1/otpaste-1.0.1.apk"}]}"""
        assertEquals("bad asset url", failedReason(answer("1.0.0", 200, otherRepo)))
        val notADownload = """{"tag_name":"v1.0.1","assets":[{"name":"otpaste-1.0.1.apk","size":100,""" +
            """"browser_download_url":"https://github.com/dickofn/otpaste/blob/main/otpaste-1.0.1.apk"}]}"""
        assertEquals("bad asset url", failedReason(answer("1.0.0", 200, notADownload)))
    }

    @Test
    fun tagWithSpacesGivesACleanVersion() {
        val state = answer("1.0.0", 200, rel(" v1.0.1 ", "otpaste-1.0.1.apk"))
        assertEquals("1.0.1", (state as UpdateState.Available).version)
    }

    @Test
    fun userAgentNamesOnlyTheApp() {
        assertEquals("OTPaste/1.2.3", userAgent("1.2.3"))
    }

    @Test
    fun stableReleaseIsNewerThanItsPreRelease() {
        val state = answer("1.0.1-rc1", 200, rel("v1.0.1", "otpaste-1.0.1.apk"))
        assertEquals("1.0.1", (state as UpdateState.Available).version)
        assertEquals(UpdateState.UpToDate, answer("1.0.1", 200, rel("v1.0.1-rc1", "otpaste-1.0.1-rc1.apk")))
    }

    @Test
    fun devBuildCountsAsZero() {
        assertTrue(answer("0.0.0-dev", 200, rel("v1.0.0", "otpaste-1.0.0.apk")) is UpdateState.Available)
        assertTrue(answer("garbage", 200, rel("v0.0.1", "otpaste-0.0.1.apk")) is UpdateState.Available)
    }
}
