package io.github.dickofn.otpaste.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApkFileNameTest {
    @Test
    fun readsTheVersionBackFromTheName() {
        assertEquals("1.0.1", versionFromFileName("otpaste-1.0.1.apk"))
        assertEquals("1.0.1-rc1", versionFromFileName("otpaste-1.0.1-rc1.apk"))
    }

    @Test
    fun partialAndForeignFilesAreIgnored() {
        assertNull(versionFromFileName("otpaste-1.0.1.apk.part"))
        assertNull(versionFromFileName("other-1.0.1.apk"))
        assertNull(versionFromFileName("otpaste-nightly.apk"))
    }
}
