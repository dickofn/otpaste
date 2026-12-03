package io.github.dickofn.otpaste.detect

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpExtractorTest {
    private val corpus = JSONArray(javaClass.getResource("/sms-corpus.json")!!.readText())

    @Test fun `every corpus entry gives its expected code`() {
        val failures = (0 until corpus.length()).map { corpus.getJSONObject(it) }.mapNotNull { e ->
            val expected = if (e.isNull("expected")) null else e.getString("expected")
            val got = OtpExtractor.extract(e.getString("body"))
            if (got == expected) null else "${e.getString("label")}: expected $expected, got $got"
        }
        assertEquals(emptyList<String>(), failures)
    }
    @Test fun `code after a colon is not mistaken for a clock time`() =
        assertEquals("915274", OtpExtractor.extract("Kode OTP:915274 No Kartu 4410"))
    @Test fun `a clock time is not a candidate`() =
        assertNull(OtpExtractor.extract("Kode berlaku sampai 19:2630"))
    @Test fun `six digits beats four on a near tie`() =
        assertEquals("482913", OtpExtractor.extract("PIN 4829 atau kode 482913"))
    @Test fun `tail of a dashed phone number is not a code`() =
        assertNull(OtpExtractor.extract("Jangan berikan kode OTP. Hubungi 0812-3456-7890"))
    @Test fun `exclusion words only count as whole words`() {
        assertEquals("123456", OtpExtractor.extract("Kode OTP Domino 123456"))
        assertEquals("482913", OtpExtractor.extract("Kode OTP utk sewa 482913"))
    }
    @Test fun `pin next to a Chinese character still counts`() =
        assertEquals("1234", OtpExtractor.extract("您的PIN码是1234"))
    @Test fun `whitespace only`() = assertNull(OtpExtractor.extract("   \n "))
    @Test fun `a very long body returns quickly`() {
        val body = "kode ".repeat(20_000) + "123456"
        val start = System.nanoTime()
        assertEquals("123456", OtpExtractor.extract(body))
        assertTrue((System.nanoTime() - start) / 1_000_000 < 2_000)
    }
}
