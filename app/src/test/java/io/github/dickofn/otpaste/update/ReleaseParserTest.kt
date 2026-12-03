package io.github.dickofn.otpaste.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseParserTest {
    private val payload = """
        {
          "url": "https://api.github.com/repos/dickofn/otpaste/releases/1",
          "tag_name": "v1.0.1",
          "name": "OTPaste 1.0.1",
          "draft": false,
          "assets": [
            {
              "name": "notes.txt",
              "size": 12,
              "browser_download_url": "https://github.com/dickofn/otpaste/releases/download/v1.0.1/notes.txt"
            },
            {
              "name": "otpaste-1.0.1.apk",
              "size": 1234567,
              "browser_download_url": "https://github.com/dickofn/otpaste/releases/download/v1.0.1/otpaste-1.0.1.apk"
            },
            {
              "name": "other.apk",
              "size": 9,
              "browser_download_url": "https://github.com/dickofn/otpaste/releases/download/v1.0.1/other.apk"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun picksTheFirstApkAsset() {
        assertEquals(
            Release(
                tag = "v1.0.1",
                apkName = "otpaste-1.0.1.apk",
                apkUrl = "https://github.com/dickofn/otpaste/releases/download/v1.0.1/otpaste-1.0.1.apk",
                apkSize = 1234567L,
            ),
            ReleaseParser.parse(payload),
        )
    }

    @Test
    fun noApkAssetKeepsTheTag() {
        val release = ReleaseParser.parse("""{"tag_name":"v1.0.1","assets":[]}""")
        assertEquals(Release("v1.0.1", null, null, 0L), release)
    }

    @Test
    fun missingTagGivesNull() {
        assertNull(ReleaseParser.parse("""{"assets":[]}"""))
        assertNull(ReleaseParser.parse("not json"))
    }
}
