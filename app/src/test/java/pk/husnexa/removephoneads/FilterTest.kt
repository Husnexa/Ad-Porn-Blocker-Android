package pk.husnexa.removephoneads

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FilterTest {
    private val ads = File("src/main/assets/adservers.txt").inputStream().use { AdServers(it) }

    @Test fun adServersAreBlocked() = listOf(
        "googleads.g.doubleclick.net", "pagead2.googlesyndication.com", "ms.applovin.com", "anything.new.applovin.com", "config.unityads.unity3d.com",
        "an.facebook.com", "api.ad.xiaomi.com", "sdkconfig.ad.intl.xiaomi.com", "GoogleAds.G.DoubleClick.Net", "ads.samsungads.com",
        "ad.india.xiaomi.com", "sdkconfig.india.xiaomi.com", "ad.eu.xiaomi.com", "ad.miui.com", "adv.sec.miui.com", "adx-op-in.heytapmobile.com",
        "adsfs-sdkconfig.heytapimage.com", "adx-in-ads.realmemobile.com", "in-adsjssdk.vivoglobal.com", "sdk.hisavana.com",
        "outcome-ssp.supersonicads.com", "sdk-api.kidoz.net", "api.anythinktech.com", "o-sdk.mediation.unity3d.com",
    ).forEach { assertTrue(it, it in ads) }

    /** If a list update ever blocks one of these, people's apps break. */
    @Test fun everydayServersAreNot() = listOf(
        "google.com", "www.google.com", "play.googleapis.com", "android.clients.google.com", "mtalk.google.com", "fonts.gstatic.com", "www.youtube.com",
        "i.ytimg.com", "youtubei.googleapis.com", "facebook.com", "graph.facebook.com", "www.instagram.com", "i.instagram.com", "web.whatsapp.com",
        "g.whatsapp.net", "mmg.whatsapp.net", "api.telegram.org", "www.tiktok.com", "account.xiaomi.com", "www.mi.com", "i.mi.com", "easypaisa.com.pk",
        "www.jazzcash.com.pk", "www.hbl.com", "github.com", "api.github.com", "www.amazon.com", "www.daraz.pk", "unity3d.com", "notdoubleclick.net",
        // Phone makers' stores, updates, accounts, cloud and videos must keep working.
        "global.market.xiaomi.com", "app.market.xiaomi.com", "update.intl.miui.com", "update.miui.com", "video.xiaomi.com", "cdn.cnbj1.fds.api.mi-img.com",
        "api.io.mi.com", "account.heytapmobile.com", "cloud.heytapmobile.com", "account.vivo.com", "account.samsung.com", "galaxystore.samsung.com",
        "id5.cloud.huawei.com", "store.hispace.hicloud.com", "download.shalltry.com", "road.mi.com", "services.api.unity.com",
        "firebaseinstallations.googleapis.com", "fcm.googleapis.com", "outlook.office365.com", "www.netflix.com", "api.spotify.com", "com", "",
    ).forEach { assertFalse(it, it in ads) }

    @Test fun anAllowedServerCoversItselfAndNamesUnderIt() {
        val allowed = setOf("ads.example.com")
        listOf("ads.example.com", "ADS.example.com", "x.ads.example.com").forEach { assertTrue(it, allowed.covers(it)) }
        listOf("example.com", "badads.example.com", "ads.example.com.evil.net", "").forEach { assertFalse(it, allowed.covers(it)) }
    }

    private val everyday = listOf(
        "x.com", "twitter.com", "www.google.com", "www.youtube.com", "facebook.com", "www.instagram.com", "www.reddit.com", "web.whatsapp.com", "www.tiktok.com",
        "en.wikipedia.org", "www.pinterest.com", "www.tumblr.com", "imgur.com", "www.amazon.com", "www.daraz.pk", "www.mi.com", "play.google.com", "www.nhs.uk",
        "www.plannedparenthood.org", "www.essex.ac.uk", "www.dawn.com", "www.geo.tv", "github.com", "com", "co.uk", "",
    )

    @Test fun adultSitesAreFoundAndOthersAreNot() {
        val adult = AdultSites(java.nio.ByteBuffer.wrap(File("src/main/assets/adultsites.bin").readBytes()))
        assertTrue(adult.size > 900_000)
        listOf("pornhub.com", "www.pornhub.com", "xvideos.com", "XNXX.com", "de.xhamster.com", "01tube.com").forEach { assertTrue(it, it in adult) }
        everyday.forEach { assertFalse(it, it in adult) }
    }

    @Test fun findsTheSiteInWhatWasTyped() {
        listOf("example.com", " https://www.Example.com/page?a=b ", "example.com:8080", "www.example.com.").forEach { assertEquals(it, "example.com", AdultSites.siteOf(it)) }
        assertEquals("a.co.uk", AdultSites.siteOf("http://a.co.uk"))
        listOf("", "example", "two words.com", "com", ".com", "1.2.3.4", "سائٹ").forEach { assertNull(it, AdultSites.siteOf(it)) }
    }

    @Test fun safeSearchOnlyForSearchPages() {
        listOf("www.google.com", "www.google.com.pk", "www.google.co.in", "www.google.de").forEach { assertEquals("forcesafesearch.google.com", AdultSites.safeSearch(it)) }
        assertEquals("strict.bing.com", AdultSites.safeSearch("www.bing.com"))
        listOf("google.com", "mail.google.com", "www.googleapis.com", "www.google.com.evil.example", "play.google.com", "www.youtube.com").forEach { assertNull(it, AdultSites.safeSearch(it)) }
    }

    @Test fun answersWithTheSafeServersAddress() {
        val q = query("www.google.com")
        val lookup = Lookup.read(q, q.size)!!
        val asked = lookup.questionFor("safe.example.com")
        assertEquals("safe.example.com", Lookup.read(query("safe.example.com"), query("safe.example.com").size)!!.name)
        assertArrayEquals(query("safe.example.com").copyOfRange(28, query("safe.example.com").size), asked)
        // The server answers with an alias first and then the address.
        val alias = byteArrayOf(0xC0.toByte(), 12, 0, 5, 0, 1, 0, 0, 0, 60, 0, 4, 1, 'a'.code.toByte(), 0xC0.toByte(), 17)
        val address = byteArrayOf(0xC0.toByte(), 12, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4, 1, 2, 3, 4)
        val server = asked + alias + address
        server[2] = 0x81.toByte(); server[7] = 2
        val dns = lookup.answerWith(server)!!.let { it.copyOfRange(28, it.size) }
        assertEquals(1, dns[7].toInt())
        assertArrayEquals(address, dns.copyOfRange(dns.size - 16, dns.size))
        assertArrayEquals(q.copyOfRange(40, q.size), dns.copyOfRange(12, dns.size - 16))
        for (size in 0 until server.size) lookup.answerWith(server.copyOf(size)) // cut short: must not throw
    }

    private fun query(name: String): ByteArray {
        val dns = byteArrayOf(0x12, 0x34, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0) +
            name.split('.').map { byteArrayOf(it.length.toByte()) + it.toByteArray() }.reduce { a, b -> a + b } + byteArrayOf(0, 0, 1, 0, 1)
        val udp = byteArrayOf(0x9C.toByte(), 0x40, 0, 53, 0, (8 + dns.size).toByte(), 0, 0) + dns
        return byteArrayOf(0x45, 0, 0, (20 + udp.size).toByte(), 0, 0, 0x40, 0, 64, 17, 0, 0, 10, 111, 222.toByte(), 1, 10, 111, 222.toByte(), 2) + udp
    }

    @Test fun readsTheNameAndRefusesIt() {
        val q = query("ads.example.com")
        val lookup = Lookup.read(q.copyOf(4096), q.size)!!
        assertEquals("ads.example.com", lookup.name)
        val r = lookup.refuse(3)
        assertEquals(q.size, r.size)
        assertArrayEquals(q.copyOfRange(16, 20), r.copyOfRange(12, 16))
        assertArrayEquals(q.copyOfRange(12, 16), r.copyOfRange(16, 20))
        assertArrayEquals(byteArrayOf(0, 53, 0x9C.toByte(), 0x40), r.copyOfRange(20, 24))
        assertArrayEquals(byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x83.toByte()), r.copyOfRange(28, 32))
        var sum = (0 until 20 step 2).sumOf { ((r[it].toInt() and 255) shl 8) or (r[it + 1].toInt() and 255) }
        while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum shr 16)
        assertEquals("IP checksum", 0xFFFF, sum)
    }

    @Test fun answersAreRememberedForAMinuteAtMost() {
        val q = query("www.example.com")
        val head = Lookup.read(q, q.size)!!.question.also { it[2] = 0x81.toByte(); it[7] = 2; it[11] = 1 }
        fun record(type: Int, life: Int, data: ByteArray) = byteArrayOf(0xC0.toByte(), 12, 0, type.toByte(), 0, 1) +
            byteArrayOf((life shr 24).toByte(), (life shr 16).toByte(), (life shr 8).toByte(), life.toByte(), 0, data.size.toByte()) + data
        val ip = byteArrayOf(1, 2, 3, 4)
        val extra = byteArrayOf(0, 0, 41, 4, 0xD0.toByte(), 0, 0, 0x80.toByte(), 0, 0, 0) // not a record: must stay as it is
        val long = head + record(1, 86400, ip) + record(1, 20, ip) + extra
        assertArrayEquals(head + record(1, 60, ip) + record(1, 20, ip) + extra, Lookup.brief(long, 60))
        assertArrayEquals(head + record(1, 60, ip) + record(1, 60, ip) + extra, Lookup.brief(head + record(1, -1, ip) + record(1, 61, ip) + extra, 60))
        assertArrayEquals(head + record(1, 5, ip) + record(1, 5, ip) + extra, Lookup.brief(long, 5))
        for (size in 0 until long.size) assertEquals(size, Lookup.brief(long.copyOf(size), 60).size) // cut short: must not throw
        val random = java.util.Random(2)
        repeat(100_000) { Lookup.brief(long.copyOf().also { b -> repeat(4) { b[random.nextInt(b.size)] = random.nextInt(256).toByte() } }, 60) }
    }

    @Test fun brokenPacketsAreIgnored() {
        val q = query("ads.example.com")
        for (size in 0 until q.size) assertNull(Lookup.read(q.copyOf(4096), size))
        val random = java.util.Random(1)
        repeat(200_000) { // must never throw, or the filter would stop
            val b = q.copyOf(64 + random.nextInt(64))
            repeat(1 + random.nextInt(6)) { b[random.nextInt(b.size)] = random.nextInt(256).toByte() }
            Lookup.read(b, b.size)?.let { it.refuse(3); it.question; it.name }
        }
    }
}
