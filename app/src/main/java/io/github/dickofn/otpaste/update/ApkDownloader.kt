package io.github.dickofn.otpaste.update

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** A complete downloaded APK. [version] is the part of the file name between `otpaste-` and `.apk`. */
data class ReadyApk(val version: String, val file: File)

/** `otpaste-1.0.1.apk` gives 1.0.1; anything else (including a `.part` file) gives null. */
internal fun versionFromFileName(name: String): String? {
    if (!name.startsWith("otpaste-") || !name.endsWith(".apk")) return null
    val version = name.removePrefix("otpaste-").removeSuffix(".apk")
    return version.takeIf { Semver.parse(it) != null }
}

/**
 * The files in the updates folder that can go: everything except a complete APK newer than
 * [installed]. That covers the APK of the version now installed (the update went through), older
 * ones, and `.part` files from an interrupted download.
 */
internal fun filesToClean(names: List<String>, installed: String): List<String> {
    val local = Semver.parse(installed) ?: Semver(0, 0, 0)
    return names.filter { name ->
        val version = versionFromFileName(name)?.let { Semver.parse(it) }
        version == null || version <= local
    }
}

/** True when a check found a version newer than the APK already downloaded, so that APK is stale. */
internal fun outranks(availableVersion: String, readyVersion: String): Boolean {
    val available = Semver.parse(availableVersion) ?: return false
    val ready = Semver.parse(readyVersion) ?: return false
    return available > ready
}

object ApkDownloader {
    private const val TIMEOUT_MS = 10_000
    private const val BUFFER = 16 * 1024

    private fun dir(context: Context) = File(context.cacheDir, "updates")

    /**
     * Downloads to `otpaste-<version>.apk` and reports whole percents. The bytes go to a `.part`
     * file first and are renamed only when the count equals [Available.apkSize], so a file with
     * the final name is always complete. Returns null after an IO failure. Whatever ends the
     * download early (an IO failure, any other exception, or cancellation) leaves no `.part`
     * behind. [appVersion] is the installed version, for the User-Agent.
     */
    suspend fun download(
        context: Context,
        available: UpdateState.Available,
        appVersion: String,
        onPercent: (Int) -> Unit,
    ): ReadyApk? = withContext(Dispatchers.IO) {
        val dir = dir(context)
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "otpaste-${available.version}.apk")
        val part = File(dir, target.name + ".part")
        var done = false
        try {
            if (available.apkSize <= 0L) throw IOException("unknown size")
            val connection = URL(available.apkUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("User-Agent", userAgent(appVersion))
                if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
                var total = 0L
                var lastPercent = -1
                connection.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER)
                        while (true) {
                            ensureActive()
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
            done = true
            ReadyApk(available.version, target)
        } catch (_: IOException) {
            target.delete()
            null
        } finally {
            if (!done) part.delete()
        }
    }

    /**
     * A complete APK in the updates folder whose version is newer than [installed], if any. Also
     * deletes what [filesToClean] lists, so an installed update's APK does not linger in the cache.
     * Reads the disk: call it off the main thread.
     */
    fun findReady(context: Context, installed: String): ReadyApk? {
        val files = dir(context).listFiles().orEmpty().toList()
        val stale = filesToClean(files.map { it.name }, installed).toSet()
        files.filter { it.name in stale }.forEach { it.delete() }
        return files.filter { it.name !in stale }
            .mapNotNull { file ->
                val version = versionFromFileName(file.name) ?: return@mapNotNull null
                val parsed = Semver.parse(version) ?: return@mapNotNull null
                Triple(parsed, version, file)
            }
            .maxByOrNull { it.first }
            ?.let { ReadyApk(it.second, it.third) }
    }

    /** Deletes [apk] once a newer version is available. Reads the disk: call it off the main thread. */
    fun discard(apk: ReadyApk) {
        apk.file.delete()
    }
}
