package pk.husnexa.removephoneads

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * About 965,000 sites for adults: sorted 64-bit hashes that stay in the file, so they take almost no memory.
 * An entry covers everything below it. The same file as the desktop app "Ad blocker".
 */
class AdultSites(file: ByteBuffer) {
    private val hashes = file.order(ByteOrder.LITTLE_ENDIAN).asLongBuffer()
    val size get() = hashes.limit()

    operator fun contains(name: String): Boolean {
        val host = name.lowercase()
        var hash = START
        // Read from the end, so one pass gives the hash of every parent on the way.
        for (i in host.indices.reversed()) {
            if (host[i] == '.' && has(hash)) return true
            hash = (hash xor host[i].code.toLong()) * PRIME
        }
        return host.isNotEmpty() && has(hash)
    }

    private fun has(hash: Long): Boolean {
        val wanted = hash xor Long.MIN_VALUE // the file is sorted as unsigned numbers
        var low = 0
        var high = size - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            val value = hashes.get(middle) xor Long.MIN_VALUE
            if (value == wanted) return true
            if (value < wanted) low = middle + 1 else high = middle - 1
        }
        return false
    }

    companion object {
        private const val START = -3750763034362895579L
        private const val PRIME = 1099511628211L
        private val GOOGLE = Regex("www\\.google\\.(com|[a-z]{2}|com?\\.[a-z]{2})")

        private val SITE = Regex("([a-z0-9_-]{1,63}\\.)+[a-z][a-z0-9-]{1,62}")

        /** The site's name in what the user typed or pasted ("https://www.example.com/page"), or null if there is none. */
        fun siteOf(typed: String): String? {
            val host = typed.trim().lowercase().substringAfter("://").substringBefore('/').substringBefore('?').substringBefore(':').removePrefix("www.").trimEnd('.')
            return host.takeIf { SITE.matches(it) }
        }

        /** The search engine's own server that hides such pictures, or null for every other name. */
        fun safeSearch(name: String): String? {
            val host = name.lowercase()
            return when {
                GOOGLE.matches(host) -> "forcesafesearch.google.com"
                host == "www.bing.com" || host == "edgeservices.bing.com" -> "strict.bing.com"
                host == "duckduckgo.com" || host == "www.duckduckgo.com" -> "safe.duckduckgo.com"
                else -> null
            }
        }
    }
}
