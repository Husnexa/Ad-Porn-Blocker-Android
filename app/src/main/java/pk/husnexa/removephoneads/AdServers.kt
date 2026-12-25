package pk.husnexa.removephoneads

import java.io.InputStream

/** True if the set holds this name or one it belongs to: "ads.com" covers "x.ads.com". */
fun Set<String>.covers(name: String): Boolean {
    var rest = name.lowercase()
    while (true) {
        if (rest in this) return true
        val dot = rest.indexOf('.')
        if (dot < 0) return false
        rest = rest.substring(dot + 1)
    }
}

/** The known ad servers. Names are kept as 64-bit hashes, so about 90,000 of them take under 1 MB of memory. */
class AdServers(input: InputStream) {
    private val whole = HashSet<String>()
    private val exact: LongArray

    init {
        var hashes = LongArray(100_000)
        var n = 0
        input.bufferedReader().useLines { lines ->
            for (line in lines) when {
                line.startsWith("*.") -> whole += line.substring(2)
                line.isNotEmpty() -> {
                    if (n == hashes.size) hashes = hashes.copyOf(n * 2)
                    hashes[n++] = hash(line)
                }
            }
        }
        exact = hashes.copyOf(n).apply { sort() }
    }

    operator fun contains(name: String): Boolean {
        val host = name.lowercase()
        if (exact.binarySearch(hash(host)) >= 0) return true
        if (MAKERS.any { host.endsWith(it) } && host.split('.', '-').any { it in AD_WORDS }) return true
        return whole.covers(host)
    }

    private fun hash(s: String): Long {
        var h = -3750763034362895579L
        for (c in s) h = (h xor c.code.toLong()) * 1099511628211L
        return h
    }

    private companion object {
        /** Phone makers have many ad servers, one per region (ad.india.xiaomi.com, adx-op-in.heytapmobile.com), so go by the name. */
        val MAKERS = listOf(
            ".xiaomi.com", ".miui.com", ".mi.com", ".heytapmobi.com", ".heytapmobile.com", ".heytapimage.com", ".oppomobile.com",
            ".realmemobile.com", ".vivo.com", ".vivo.com.cn", ".vivoglobal.com", ".dbankcloud.com", ".dbankcloud.cn", ".hicloud.com",
            ".hihonorcloud.com", ".transsion.com", ".shalltry.com",
        )
        val AD_WORDS = setOf("ad", "ads", "adx", "adv", "adsfs", "adsdk", "adsjssdk")
    }
}
