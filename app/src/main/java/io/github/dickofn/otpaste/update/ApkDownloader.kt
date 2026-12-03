package io.github.dickofn.otpaste.update

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A complete downloaded APK. [version] is the part of the file name between `otpaste-` and `.apk`. */
data class ReadyApk(val version: String, val file: File)

/** `otpaste-1.0.1.apk` gives 1.0.1; anything else (including a `.part` file) gives null. */
internal fun versionFromFileName(name: String): String? {
    if (!name.startsWith("otpaste-") || !name.endsWith(".apk")) return null
    val version = name.removePrefix("otpaste-").removeSuffix(".apk")
    return version.takeIf { Semver.parse(it) != null }
}

object ApkDownloader {
    private const val TIMEOUT_MS = 10_000
    private const val BUFFER = 16 * 1024

    private fun dir(context: Context) = File(context.cacheDir, "updates")

    /**
     * Downloads to `otpaste-<version>.apk` and reports whole percents. The bytes go to a `.part`
     * file first and are renamed only when the count equals [Available.apkSize], so a file with
     * the final name is always complete. Returns null after any failure, leaving nothing behind.
     */
    suspend fun download(
        context: Context,
        available: UpdateState.Available,
        onPercent: (Int) -> Unit,
    ): ReadyApk? = withContext(Dispatchers.IO) {
        val dir = dir(context)
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "otpaste-${available.version}.apk")
        val part = File(dir, target.name + ".part")
        try {
            if (available.apkSize <= 0L) throw IOException("unknown size")
            val connection = URL(available.apkUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
                var total = 0L
                var lastPercent = -1
                connection.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            total += read
                            val percent = (total * 100 / available.apkSize).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onPercent(percent)
                            }
                        }
                    }
                }
                if (total != available.apkSize) throw IOException("size mismatch")
            } finally {
                connection.disconnect()
            }
            if (!part.renameTo(target)) throw IOException("rename failed")
            ReadyApk(available.version, target)
        } catch (_: IOException) {
            part.delete()
            target.delete()
            null
        }
    }

    /** A complete APK in the updates folder whose version is newer than [installed], if any. */
    fun findReady(context: Context, installed: String): ReadyApk? {
        val local = Semver.parse(installed) ?: Semver(0, 0, 0)
        return dir(context).listFiles().orEmpty()
            .mapNotNull { file ->
                val version = versionFromFileName(file.name) ?: return@mapNotNull null
                val parsed = Semver.parse(version) ?: return@mapNotNull null
                if (parsed > local) Triple(parsed, version, file) else null
            }
            .maxByOrNull { it.first }
            ?.let { ReadyApk(it.second, it.third) }
    }
}
