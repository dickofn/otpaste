package io.github.dickofn.otpaste.update

import org.json.JSONException
import org.json.JSONObject

data class Release(val tag: String, val apkName: String?, val apkUrl: String?, val apkSize: Long)

object ReleaseParser {
    /** Reads GitHub's "latest release" JSON. Null when it is not JSON or has no `tag_name`. */
    fun parse(json: String): Release? = try {
        val root = JSONObject(json)
        val tag = root.optString("tag_name", "").takeIf { it.isNotBlank() }
        if (tag == null) {
            null
        } else {
            var name: String? = null
            var url: String? = null
            var size = 0L
            val assets = root.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        name = assetName
                        url = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        size = asset.optLong("size", 0L)
                        break
                    }
                }
            }
            Release(tag, name, url, size)
        }
    } catch (_: JSONException) {
        null
    }
}
