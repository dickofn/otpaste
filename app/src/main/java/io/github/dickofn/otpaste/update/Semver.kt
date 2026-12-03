package io.github.dickofn.otpaste.update

/**
 * `major.minor.patch` with an optional `-suffix` ([pre], kept without the dash). A leading `v` is
 * accepted. The suffix is limited to letters, digits and `. + -` because the version ends up in a
 * file name. A version with a suffix is a pre-release and sorts below the same version without
 * one (`1.0.1-rc1 < 1.0.1`); two suffixes on the same version compare as plain strings.
 */
data class Semver(val major: Int, val minor: Int, val patch: Int, val pre: String? = null) : Comparable<Semver> {
    override fun compareTo(other: Semver): Int {
        val numbers = compareValuesBy(this, other, Semver::major, Semver::minor, Semver::patch)
        if (numbers != 0) return numbers
        return when {
            pre == other.pre -> 0
            pre == null -> 1
            other.pre == null -> -1
            else -> pre.compareTo(other.pre)
        }
    }

    companion object {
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
