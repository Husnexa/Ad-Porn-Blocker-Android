package pk.husnexa.removephoneads

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Asks GitHub for the newest release. Sends nothing about the phone or the user. */
object Update {
    private const val REPO = "Husnexa/Ad-Porn-Blocker-Android"
    const val PAGE = "https://github.com/$REPO/releases/latest"

    /** The newest release's tag, or null when there is no release yet. Call off the main thread. */
    @Throws(IOException::class)
    fun newestTag(): String? {
        val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 8000
            // Android's default User-Agent names the phone model, so replace it.
            c.setRequestProperty("User-Agent", "AdPornBlocker")
            c.setRequestProperty("Accept", "application/vnd.github+json")
            return when (c.responseCode) {
                200 -> JSONObject(c.inputStream.bufferedReader().readText()).optString("tag_name").ifEmpty { null }
                404 -> null
                else -> throw IOException("HTTP ${c.responseCode}")
            }
        } catch (e: org.json.JSONException) {
            throw IOException(e)
        } finally {
            c.disconnect()
        }
    }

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
