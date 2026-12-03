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
    @Test fun `field names followed by a colon are never a code`() {
        assertNull(OtpExtractor.extract("Kode OTP. Ref: 20931"))
        assertNull(OtpExtractor.extract("Kode OTP. Kartu: 4410"))
        assertNull(OtpExtractor.extract("Kode OTP. Hub: 1500090"))
        assertNull(OtpExtractor.extract("Kode OTP. Telp: 1500888"))
        assertNull(OtpExtractor.extract("Kode OTP. No.: 12345678"))
    }
    @Test fun `tail of a space-grouped number is not a code`() {
        assertNull(OtpExtractor.extract("Jangan berikan kode OTP. Hubungi 0812 3456 7890"))
        assertNull(OtpExtractor.extract("kode 12 3456"))
        assertNull(OtpExtractor.extract("kode 4567 890"))
        assertNull(OtpExtractor.extract("kode 12 34567"))
        assertNull(OtpExtractor.extract("kode 34567 890"))
        // Accepted cost of the 3+3 guard: a 3+3 code one space before a 3-digit number is lost.
        assertNull(OtpExtractor.extract("Kode OTP 731 204 100 detik"))
    }
    @Test fun `a code next to a short number survives`() {
        assertEquals("123456", OtpExtractor.extract("Kode OTP 123456 5 menit"))
        assertEquals("123456", OtpExtractor.extract("Berlaku 5 menit. Kode OTP 123456 15 detik"))
        assertEquals("731204", OtpExtractor.extract("Kode 731 204 berlaku 5 menit"))
    }
    @Test fun `a dash or slash marks a year only after a digit or a month`() {
        assertEquals("2041", OtpExtractor.extract("Kode OTP AB-2041"))
        assertEquals("2041", OtpExtractor.extract("Kode OTP AB/2041"))
        assertNull(OtpExtractor.extract("Password diubah 12/2026"))
        assertNull(OtpExtractor.extract("Password diubah 02/12/2026"))
        assertNull(OtpExtractor.extract("Password diubah 02-Dec-2026"))
        assertNull(OtpExtractor.extract("Password diubah Dec/2026"))
        assertNull(OtpExtractor.extract("Password diubah 2 Desember 2026"))
    }
    @Test fun `a 3+3 phone number after a phone context is not a code`() {
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi (021) 500 888"))
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi (021) 500-888"))
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi (021) 5008888"))
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi 500 888"))
        assertNull(OtpExtractor.extract("Kode OTP. Telp 500-888"))
        assertEquals("731204", OtpExtractor.extract("Kode OTP 731 204"))
        assertEquals("731204", OtpExtractor.extract("Kode (OTP) 731 204"))
    }
    @Test fun `an area code in parentheses is not a code`() {
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi (0361) 223 344"))
        assertNull(OtpExtractor.extract("Kode OTP. Hub (0274) 512 345"))
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi (+6221) 500 888"))
        assertEquals("4829", OtpExtractor.extract("Kode OTP Anda (4829) berlaku 5 menit"))
        assertEquals("4829", OtpExtractor.extract("Kode OTP Anda: (4829)"))
        assertEquals("482913", OtpExtractor.extract("Kode OTP (482913) 100 detik"))
    }
    @Test fun `3+3 groups inside a longer number are not a code`() {
        assertNull(OtpExtractor.extract("Jangan berikan kode OTP. Hubungi CS 021 500 888"))
        assertNull(OtpExtractor.extract("Kode OTP. CS 0812 345 678"))
        assertEquals("731204", OtpExtractor.extract("Kode OTP 731 204"))
        assertEquals("731204", OtpExtractor.extract("Kode 731 204 berlaku 5 menit"))
        assertEquals("731204", OtpExtractor.extract("Kode (OTP) 731 204"))
        assertEquals("731204", OtpExtractor.extract("10:42 731 204 adalah kode OTP"))
    }
    @Test fun `a number in a link path is not a code`() {
        assertNull(OtpExtractor.extract("Kode OTP ada di link s.id/2041"))
        assertNull(OtpExtractor.extract("Kode verifikasi: tsel.me/2041"))
        assertEquals("2041", OtpExtractor.extract("Kode OTP AB/2041"))
        assertEquals("482913", OtpExtractor.extract("OTP/482913"))
        assertEquals("1234", OtpExtractor.extract("kode/1234"))
        assertEquals("482913", OtpExtractor.extract("Kode OTP 482913 https://bank.co.id/v/2041"))
        assertEquals("482913", OtpExtractor.extract("Info: s.id/bank\n482913 adalah kode OTP"))
    }
    @Test fun `a number grouped with no-break spaces is not a code`() {
        assertNull(OtpExtractor.extract("Kode OTP. Hubungi 0812\u00a03456\u00a07890"))
        assertNull(OtpExtractor.extract("kode 12\u00a03456"))
        assertNull(OtpExtractor.extract("kode 4567\u202f890"))
    }
    @Test fun `field names with a spaced colon or a bare period are never a code`() {
        assertNull(OtpExtractor.extract("Kode OTP. Hub : 1500090"))
        assertNull(OtpExtractor.extract("Kode OTP. Ref. 20931"))
        assertNull(OtpExtractor.extract("Kode OTP. Ref.: 20931"))
        assertNull(OtpExtractor.extract("Kode OTP. No. : 12345678"))
        assertEquals("482913", OtpExtractor.extract("Kode OTP : 482913"))
        assertEquals("482913", OtpExtractor.extract("Kode OTP 482913. Ref. 20931"))
    }
    @Test fun `a bare period counts only after ref, rek, no, tel and telp`() {
        assertNull(OtpExtractor.extract("Kode OTP. Rek. 12345678"))
        assertNull(OtpExtractor.extract("Kode OTP. No. 12345678"))
        assertNull(OtpExtractor.extract("Kode OTP. Tel. 1500888"))
        assertNull(OtpExtractor.extract("Kode OTP. Telp. 1500888"))
        assertNull(OtpExtractor.extract("Kode OTP. Hub.: 1500090"))
        assertNull(OtpExtractor.extract("Jangan berikan kode OTP ke siapapun. Info hub. 14017"))
        assertEquals("482913", OtpExtractor.extract("Jangan berikan ke siapa pun via WA. 482913 adalah kode OTP"))
        assertEquals("482913", OtpExtractor.extract("Kode dikirim ke kartu. 482913 adalah OTP"))
        assertEquals("482913", OtpExtractor.extract("Tanya info. 482913 adalah kode OTP"))
    }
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
