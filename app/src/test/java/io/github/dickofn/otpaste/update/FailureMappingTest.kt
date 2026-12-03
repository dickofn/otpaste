package io.github.dickofn.otpaste.update

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Test

class FailureMappingTest {
    @Test
    fun dnsAndConnectFailuresAreOffline() {
        assertEquals(UpdateState.Offline, stateForFailure(UnknownHostException("api.github.com"), false))
        assertEquals(UpdateState.Offline, stateForFailure(ConnectException("refused"), false))
        assertEquals(UpdateState.Offline, stateForFailure(NoRouteToHostException("no route"), false))
    }

    @Test
    fun timeoutIsOfflineOnlyBeforeTheResponse() {
        assertEquals(UpdateState.Offline, stateForFailure(SocketTimeoutException("connect"), false))
        assertEquals(UpdateState.Failed("network error"), stateForFailure(SocketTimeoutException("read"), true))
    }

    @Test
    fun tlsFailureIsFailedNotOffline() {
        assertEquals(UpdateState.Failed("TLS error"), stateForFailure(SSLHandshakeException("bad cert"), false))
    }

    @Test
    fun anyOtherIoErrorIsNetworkError() {
        assertEquals(UpdateState.Failed("network error"), stateForFailure(IOException("reset"), false))
        assertEquals(UpdateState.Failed("network error"), stateForFailure(IOException("reset"), true))
    }
}
