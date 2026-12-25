package pk.husnexa.removephoneads

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CatalogTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText()

    @Test fun manifestQueriesMatchCatalog() {
        val declared = Regex("<package android:name=\"([^\"]+)\"").findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(Catalog.items.map { it.pkg }.sorted(), declared.sorted())
        assertEquals(declared.size, declared.toSet().size)
    }

    @Test fun onlyTheKnownPermissions() = assertEquals(
        listOf("INTERNET", "ACCESS_NETWORK_STATE", "CHANGE_NETWORK_STATE", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_SYSTEM_EXEMPTED", "POST_NOTIFICATIONS", "SYSTEM_ALERT_WINDOW", "RECEIVE_BOOT_COMPLETED", "REQUEST_INSTALL_PACKAGES").map { "android.permission.$it" },
        Regex("<uses-permission\\s+android:name=\"([^\"]+)\"").findAll(manifest).map { it.groupValues[1] }.toList(),
    )

    @Test fun onlyHigherVersionsAreUpdates() {
        assertTrue(Update.isNewer("v0.10.0", "0.9.1"))
        assertTrue(Update.isNewer("1.0", "0.4.0"))
        val releases = "https://github.com/Husnexa/Ad-Porn-Blocker-Android/releases"
        assertEquals("v1.2.0", Update.tagIn("$releases/tag/v1.2.0"))
        listOf(releases, "$releases/tag/nightly", "$releases/tag/v1/x", "https://example.com/releases/tag/v1", null).forEach { assertNull(Update.tagIn(it)) }
        assertEquals("$releases/download/v1.2.0/AdPornBlocker-1.2.0.apk", Update.fileOf("v1.2.0"))
        listOf("v0.4.0", "0.4", "v0.3.9", "nightly", "", "v1.0-beta", null).forEach { assertFalse(Update.isNewer(it, "0.4.0")) }
    }

    @Test fun brandsLandInTheRightFamily() {
        listOf("Xiaomi" to "Redmi", "Xiaomi" to "POCO", "Xiaomi" to "Mi").forEach { assertEquals(Family.XIAOMI, Family.of(it.first, it.second)) }
        listOf("realme", "OPPO", "OnePlus").forEach { assertEquals(Family.OPPO, Family.of(it, it)) }
        listOf("INFINIX MOBILITY LIMITED" to "Infinix", "TECNO MOBILE LIMITED" to "TECNO", "ITEL MOBILE LIMITED" to "Itel")
            .forEach { assertEquals(Family.TRANSSION, Family.of(it.first, it.second)) }
        listOf("vivo", "iQOO").forEach { assertEquals(Family.VIVO, Family.of("vivo", it)) }
        assertEquals(Family.SAMSUNG, Family.of("samsung", "samsung"))
        assertEquals(Family.OTHER, Family.of("Google", "google"))
    }

    @Test fun scanListsOnlyInstalledAppsAndPutsSwitchedOffLast() {
        val phone = mapOf("com.miui.msa.global" to ("msa" to false), "com.xiaomi.mipicks" to ("GetApps" to true), "org.unknown" to ("X" to true))
        assertEquals(listOf("com.xiaomi.mipicks", "com.miui.msa.global"), scan { phone[it] }.map { it.item.pkg })
        assertTrue(scan { null }.isEmpty())
    }

    @Test fun phoneNameIsReadable() {
        assertEquals("Redmi 2201117TG\nXiaomi / Redmi / Mi / Poco", phoneName("Xiaomi", "Redmi", "2201117TG"))
        assertEquals("Redmi Note 9\nXiaomi / Redmi / Mi / Poco", phoneName("Xiaomi", "Redmi", "Redmi Note 9"))
        assertEquals("Infinix X6711\nInfinix / Tecno / itel", phoneName("INFINIX MOBILITY LIMITED", "Infinix", "Infinix X6711"))
    }

    @Test fun everyReasonHasAPlace() =
        assertEquals(Reason.entries.toSet(), Place.entries.flatMap { it.reasons.toList() }.toSet())

    @Test fun launchersAreMarkedNeeded() =
        assertTrue(Catalog.items.filter { it.reason == Reason.HOME_SCREEN }.all { it.needed })
}
