package io.github.dickofn.otpaste.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** The three strings files carry the same translatable keys, with matching placeholders. */
class StringsParityTest {
    private val folders = listOf("values", "values-in", "values-zh")

    /** Every key of spec section 6.2. */
    private val specKeys = setOf(
        "status_active", "setup_title", "setup_title_one", "perm_sms", "perm_notif", "allow",
        "restricted_help", "open_app_info", "notif_channel", "notif_copied", "notif_tap_to_copy",
        "notif_public", "notif_from", "action_copy_again", "try_title", "try_hint", "try_found",
        "try_none", "set_notif_timeout", "set_clip_clear", "set_clip_clear_warn", "off", "minutes",
        "language", "language_system", "version", "update_check", "update_checking",
        "update_latest", "update_available", "update_download", "update_downloading",
        "update_install", "update_allow_install", "update_offline", "update_rate_limited",
        "update_rate_limited_minutes", "step_done",
        "update_failed", "update_download_failed", "unused_warn", "unused_open",
    )

    private fun resDir(): File {
        val candidates = listOf(File("src/main/res"), File("app/src/main/res"))
        return candidates.firstOrNull { File(it, "values/strings.xml").isFile }
            ?: error("strings.xml not found from ${File(".").absolutePath}")
    }

    /** Translatable strings of one folder: key to text. */
    private fun translatable(folder: String): Map<String, String> {
        val file = File(resDir(), "$folder/strings.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val out = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val e = nodes.item(i) as Element
            if (e.getAttribute("translatable") == "false") continue
            out[e.getAttribute("name")] = e.textContent
        }
        return out
    }

    private fun placeholders(text: String): Map<Char, Int> {
        val stripped = text.replace("%%", "")
        return Regex("%(?:[0-9]+\\$)?([sd])").findAll(stripped)
            .groupingBy { it.groupValues[1][0] }.eachCount()
    }

    @Test
    fun defaultFileHoldsEverySpecKey() {
        val missing = specKeys - translatable("values").keys
        assertTrue("missing in values/: $missing", missing.isEmpty())
    }

    @Test
    fun keySetsAreIdentical() {
        val base = translatable("values").keys
        for (folder in folders.drop(1)) {
            assertEquals("keys of $folder", base.sorted(), translatable(folder).keys.sorted())
        }
    }

    @Test
    fun placeholderCountsMatchPerKey() {
        val base = translatable("values")
        for (folder in folders.drop(1)) {
            val other = translatable(folder)
            for ((key, text) in base) {
                val theirs = other[key] ?: continue
                assertEquals("$folder/$key", placeholders(text), placeholders(theirs))
            }
        }
    }
}
