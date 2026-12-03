package io.github.dickofn.otpaste.detect

/**
 * Finds the one-time code in an SMS body. Pure Kotlin, no android.* imports.
 *
 * Patterns use [0-9] and [A-Za-z] only, never \d, \w or \b: Android's ICU regex engine
 * treats those as Unicode-aware, the JVM does not, so they would behave differently on
 * the phone than in the unit tests. See spec section 5.
 */
object OtpExtractor {
    private val CODE_WORD = Regex(
        "otp|kode|code|verifi|(?<![A-Za-z])pin(?![A-Za-z])|token|passcode|" +
            "password|sandi|otentikasi|autentikasi|验证码|校验码|动态码|动态密码|确认码",
        RegexOption.IGNORE_CASE,
    )

    // Explicit whitespace set instead of \s: ICU's \s includes NBSP and other Unicode
    // spaces, the JVM's does not. Listing them keeps both engines in agreement.
    // Members: space, tab, LF, VT, FF, CR, NBSP, U+1680, U+2000..U+200A, U+2028, U+2029,
    // U+202F, U+205F, U+3000.
    private const val SPACE =
        "[ \t\n\u000B\u000C\r\u00A0\u1680\u2000-\u200A\u2028\u2029\u202F\u205F\u3000]"

    // A 4- or 5-digit run is not a code inside a space-grouped number (phone groups are 3 to 4
    // digits): not after a digit and one space, and not before one space and 3 more digits
    // (`0812 3456 7890`, `123 4567`; any SPACE member counts, NBSP included). A 6-to-8-digit run
    // is never rejected for that, so a code one space from a time, a date or a count still counts
    // (`10:42 482913`, `482913 100 detik`). A 3+3 pair is not a code when 3 digits and a space come
    // before it or a space and 3 digits follow it (`021 500 888`, `0812 345 678`); `10:42 731 204`
    // still counts. A `/` blocks a run only after a digit (`02/12/2026`), so `AB/2041` is still a
    // code.
    private val CANDIDATE = Regex(
        "(?<![0-9.,]|[0-9][:/-])(" +
            "(?<![0-9]{3}$SPACE)[0-9]{3}[ -][0-9]{3}(?!$SPACE[0-9]{3})|" +
            "[0-9]{6,8}|" +
            "(?<![0-9]$SPACE)[0-9]{4,5}(?!$SPACE[0-9]{3}))" +
            "(?![0-9:/]|[.,-][0-9])",
    )

    private val MONEY = Regex(
        "(?<![A-Za-z])(rp|idr|usd|sgd|myr|\\$)\\.?$SPACE*$",
        RegexOption.IGNORE_CASE,
    )

    // A field name, bare or followed by a colon (an optional period and spaces may come before
    // the colon: `Rek:`, `No.: `, `Hub : `). A period alone counts only after the abbreviations
    // written that way before a number (`Ref. `, `No. `, `Telp. `, `hub. `), so a sentence that ends in a
    // field word (`via WA. 482913`) does not hide the code after it.
    private val NOT_CODE = Regex(
        "(?<![A-Za-z])((call|hub|hubungi|telp|tel|wa|info|rek|rekening|ref|" +
            "kartu|card|no)(\\.?$SPACE*:)?|(ref|rek|no|telp|tel|hub)\\.)$SPACE*$",
        RegexOption.IGNORE_CASE,
    )

    // An area code in parentheses (`(021) `, `(+62) `) means the number after it is a phone number,
    // and a 4-digit area code is not a code either: a 4-digit candidate right after `(` or `(+` is
    // skipped when `)` and a 3-digit group follow it (`(0361) 223 344`), but not in
    // `(4829) berlaku`.
    private val AREA_CODE = Regex("\\([+]?[0-9]{2,4}\\)$SPACE*$")
    private val AREA_CODE_OPEN = Regex("\\([+]?$")
    private val AREA_CODE_CLOSE = Regex("^\\)$SPACE*[0-9]{3}")

    // A number in a link path (`s.id/2041`, `bank.co.id/v/2041`): a domain, `/`, then path
    // characters up to the candidate. Tested on a longer window than `before` so a deep path
    // still reaches its domain. Anchored with `\z`, since `$` also matches before a final line
    // break and would hide a code at the start of the next line.
    private val URL_PATH = Regex("[A-Za-z0-9]\\.[A-Za-z]{2,}/[A-Za-z0-9._~/-]*\\z")

    // A bare `-` or `/` marks a date only after a digit or a month name (`02-Dec-`, `02/12/`),
    // so `AB-2041` is still a code.
    private val YEAR_CTX = Regex(
        "((jan|feb|mar|apr|mei|may|jun|jul|agu|aug|sep|okt|oct|nov|des|dec)[A-Za-z]*[-/]?|[0-9][-/])$SPACE*$",
        RegexOption.IGNORE_CASE,
    )

    private const val BEFORE_CHARS = 14
    private const val URL_CHARS = 64
    private const val AFTER_CHARS = 8

    fun extract(body: String): String? {
        // Start indices of every code word, ascending (findAll goes left to right).
        val wordStarts = CODE_WORD.findAll(body).map { it.range.first }.toList().toIntArray()
        if (wordStarts.isEmpty()) return null

        var bestScore = Int.MIN_VALUE
        var best: String? = null
        for (m in CANDIDATE.findAll(body)) {
            val start = m.range.first
            val value = m.groupValues[1]
            val before = body.substring(maxOf(0, start - BEFORE_CHARS), start)

            if (MONEY.containsMatchIn(before)) continue
            if (NOT_CODE.containsMatchIn(before)) continue
            if (AREA_CODE.containsMatchIn(before)) continue
            if (value.length == 4 && AREA_CODE_OPEN.containsMatchIn(before)) {
                val end = m.range.last + 1
                val after = body.substring(end, minOf(body.length, end + AFTER_CHARS))
                if (AREA_CODE_CLOSE.containsMatchIn(after)) continue
            }
            if (URL_PATH.containsMatchIn(body.substring(maxOf(0, start - URL_CHARS), start))) continue
            if (value.length == 4) {
                val year = value.toInt()
                if (year in 1900..2099 && YEAR_CTX.containsMatchIn(before)) continue
            }

            val digits = value.replace(" ", "").replace("-", "")
            val score = 1000 - nearestDistance(wordStarts, start) + (if (digits.length == 6) 10 else 0)
            if (score > bestScore) { // strictly greater: the earliest candidate wins a tie
                bestScore = score
                best = digits
            }
        }
        return best
    }

    /** Distance from [pos] to the closest value in the ascending, non-empty [sorted] array. */
    private fun nearestDistance(sorted: IntArray, pos: Int): Int {
        var lo = 0
        var hi = sorted.size // first index with sorted[i] >= pos
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sorted[mid] < pos) lo = mid + 1 else hi = mid
        }
        var d = Int.MAX_VALUE
        if (lo < sorted.size) d = sorted[lo] - pos
        if (lo > 0) d = minOf(d, pos - sorted[lo - 1])
        return d
    }
}
