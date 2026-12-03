package io.github.dickofn.otpaste.update

/**
 * `major.minor.patch` with an optional `-suffix` ([pre], kept without the dash). A leading `v` is
 * accepted. The suffix is limited to letters, digits and `. + -` because the version ends up in a
 * file name. A version with a suffix is a pre-release and sorts below the same version without
 * one (`1.0.1-rc1 < 1.0.1`). Two suffixes on the same version compare by SemVer 2.0 precedence:
 * dot-separated identifiers left to right, a numeric identifier below an alphanumeric one, and
 * fewer identifiers below more when the rest are equal. Inside an identifier, digit runs compare
 * as numbers, so `rc2 < rc10` as well as `rc.2 < rc.10`.
 */
data class Semver(val major: Int, val minor: Int, val patch: Int, val pre: String? = null) : Comparable<Semver> {
    override fun compareTo(other: Semver): Int {
        val numbers = compareValuesBy(this, other, Semver::major, Semver::minor, Semver::patch)
        if (numbers != 0) return numbers
        return when {
            pre == other.pre -> 0
            pre == null -> 1
            other.pre == null -> -1
            else -> comparePre(pre, other.pre)
        }
    }

    companion object {
        private val run = Regex("[0-9]+|[^0-9]+")

        // Falls back to the plain strings only on a tie (`rc02` against `rc2`), so the order
        // stays consistent with equals.
        private fun comparePre(a: String, b: String): Int =
            compareParts(a.split('.'), b.split('.'), ::compareIdentifier).takeIf { it != 0 } ?: a.compareTo(b)

        private fun compareIdentifier(a: String, b: String): Int =
            compareParts(runs(a), runs(b), ::compareRun)

        private fun runs(identifier: String) = run.findAll(identifier).map { it.value }.toList()

        /** A digit run sorts below a text run; two digit runs compare as numbers of any length. */
        private fun compareRun(a: String, b: String): Int {
            val aDigits = a[0].isAsciiDigit()
            val bDigits = b[0].isAsciiDigit()
            if (aDigits != bDigits) return if (aDigits) -1 else 1
            if (!aDigits) return a.compareTo(b)
            val x = a.trimStart('0')
            val y = b.trimStart('0')
            return if (x.length != y.length) x.length.compareTo(y.length) else x.compareTo(y)
        }

        /** Part by part; when one list runs out first, the shorter list sorts below. */
        private fun compareParts(a: List<String>, b: List<String>, part: (String, String) -> Int): Int {
            for (i in 0 until minOf(a.size, b.size)) {
                val c = part(a[i], b[i])
                if (c != 0) return c
            }
            return a.size.compareTo(b.size)
        }

        private fun Char.isAsciiDigit() = this in '0'..'9'

        private val pattern = Regex("^v?([0-9]+)\\.([0-9]+)\\.([0-9]+)(-[0-9A-Za-z.+-]*)?$")

        fun parse(text: String): Semver? {
            val match = pattern.matchEntire(text.trim()) ?: return null
            val (major, minor, patch, suffix) = match.destructured
            return Semver(
                major.toIntOrNull() ?: return null,
                minor.toIntOrNull() ?: return null,
                patch.toIntOrNull() ?: return null,
                suffix.removePrefix("-").ifEmpty { null },
            )
        }
    }
}
