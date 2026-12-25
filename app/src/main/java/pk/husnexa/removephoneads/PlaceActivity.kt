package pk.husnexa.removephoneads

import android.net.Uri
import android.provider.Settings
import android.widget.LinearLayout

/** One place where ads show up: the apps behind it and the ways to switch it off. */
class PlaceActivity : Screen() {

    override fun fill(page: LinearLayout, found: List<Found>) {
        val place = Place.entries[intent.getIntExtra(PLACE, 0)]
        val here = found.filter { it.item.reason in place.reasons }

        page.addView(back())
        page.addView(text(getString(titleOf(place)), 28f, bold = true, top = 4))
        page.addView(text(getString(hintOf(place)), 16f, R.color.muted, top = 4))

        page.addView(text(getString(R.string.steps), 19f, bold = true, top = 24))
        page.addView(steps(getString(stepsOf(place, family))))
        settingsFor(place)?.let { page.addView(button(R.string.go_settings, top = 10, main = false) { openSettings(it) }) }
        page.addView(text(getString(R.string.steps_note), 14f, R.color.muted, top = 8))

        if (place.reasons.isEmpty()) return
        page.addView(text(getString(R.string.apps_here), 19f, bold = true, top = 24))
        if (here.isEmpty()) page.addView(text(getString(R.string.none_here), 16f, R.color.muted, top = 8))
        here.forEach { page.addView(card(it)) }
    }

    private fun card(f: Found) = column().apply {
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = box()
        layoutParams = wide(10)
        addView(text(f.label, 18f, bold = true))
        addView(text(getString(why(f.item.reason)), 15f, R.color.muted, top = 4))
        if (f.item.needed) addView(text(getString(R.string.needed), 14f, R.color.warn, top = 6))
        if (!f.enabled) addView(text(getString(R.string.already_off), 14f, R.color.good, bold = true, top = 6))
        addView(button(R.string.open_settings, top = 12, main = false) {
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) { it.data = Uri.fromParts("package", f.item.pkg, null) }
        })
    }

    private fun settingsFor(p: Place) = when (p) {
        Place.POPUP -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
        Place.INSTALL -> Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS
        Place.LOCK, Place.OWN_APPS -> Settings.ACTION_SETTINGS
        Place.HOME, Place.NOTIFICATIONS -> null
    }

    private fun why(r: Reason) = when (r) {
        Reason.AD_SERVICE -> R.string.why_ad_service
        Reason.LOCK_SCREEN -> R.string.why_lock_screen
        Reason.INSTALLER -> R.string.why_installer
        Reason.STORE -> R.string.why_store
        Reason.BROWSER -> R.string.why_browser
        Reason.SIDE_SCREEN -> R.string.why_side_screen
        Reason.APP_WITH_ADS -> R.string.why_app_with_ads
        Reason.TRACKING -> R.string.why_tracking
        Reason.HOME_SCREEN -> R.string.why_home_screen
    }
}
