package io.github.dickofn.otpaste.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun cleanupDropsInstalledOlderAndPartialFiles() {
        val names = listOf(
            "otpaste-1.0.0.apk", // the installed version: already installed, so done with
            "otpaste-0.9.0.apk", // older
            "otpaste-1.0.1.apk.part", // an interrupted download
            "otpaste-1.0.1.apk", // newer: still to install
        )
        assertEquals(
            listOf("otpaste-1.0.0.apk", "otpaste-0.9.0.apk", "otpaste-1.0.1.apk.part"),
            filesToClean(names, installed = "1.0.0"),
        )
    }

    @Test
    fun cleanupKeepsNothingButNewerApks() {
        assertEquals(listOf("notes.txt"), filesToClean(listOf("notes.txt", "otpaste-2.0.0.apk"), "1.0.0"))
        assertEquals(emptyList<String>(), filesToClean(emptyList(), "1.0.0"))
    }

    @Test
    fun aNewerAvailableVersionOutranksTheReadyApk() {
        assertTrue(outranks(availableVersion = "1.0.2", readyVersion = "1.0.1"))
        assertFalse(outranks(availableVersion = "1.0.1", readyVersion = "1.0.1"))
        assertFalse(outranks(availableVersion = "1.0.0", readyVersion = "1.0.1"))
        assertFalse(outranks(availableVersion = "garbage", readyVersion = "1.0.1"))
        assertTrue(outranks(availableVersion = "1.0.1", readyVersion = "1.0.1-rc1"))
    }

    @Test
    fun aStableApkIsKeptWhileItsPreReleaseIsInstalled() {
        assertEquals(
            listOf("otpaste-1.0.1-rc1.apk"),
            filesToClean(listOf("otpaste-1.0.1-rc1.apk", "otpaste-1.0.1.apk"), installed = "1.0.1-rc1"),
        )
    }
}
