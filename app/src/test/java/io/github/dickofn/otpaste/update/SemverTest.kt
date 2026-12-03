package io.github.dickofn.otpaste.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemverTest {
    @Test
    fun parsesLeadingVAndSuffix() {
        assertEquals(Semver(1, 2, 3), Semver.parse("v1.2.3"))
        assertEquals(Semver(1, 2, 3, "dev"), Semver.parse("1.2.3-dev"))
        assertEquals(Semver(0, 0, 0, "dev"), Semver.parse("0.0.0-dev"))
        assertEquals(Semver(1, 0, 1, "rc1"), Semver.parse("v1.0.1-rc1"))
    }

    @Test
    fun rejectsWhatIsNotThreeNumbers() {
        assertNull(Semver.parse("v1.0"))
        assertNull(Semver.parse("nightly"))
        assertNull(Semver.parse(""))
        assertNull(Semver.parse("v1.2.x"))
        assertNull(Semver.parse("v1.0.1-../../x"))
    }

    @Test
    fun comparesNumerically() {
        assertTrue(Semver(1, 10, 0) > Semver(1, 9, 9))
        assertTrue(Semver(2, 0, 0) > Semver(1, 99, 99))
        assertTrue(Semver(1, 0, 1) > Semver(1, 0, 0))
    }

    @Test
    fun aSuffixSortsBelowTheSameVersionWithout() {
        val rc1 = Semver.parse("1.0.1-rc1")!!
        val rc2 = Semver.parse("1.0.1-rc2")!!
        val stable = Semver.parse("1.0.1")!!
        assertTrue(rc1 < stable)
        assertTrue(rc1 < rc2)
        assertTrue(rc1 > Semver.parse("1.0.0")!!)
        assertTrue(Semver.parse("1.0.2-rc1")!! > stable)
        assertEquals(0, rc1.compareTo(Semver.parse("v1.0.1-rc1")!!))
    }
}
