package pk.husnexa.removephoneads

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch

/** One site from the 18+ list can be opened again. The name is typed: no list of what was visited is kept or shown. */
class SitesActivity : Screen() {
    private var message: String? = null
    private var typed = ""

    override fun fill(page: LinearLayout, found: List<Found>) {
        page.addView(back())
        page.addView(text(getString(R.string.site_title), 28f, bold = true, top = 4))
        page.addView(text(getString(R.string.site_text), 16f, R.color.muted, top = 4))
        val field = EditText(this).apply {
            hint = "example.com"
            setText(typed)
            tag = "site" // no contentDescription: a screen reader would read that instead of what was typed
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_DONE
            textDirection = View.TEXT_DIRECTION_LTR
            textSize = 18f
            setTextColor(getColor(R.color.ink))
            setHintTextColor(getColor(R.color.muted))
            background = box()
            minHeight = dp(52)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = wide(14)
        }
        field.setOnEditorActionListener { _, _, _ -> allow(field.text.toString()); true }
        page.addView(field)
        page.addView(button(R.string.site_allow, top = 10) { allow(field.text.toString()) }.apply { tag = "allow" })
        message?.let { page.addView(text(it, 16f, R.color.warn, top = 10)) }
        val sites = FilterService.allowedSites(this)
        if (sites.isEmpty()) return
        page.addView(text(getString(R.string.site_allowed), 19f, bold = true, top = 20))
        sites.sorted().forEach { page.addView(row(it)) }
    }

    private fun row(site: String) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = pressable(box())
        minimumHeight = dp(56)
        setPadding(dp(16), dp(8), dp(16), dp(8))
        layoutParams = wide(8)
        addView(text(site, 15f).apply { textDirection = View.TEXT_DIRECTION_LTR; layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) } })
        val toggle = Switch(context).apply {
            isChecked = true
            contentDescription = site
            setOnCheckedChangeListener { _, _ -> change(FilterService.allowedSites(context) - site, null) }
        }
        addView(toggle)
        setOnClickListener { toggle.toggle() }
    }

    private fun allow(words: String) {
        typed = words
        val site = AdultSites.siteOf(typed)
        val now = FilterService.allowedSites(this)
        when {
            site == null -> change(now, getString(R.string.site_wrong))
            !FilterService.isAdult(this, site) -> change(now, getString(R.string.site_free, site))
            else -> { typed = ""; change(now + site, null) }
        }
    }

    private fun change(sites: Set<String>, say: String?) {
        message = say
        if (sites != FilterService.allowedSites(this)) {
            FilterService.setAllowedSites(this, sites)
            if (FilterService.running) FilterService.start(this)
        }
        render()
    }
}
