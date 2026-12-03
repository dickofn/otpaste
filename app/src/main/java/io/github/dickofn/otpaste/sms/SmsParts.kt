package io.github.dickofn.otpaste.sms

/** Pure helper: a long SMS arrives as several parts that are joined back into one body. */
object SmsParts {
    fun join(parts: List<String?>): String = parts.filterNotNull().joinToString(separator = "")
}
