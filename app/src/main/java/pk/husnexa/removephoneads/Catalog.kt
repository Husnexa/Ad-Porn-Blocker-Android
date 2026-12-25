package pk.husnexa.removephoneads

/** Why an item is on the list. Each reason has its own plain-language text in strings.xml. */
enum class Reason { AD_SERVICE, LOCK_SCREEN, INSTALLER, STORE, BROWSER, SIDE_SCREEN, APP_WITH_ADS, TRACKING, HOME_SCREEN }

/** Where people see ads, in the order they complain about it. One reason can belong to several places. */
enum class Place(vararg val reasons: Reason) {
    LOCK(Reason.LOCK_SCREEN),
    HOME(Reason.HOME_SCREEN, Reason.SIDE_SCREEN, Reason.STORE),
    NOTIFICATIONS(Reason.STORE, Reason.BROWSER),
    OWN_APPS(Reason.AD_SERVICE, Reason.APP_WITH_ADS, Reason.BROWSER, Reason.TRACKING),
    POPUP,
    INSTALL(Reason.INSTALLER),
}

/** [needed]: the phone relies on this app, so it must never be offered for removal. */
data class Item(val pkg: String, val reason: Reason, val needed: Boolean = false)

enum class Family(val title: String, private vararg val makers: String) {
    XIAOMI("Xiaomi / Redmi / Mi / Poco", "xiaomi", "redmi", "poco"),
    OPPO("Oppo / Realme / OnePlus", "oppo", "realme", "oneplus"),
    TRANSSION("Infinix / Tecno / itel", "infinix", "tecno", "itel", "transsion"),
    VIVO("Vivo / iQOO", "vivo", "iqoo"),
    SAMSUNG("Samsung", "samsung"),
    OTHER("");

    companion object {
        fun of(manufacturer: String, brand: String): Family {
            val words = "$manufacturer $brand".lowercase().split(' ')
            return entries.firstOrNull { f -> f.makers.any { m -> words.any { it.startsWith(m) } } } ?: OTHER
        }
    }
}

/**
 * Known sources of a phone's own ads. Checked by package name only, not yet proven on real phones.
 * Every name here must also be in the <queries> block of AndroidManifest.xml (CatalogTest checks it).
 */
object Catalog {
    val items: List<Item> = buildList {
        fun add(reason: Reason, vararg pkgs: String) = pkgs.forEach { add(Item(it, reason)) }

        add(Reason.AD_SERVICE, "com.miui.msa.global", "com.miui.systemAdSolution", "com.oplus.commercial", "com.opos.ads")
        add(
            Reason.LOCK_SCREEN, "com.miui.android.fashiongallery", "com.mfashiongallery.emag", "com.glance.internet",
            "com.heytap.pictorial", "com.transsion.magazineservice.hios", "com.transsion.magazineservice.xos",
            "com.vivo.magazine", "com.huawei.magazine", "com.hihonor.magazine",
        )
        add(
            Reason.INSTALLER, "com.aura.oobe.samsung", "com.aura.oobe.samsung.gl", "com.aura.oobe.motorola",
            "com.ironsource.appcloud.oobe", "com.ironsource.appcloud.oobe.huawei", "com.dti.samsung", "com.dti.motorola",
            "com.samsung.android.app.omcagent", "com.samsung.android.mapsagent", "com.samsung.preloadapp",
            "com.facebook.system", "com.facebook.appmanager",
        )
        add(Reason.STORE, "com.xiaomi.mipicks", "com.heytap.market", "com.oppo.market", "com.transsnet.store", "com.vivo.appstore")
        add(Reason.BROWSER, "com.mi.globalbrowser", "com.heytap.browser", "com.nearme.browser", "com.transsion.phoenix", "com.vivo.browser")
        add(
            Reason.SIDE_SCREEN, "com.mi.android.globalminusscreen", "com.mi.globalminusscreen",
            "com.samsung.android.app.spage", "com.vivo.hiboard",
        )
        add(
            Reason.APP_WITH_ADS, "com.miui.player", "com.miui.videoplayer", "com.miui.hybrid", "com.nearme.instant.platform",
            "com.oppo.instant.local.service", "com.transsion.magicshow", "com.transsion.phonemaster",
            "com.transsion.filemanagerx", "com.infinix.xshare", "com.transsnet.moreplus",
        )
        add(Reason.TRACKING, "com.miui.analytics", "com.nearme.statistics.rom", "com.samsung.android.rubin.app")
        listOf("com.transsion.XOSLauncher", "com.transsion.hilauncher").forEach { add(Item(it, Reason.HOME_SCREEN, needed = true)) }
        add(Item("com.sec.android.app.samsungapps", Reason.STORE, needed = true))
        // On Infinix phones the keyboard depends on this app.
        add(Item("com.facemoji.lite.transsion", Reason.APP_WITH_ADS, needed = true))
    }
}

/** The phone's name for the user. Many makers already put their own name in the model. */
fun phoneName(manufacturer: String, brand: String, model: String): String {
    val family = Family.of(manufacturer, brand)
    val name = if (model.startsWith(manufacturer, true) || model.startsWith(brand, true)) model else "$brand $model"
    return if (family == Family.OTHER) name else "$name\n${family.title}"
}

data class Found(val item: Item, val label: String, val enabled: Boolean)

/** [lookup] returns the app's name and whether it is switched on, or null when it is not on the phone. */
fun scan(lookup: (String) -> Pair<String, Boolean>?): List<Found> =
    Catalog.items.mapNotNull { item -> lookup(item.pkg)?.let { Found(item, it.first, it.second) } }
        .sortedWith(compareBy({ !it.enabled }, { it.item.needed }, { it.item.reason }, { it.label.lowercase() }))
