package pk.husnexa.removephoneads

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/** Home: one button that stops ads inside apps, then help for the ads it cannot reach. */
class MainActivity : Screen() {

    private val version by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "0" }
    private var updateStatus = R.string.update_check
    private var checking = false
    private var updateButton: TextView? = null
    private var updateFailed = false
    private var adultMore = false
    /** Between "Stop ads" and the last question of Android. */
    private var starting = false
    private var watching: AppOpsManager.OnOpChangedListener? = null
    private var count: TextView? = null
    private val clock = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { showCount(); clock.postDelayed(this, 1000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android gives an old request again when it rebuilds the screen: the filter must not start by itself then.
        if (savedInstanceState != null) intent.removeExtra(START)
        // Opened again over a screen of this app (some phones and installers do that): show what was open, not a second home screen.
        if (!isTaskRoot && intent.action == Intent.ACTION_MAIN && !intent.getBooleanExtra(START, false)) finish()
    }

    // On opening, at most once an hour; the button below checks at any time.
    override fun onResume() {
        super.onResume()
        FilterService.onChange = { render() }
        FilterService.forgetUpdate(this)
        Update.onDownload = { done -> runOnUiThread { downloaded(done) } }
        tick.run()
        if (intent.getBooleanExtra(START, false)) { intent.removeExtra(START); if (!FilterService.running) startFilter() }
        else if (FilterService.wanted(this) && !FilterService.running) FilterService.bringBack(this)
        // After an update the filter already runs, so "Stop ads" is not pressed again: ask once.
        if (FilterService.running && !starting && !prefs.getBoolean(PAGE_ASKED, false)) askForPage()
        val since = System.currentTimeMillis() - prefs.getLong(CHECKED, 0)
        if (since !in 0..HOUR) checkForUpdate(byUser = false)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); this.intent = intent }

    override fun onPause() {
        FilterService.onChange = null
        Update.onDownload = null
        clock.removeCallbacks(tick)
        super.onPause()
    }

    private fun checkForUpdate(byUser: Boolean) {
        if (checking) return
        checking = true
        if (byUser) { updateStatus = R.string.update_checking; render() }
        thread {
            val result = try {
                Update.check(this)
                prefs.edit().putLong(CHECKED, System.currentTimeMillis()).apply()
                R.string.update_none
            } catch (e: Exception) {
                R.string.update_failed
            }
            runOnUiThread {
                checking = false
                if (byUser) updateStatus = result
                if (!isDestroyed) render()
            }
        }
    }

    private fun open(address: String) = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
    } catch (e: ActivityNotFoundException) {
        updateStatus = R.string.update_failed
        render()
    }

    override fun fill(page: LinearLayout, found: List<Found>) {
        val active = found.count { it.enabled }

        page.addView(languages())
        page.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = wide(4)
            addView(ImageView(context).apply { setImageResource(R.drawable.logo) }, LinearLayout.LayoutParams(dp(60), dp(60)))
            addView(column().apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) }
                addView(text(getString(R.string.app_name), 25f, bold = true))
                addView(text(getString(R.string.made_by), 15f, R.color.muted))
            })
        })
        val new = Update.ready(this)
        if (new != null) {
            page.addView(updateCard(new))
            Update.tellOnce(this, new.tag) // Seen here, so no notification about it.
        }
        page.addView(filterCard())
        page.addView(adultCard())
        if (FilterService.blocksAdult(this)) page.addView(button(R.string.site_open, top = 10, main = false) { startActivity(Intent(this, SitesActivity::class.java)) })
        page.addView(button(R.string.apps_open, top = 10, main = false) { startActivity(Intent(this, AppsActivity::class.java)) })
        page.addView(button(R.string.keep_title, top = 10, main = false) { openKeep() })

        page.addView(text(getString(R.string.ask), 21f, bold = true, top = 26))
        page.addView(
            text(
                if (active == 0) getString(R.string.none_found) else resources.getQuantityString(R.plurals.found, active, active),
                15f, R.color.muted, top = 4,
            )
        )
        Place.entries.forEach { p -> page.addView(row(p, found.count { it.enabled && it.item.reason in p.reasons })) }

        page.addView(themes())
        page.addView(button(R.string.share, top = 24, main = false) { share(found) })
        if (new == null) page.addView(text(getString(updateStatus), 17f, R.color.accent, bold = true, top = 10).apply {
            background = pressable(box())
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            tag = "update"
            setOnClickListener { checkForUpdate(byUser = true) }
        })
        page.addView(text(getString(R.string.scope), 14f, R.color.muted, top = 20))
        page.addView(text(getString(R.string.limits, Catalog.items.size), 14f, R.color.muted, top = 10))
        page.addView(text(getString(R.string.privacy), 14f, R.color.muted, top = 10))
        page.addView(text(getString(R.string.version, version), 14f, R.color.muted, top = 10))
        page.addView(text(getString(R.string.made_by), 15f, R.color.accent, bold = true).apply {
            tag = "site"
            minHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { open("https://husnexa.pk") }
        })
    }

    /** Above everything else, until the new version is installed. */
    private fun updateCard(new: Update.Release) = column().apply {
        background = box(R.color.button, R.color.button)
        setPadding(dp(18), dp(16), dp(18), dp(18))
        layoutParams = wide(16)
        addView(text(getString(R.string.update_new, new.tag.removePrefix("v")), 20f, R.color.on_button, bold = true))
        addView(text(getString(if (updateFailed) R.string.update_bad else R.string.update_get), 15f, R.color.on_button, top = 4))
        addView(text(updateWords(), 17f, R.color.button, bold = true, top = 12).apply {
            background = RippleDrawable(ColorStateList.valueOf(0x330A5FE8), box(R.color.on_button, R.color.on_button), null)
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            minHeight = dp(50)
            gravity = Gravity.CENTER
            setOnClickListener { getUpdate(new) }
            updateButton = this
        })
    }

    private fun updateWords() = Update.percent?.let { getString(R.string.update_loading, it) } ?: getString(R.string.update_do)

    /** Downloads inside the app; if the file is already here, straight to Android's question. */
    private fun getUpdate(new: Update.Release) {
        if (Update.percent != null) return
        updateFailed = false
        if (Update.downloaded(this, new)) install() else { Update.download(this, new); render() }
    }

    private fun downloaded(done: Boolean?) {
        if (done == null) { updateButton?.text = updateWords(); return }
        updateFailed = !done
        render()
        if (done) install()
    }

    private fun install() = try {
        startActivity(UpdateFile.installer(this))
    } catch (e: ActivityNotFoundException) {
        updateFailed = true
        render()
    }

    private fun openKeep() = startActivity(Intent(this, KeepActivity::class.java))

    private fun filterCard() = column().apply {
        val on = FilterService.running
        val works = on && !FilterService.privateDns
        background = box(line = if (works) R.color.good else R.color.accent)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutParams = wide(16)
        addView(text(getString(if (works) R.string.filter_on else R.string.filter_off), 24f, if (works) R.color.good else R.color.ink, bold = true))
        count = if (works) text("", 16f, R.color.muted, top = 6).also { addView(it) } else null
        showCount()
        if (!on && FilterService.taken(context)) addView(text(getString(R.string.vpn_taken), 16f, R.color.warn, top = 6))
        if (on && FilterService.lockdown(context)) {
            addView(text(getString(R.string.lockdown), 15f, R.color.warn, top = 10))
            addView(button(R.string.always_open, top = 8, main = false) { openSettings(Settings.ACTION_VPN_SETTINGS) })
        }
        if (FilterService.stoppedBefore(context)) {
            addView(text(getString(R.string.stopped_help), 15f, R.color.warn, top = 10))
            addView(button(R.string.stopped_open, top = 8, main = false) { FilterService.forgetStopped(context); openKeep() })
        }
        if (!on) addView(text(getString(R.string.filter_what), 16f, R.color.muted, top = 6))
        if (on && FilterService.privateDns) {
            addView(text(getString(R.string.private_dns), 15f, R.color.warn, top = 10))
            addView(button(R.string.go_settings, top = 8, main = false) { openSettings(Settings.ACTION_WIRELESS_SETTINGS) })
        }
        addView(button(if (on) R.string.filter_stop else R.string.filter_start, top = 14, main = !on) { if (on) FilterService.stop(context) else startFilter() }.apply { tag = "filter" })
        if (!on) addView(text(getString(R.string.filter_vpn), 14f, R.color.muted, top = 10))
    }

    private fun adultCard() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = pressable(box())
        setPadding(dp(16), dp(14), dp(16), dp(2))
        layoutParams = wide(10)
        addView(column().apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) }
            addView(text(getString(R.string.adult), 17f, bold = true))
            addView(text(getString(R.string.adult_short), 14f, R.color.muted, top = 2))
            if (adultMore) addView(text(getString(R.string.adult_text), 14f, R.color.muted, top = 6))
            addView(text(getString(if (adultMore) R.string.less else R.string.more), 15f, R.color.accent, bold = true).apply {
                tag = "more"
                minHeight = dp(48)
                gravity = Gravity.CENTER_VERTICAL
                setOnClickListener { adultMore = !adultMore; render() }
            })
        })
        val toggle = Switch(context).apply {
            isChecked = FilterService.blocksAdult(context)
            contentDescription = getString(R.string.adult)
            setOnCheckedChangeListener { _, on ->
                FilterService.setBlocksAdult(context, on)
                if (FilterService.running) { FilterService.start(context); if (on) askForPage() } else if (on) startFilter()
                render()
            }
        }
        addView(toggle)
        setOnClickListener { toggle.toggle() }
    }

    /**
     * Our own page on blocked sites needs "Display over other apps", and Android lets only the user give that.
     * So its page opens by itself, and the app comes back as soon as the switch is on.
     */
    private fun askForPage() {
        if (!FilterService.blocksAdult(this) || Settings.canDrawOverlays(this)) return
        prefs.edit().putBoolean(PAGE_ASKED, true).apply()
        stopWatching()
        val app = applicationContext
        val watch = AppOpsManager.OnOpChangedListener { _, _ ->
            clock.postDelayed({
                if (watching != null && Settings.canDrawOverlays(app)) {
                    stopWatching()
                    app.startActivity(FilterService.home(app).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                }
            }, 300)
        }
        watching = watch
        getSystemService(AppOpsManager::class.java).startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, watch)
        Toast.makeText(this, R.string.page_how, Toast.LENGTH_LONG).show()
        openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) { it.data = Uri.fromParts("package", packageName, null) }
    }

    private fun stopWatching() {
        watching?.let { getSystemService(AppOpsManager::class.java).stopWatchingMode(it) }
        watching = null
    }

    override fun onDestroy() { stopWatching(); super.onDestroy() }

    private fun showCount() {
        val n = FilterService.blocked.get()
        count?.text = resources.getQuantityString(R.plurals.blocked, n, n)
    }

    /** Android asks the user once; after that this returns at once. */
    private fun startFilter() {
        starting = true
        val ask = VpnService.prepare(this)
        if (ask != null) try {
            startActivityForResult(ask, ASK_VPN)
        } catch (e: ActivityNotFoundException) {
            starting = false
            Toast.makeText(this, R.string.filter_refused, Toast.LENGTH_LONG).show()
        } else onActivityResult(ASK_VPN, RESULT_OK, null)
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        if (request != ASK_VPN) return
        if (result != RESULT_OK) starting = false
        if (result != RESULT_OK) return Toast.makeText(this, R.string.filter_refused, Toast.LENGTH_LONG).show()
        FilterService.start(this)
        // Only for the small "ads are being stopped" note; the filter works without it.
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2) else asked()
    }

    override fun onRequestPermissionsResult(request: Int, permissions: Array<out String>, results: IntArray) = asked()

    private fun asked() { starting = false; askForPage() }

    private fun row(p: Place, count: Int) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = pressable(box())
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = wide(10)
        addView(ImageView(context).apply { setImageResource(iconOf(p)) }, LinearLayout.LayoutParams(dp(28), dp(28)))
        addView(column().apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14); marginEnd = dp(10) }
            addView(text(getString(titleOf(p)), 17f, bold = true))
            addView(text(getString(hintOf(p)), 14f, R.color.muted, top = 2))
        })
        if (count > 0) addView(text("$count", 18f, R.color.accent, bold = true).apply { layoutParams = LinearLayout.LayoutParams(-2, -2) })
        setOnClickListener { startActivity(Intent(context, PlaceActivity::class.java).putExtra(PLACE, p.ordinal)) }
    }

    /** "Auto" follows the phone. */
    private fun themes() = column().apply {
        layoutParams = wide(26)
        addView(text(getString(R.string.theme), 21f, bold = true))
        val current = prefs.getString(THEME, null)
        addView(LinearLayout(context).apply {
            layoutParams = wide(8)
            listOf(null to R.string.theme_auto, "light" to R.string.theme_light, "dark" to R.string.theme_dark).forEachIndexed { i, (value, name) ->
                addView(button(name, top = 0, main = value == current) {
                    if (value == current) return@button
                    prefs.edit().apply { if (value == null) remove(THEME) else putString(THEME, value) }.apply()
                    recreate()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = dp(8) }
                    setPadding(dp(4), dp(12), dp(4), dp(12))
                    isSelected = value == current
                })
            }
        })
    }

    private fun languages() = LinearLayout(this).apply {
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        @Suppress("DEPRECATION")
        val current = resources.configuration.locale.language.takeIf { it == "ur" || it == "hi" } ?: "en"
        listOf("en" to "English", "ur" to "اردو", "hi" to "हिन्दी").forEach { (tag, name) ->
            addView(text(name, 16f, if (tag == current) R.color.accent else R.color.muted, bold = tag == current).apply {
                layoutParams = LinearLayout.LayoutParams(-2, -2)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), dp(24), dp(8))
                minHeight = dp(48)
                isSelected = tag == current
                setOnClickListener {
                    prefs.edit().putString(LANG, tag).apply()
                    recreate()
                }
            })
        }
    }

    /** The user picks where the report goes. It holds the phone model and the apps found, nothing personal. */
    private fun share(found: List<Found>) {
        val report = buildString {
            appendLine("${getString(R.string.app_name)} $version")
            appendLine("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Build.DISPLAY}")
            appendLine("Family: $family")
            appendLine("Filter: ${if (FilterService.running) "on" else "off"}, stopped ${FilterService.blocked.get()}, private DNS ${FilterService.privateDns}, stopped by the phone ${FilterService.stoppedBefore(this@MainActivity)}")
            found.forEach { appendLine("${if (it.enabled) "ON " else "OFF"} ${it.item.pkg} (${it.item.reason})") }
            if (found.isEmpty()) appendLine("Nothing found")
        }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report), null))
    }

    companion object {
        /** Sent by the button in the top panel: switch the filter on. */
        const val START = "start"
        private const val ASK_VPN = 1
        private const val CHECKED = "checked"
        private const val THEME = "theme"
        private const val PAGE_ASKED = "page_asked"
        private const val HOUR = 60 * 60 * 1000L
    }
}
