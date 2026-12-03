package io.github.dickofn.otpaste.update

/**
 * `major.minor.patch`. A leading `v` and a `-suffix` are accepted and ignored. The suffix is
 * limited to letters, digits and `. + -` because the version ends up in a file name.
 */
data class Semver(val major: Int, val minor: Int, val patch: Int) : Comparable<Semver> {
    override fun compareTo(other: Semver): Int =
        compareValuesBy(this, other, Semver::major, Semver::minor, Semver::patch)

    companion object {
        private val pattern = Regex("^v?([0-9]+)\\.([0-9]+)\\.([0-9]+)(-[0-9A-Za-z.+-]*)?$")

        fun parse(text: String): Semver? {
            val match = pattern.matchEntire(text.trim()) ?: return null
            val (major, minor, patch) = match.destructured
            return Semver(
                major.toIntOrNull() ?: return null,
                minor.toIntOrNull() ?: return null,
                patch.toIntOrNull() ?: return null,
            )
        }
    }
}
