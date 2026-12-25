package pk.husnexa.removephoneads

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Asks GitHub for the newest release. Sends nothing about the phone or the user. */
object Update {
    private const val REPO = "Husnexa/Ad-Porn-Blocker-Android"
    const val PAGE = "https://github.com/$REPO/releases/latest"

    private const val NEWEST = "newest"
    private const val FILE = "newest_file"
    private const val TOLD = "newest_told"

    /** A release and the address of its APK. */
    class Release(val tag: String, val file: String)

    /** Asks now and remembers the answer. Call off the main thread. */
    @Throws(IOException::class)
    fun check(context: Context) {
        val found = newest()
        prefs(context).edit().putString(NEWEST, found?.tag).putString(FILE, found?.file).apply()
    }

    /** The version this app can be updated to, as far as it is known. */
    fun ready(context: Context): Release? {
        val tag = prefs(context).getString(NEWEST, null)
        val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: return null
        return if (tag != null && isNewer(tag, current)) Release(tag, prefs(context).getString(FILE, null) ?: PAGE) else null
    }

    /** How much of the update is here, or null when nothing is being downloaded. */
    @Volatile var percent: Int? = null
        private set
    /** Called from the download with true when the file is complete, false when it failed, null for progress. */
    @Volatile var onDownload: ((Boolean?) -> Unit)? = null

    fun apk(context: Context) = File(context.cacheDir, "update/update.apk")

    /** The file on the phone is a newer version of this very app. */
    fun downloaded(context: Context, release: Release): Boolean {
        val found = context.packageManager.getPackageArchiveInfo(apk(context).path, 0) ?: return false
        return found.packageName == context.packageName && found.versionName == release.tag.removePrefix("v")
    }

    fun download(context: Context, release: Release) {
        if (percent != null) return
        percent = 0
        val app = context.applicationContext
        thread {
            val good = try { fetch(release.file, apk(app)); downloaded(app, release) } catch (e: IOException) { false }
            if (!good) forget(app)
            percent = null
            onDownload?.invoke(good)
        }
    }

    fun forget(context: Context) { apk(context).parentFile?.deleteRecursively() }

    @Throws(IOException::class)
    private fun fetch(address: String, to: File) {
        to.parentFile?.mkdirs()
        val c = URL(address).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "AdPornBlocker")
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val size = c.getHeaderField("Content-Length")?.toLongOrNull() ?: 0
            var got = 0L
            c.inputStream.use { from ->
                to.outputStream().use { out ->
                    val part = ByteArray(64 * 1024)
                    while (true) {
                        val n = from.read(part)
                        if (n < 0) break
                        out.write(part, 0, n)
                        got += n
                        val now = if (size > 0) (got * 100 / size).toInt().coerceAtMost(100) else 0
                        if (now != percent) { percent = now; onDownload?.invoke(null) }
                    }
                }
            }
            if (size > 0 && got != size) throw IOException("$got of $size")
        } finally {
            c.disconnect()
        }
    }

    /** True once for each version, so that one release makes one notification. */
    fun tellOnce(context: Context, tag: String): Boolean {
        if (prefs(context).getString(TOLD, null) == tag) return false
        prefs(context).edit().putString(TOLD, tag).apply()
        return true
    }

    private fun prefs(context: Context) = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    /**
     * Null when there is no release yet, or its APK is not there yet. Reads where the release page leads and not GitHub's API,
     * because the API answers only 60 times an hour for all phones that share one internet address.
     */
    @Throws(IOException::class)
    private fun newest(): Release? {
        val tag = tagIn(leadsTo(PAGE)) ?: return null
        val file = fileOf(tag)
        return if (leadsTo(file) != null) Release(tag, file) else null
    }

    /** The address a page sends the browser on to, or null when the page is not there. */
    @Throws(IOException::class)
    private fun leadsTo(address: String): String? {
        val c = URL(address).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "HEAD"
            c.instanceFollowRedirects = false
            c.connectTimeout = 8000
            c.readTimeout = 8000
            // Android's default User-Agent names the phone model, so replace it.
            c.setRequestProperty("User-Agent", "AdPornBlocker")
            return when (c.responseCode) {
                301, 302, 303, 307, 308 -> c.getHeaderField("Location")
                404 -> null
                else -> throw IOException("HTTP ${c.responseCode}")
            }
        } finally {
            c.disconnect()
        }
    }

    fun tagIn(address: String?): String? =
        address?.substringAfter("https://github.com/$REPO/releases/tag/", "")?.takeIf { parts(it) != null }

    /** Every release has its APK under this name. */
    fun fileOf(tag: String) = "https://github.com/$REPO/releases/download/$tag/AdPornBlocker-${tag.removePrefix("v")}.apk"

    /** "v0.10.0" is newer than "0.9.1". Anything that is not a plain version number is never newer. */
    fun isNewer(tag: String?, current: String): Boolean {
        val new = parts(tag ?: return false) ?: return false
        val old = parts(current) ?: return false
        for (i in 0 until maxOf(new.size, old.size)) {
            val d = new.getOrElse(i) { 0 }.compareTo(old.getOrElse(i) { 0 })
            if (d != 0) return d > 0
        }
        return false
    }

    private fun parts(v: String): List<Int>? =
        v.trim().removePrefix("v").takeIf { Regex("\\d{1,6}(\\.\\d{1,6})*").matches(it) }?.split('.')?.map { it.toInt() }
}
