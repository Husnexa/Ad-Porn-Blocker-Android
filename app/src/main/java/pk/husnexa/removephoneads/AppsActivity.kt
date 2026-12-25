package pk.husnexa.removephoneads

import android.content.Intent
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Switch
import kotlin.concurrent.thread

/** For an app that does not work without its ads: leave it alone. */
class AppsActivity : Screen() {
    private var apps: List<Pair<String, String>>? = null

    override fun onStart() {
        super.onStart()
        thread {
            val first = FilterService.untouched(this)
            val open = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val list = packageManager.queryIntentActivities(open, 0).map { it.activityInfo.packageName }.distinct()
                .filter { it != packageName }
                .map { it to (lookup(it)?.first ?: it) }
                .sortedWith(compareBy({ it.first !in first }, { it.second.lowercase() }))
            runOnUiThread { apps = list; if (!isDestroyed) render() }
        }
    }

    override fun fill(page: LinearLayout, found: List<Found>) {
        page.addView(back())
        page.addView(text(getString(R.string.apps_title), 28f, bold = true, top = 4))
        page.addView(text(getString(R.string.apps_text), 16f, R.color.muted, top = 4))
        page.addView(button(R.string.servers_open, top = 14, main = false) { startActivity(Intent(this, ServersActivity::class.java)) })
        val list = apps ?: return page.addView(text(getString(R.string.working), 16f, R.color.muted, top = 20))
        val untouched = FilterService.untouched(this)
        list.forEach { (pkg, label) ->
            page.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = pressable(box())
                minimumHeight = dp(56)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                layoutParams = wide(8)
                addView(text(label, 17f).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                val toggle = Switch(context).apply {
                    isChecked = pkg !in untouched
                    contentDescription = label
                    setOnCheckedChangeListener { _, stopAds -> change(pkg, stopAds) }
                }
                addView(toggle)
                setOnClickListener { toggle.toggle() }
            })
        }
    }

    private fun change(pkg: String, stopAds: Boolean) {
        val now = FilterService.untouched(this)
        FilterService.setUntouched(this, if (stopAds) now - pkg else now + pkg)
        if (FilterService.running) FilterService.start(this)
    }
}
