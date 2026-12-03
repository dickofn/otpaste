package io.github.dickofn.otpaste.sms

import io.github.dickofn.otpaste.detect.OtpExtractor
import org.junit.Assert.assertEquals
import org.junit.Test

class SmsPartsTest {
    @Test
    fun joinsPartsInOrderWithoutSeparator() {
        val body = SmsParts.join(listOf("Kode OTP 12", "3456 berlaku"))
        assertEquals("Kode OTP 123456 berlaku", body)
        assertEquals("123456", OtpExtractor.extract(body))
    }

    @Test
    fun skipsNullParts() {
        assertEquals("a", SmsParts.join(listOf(null, "a", null)))
    }

    @Test
    fun emptyListGivesEmptyString() {
        assertEquals("", SmsParts.join(emptyList()))
    }
}
