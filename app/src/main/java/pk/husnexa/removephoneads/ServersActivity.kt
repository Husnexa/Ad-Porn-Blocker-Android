package pk.husnexa.removephoneads

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch

/** The ad servers refused a moment ago. One of them can be allowed when an app needs it. */
class ServersActivity : Screen() {

    override fun fill(page: LinearLayout, found: List<Found>) {
        page.addView(back())
        page.addView(text(getString(R.string.servers_title), 28f, bold = true, top = 4))
        page.addView(text(getString(R.string.servers_text), 16f, R.color.muted, top = 4))
        val allowed = FilterService.allowed(this)
        val recent = FilterService.recent() - allowed
        if (allowed.isNotEmpty()) {
            page.addView(text(getString(R.string.servers_allowed), 19f, bold = true, top = 20))
            allowed.sorted().forEach { page.addView(row(it, true)) }
        }
        page.addView(text(getString(R.string.servers_recent), 19f, bold = true, top = 20))
        if (recent.isEmpty()) page.addView(text(getString(R.string.servers_none), 16f, R.color.muted, top = 8))
        recent.forEach { page.addView(row(it, false)) }
    }

    private fun row(server: String, allowed: Boolean) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = pressable(box())
        minimumHeight = dp(56)
        setPadding(dp(16), dp(8), dp(16), dp(8))
        layoutParams = wide(8)
        addView(text(server, 15f).apply { textDirection = View.TEXT_DIRECTION_LTR; layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) } })
        val toggle = Switch(context).apply {
            isChecked = allowed
            contentDescription = server
            setOnCheckedChangeListener { _, allow -> change(server, allow) }
        }
        addView(toggle)
        setOnClickListener { toggle.toggle() }
    }

    private fun change(server: String, allow: Boolean) {
        val now = FilterService.allowed(this)
        FilterService.setAllowed(this, if (allow) now + server else now - server)
        if (FilterService.running) FilterService.start(this)
        render()
    }
}
