package pk.husnexa.removephoneads

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** This context in the language and the theme chosen inside the app. */
fun inLanguage(base: Context): Context {
    val chosen = base.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    val lang = chosen.getString("lang", null)
    val theme = chosen.getString("theme", null)
    if (lang == null && theme == null) return base
    val config = Configuration(base.resources.configuration)
    if (lang != null) config.setLocale(Locale.forLanguageTag(lang))
    if (theme != null) config.uiMode = config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or
        if (theme == "dark") Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    return base.createConfigurationContext(config)
}

/** The app's name and whether it is switched on, or null when it is not on the phone. */
fun Context.lookup(pkg: String): Pair<String, Boolean>? = try {
    val info = packageManager.getApplicationInfo(pkg, 0)
    if (info.flags and ApplicationInfo.FLAG_INSTALLED == 0) null
    else packageManager.getApplicationLabel(info).toString() to info.enabled
} catch (e: PackageManager.NameNotFoundException) {
    null
}

/** What every screen shares: language, scan and look. */
abstract class Screen : Activity() {

    protected val family get() = Family.of(Build.MANUFACTURER, Build.BRAND)
    protected val rtl get() = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    protected val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    private var scroll: ScrollView? = null
    /** What the screen reader was on when this screen was left. */
    private var left: String? = null

    override fun attachBaseContext(base: Context) = super.attachBaseContext(inLanguage(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = resources.configuration.layoutDirection
    }

    // Scans again on every return, so the list is right after the user changed something in Settings.
    override fun onResume() {
        super.onResume()
        FilterService.hidePage()
        render()
    }

    override fun onPause() {
        left = readerAt(scroll)
        super.onPause()
    }

    @SuppressLint("AccessibilityFocus") // Only puts it back where the user had it.
    protected fun render() {
        val y = scroll?.scrollY ?: 0
        val reading = readerAt(scroll) ?: left
        left = null
        val page = column().apply { setPadding(dp(20), dp(12), dp(20), dp(28)) }
        fill(page, scan { lookup(it) })
        scroll = ScrollView(this).apply {
            setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    v.setPadding(b.left, b.top, b.right, b.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                }
                insets
            }
            addView(page)
            post {
                scrollTo(0, y)
                // Everything here is new, so the screen reader would start again at the top.
                if (reading != null) all(this).find { nameOf(it) == reading }?.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
            }
        }
        setContentView(scroll)
    }

    private fun all(v: View): Sequence<View> = sequence {
        yield(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) yieldAll(all(v.getChildAt(i)))
    }

    private fun readerAt(v: View?) = v?.let { all(it).find { one -> one.isAccessibilityFocused } }?.let { nameOf(it) }

    /** Finds the same thing again on the rebuilt screen. Buttons whose words change carry a tag. */
    private fun nameOf(v: View): String? {
        val words = v.tag ?: v.contentDescription ?: (v as? TextView)?.text ?: if (v.isClickable) all(v).filterIsInstance<TextView>().firstOrNull()?.text else null
        return words?.let { "${v.javaClass.simpleName} $it" }
    }

    protected abstract fun fill(page: LinearLayout, found: List<Found>)

    protected fun back() = text(if (rtl) "→" else "←", 28f, R.color.accent).apply {
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        gravity = Gravity.CENTER_VERTICAL
        contentDescription = getString(R.string.back)
        setOnClickListener { finish() }
    }

    protected fun button(label: Int, top: Int, main: Boolean = true, action: () -> Unit) =
        text(getString(label), 16f, if (main) R.color.on_button else R.color.accent, bold = true, top = top).apply {
            background = pressable(if (main) box(R.color.button, R.color.button) else box())
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            minHeight = dp(48)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { action() }
        }

    /** Numbered steps; '|' separates them. */
    protected fun steps(all: String) = column().apply {
        background = box(line = R.color.accent)
        setPadding(dp(16), dp(4), dp(16), dp(16))
        layoutParams = wide(10)
        all.split('|').forEachIndexed { i, s ->
            addView(LinearLayout(context).apply {
                layoutParams = wide(12)
                addView(text("${i + 1}", 17f, R.color.accent, bold = true).apply { layoutParams = LinearLayout.LayoutParams(dp(28), -2) })
                addView(text(s, 17f).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            })
        }
    }

    /** Opens a settings page, or the main Settings when this phone does not have that page. */
    protected fun openSettings(action: String, more: (Intent) -> Unit = {}) {
        try {
            startActivity(Intent(action).also(more))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    protected fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    protected fun box(fill: Int = R.color.card, line: Int = R.color.line) = GradientDrawable().apply {
        cornerRadius = dp(16).toFloat()
        setColor(getColor(fill))
        setStroke(dp(1), getColor(line))
    }

    protected fun pressable(shape: GradientDrawable) =
        RippleDrawable(ColorStateList.valueOf(0x333D9BFF), shape, null)

    protected fun text(s: String, size: Float, color: Int = R.color.ink, bold: Boolean = false, top: Int = 0) = TextView(this).apply {
        // English menu names inside Urdu: keep the sentence right to left and each quoted name in one piece.
        text = QUOTED.replace(s) { (if (it.value.any { c -> c in '\u0600'..'\u06FF' }) "\u2067" else "\u2066") + it.value + "\u2069" }
        textDirection = if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        textSize = size
        setTextColor(getColor(color))
        if (bold) typeface = Typeface.DEFAULT_BOLD
        if (Build.VERSION.SDK_INT >= 28 && bold && size >= 19f) isAccessibilityHeading = true
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        layoutParams = wide(top)
    }

    protected fun wide(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    protected fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    protected companion object {
        val QUOTED = Regex("\"[^\"]*\"")
        const val PREFS = "prefs"
        const val LANG = "lang"
        const val PLACE = "place"
    }
}

fun titleOf(p: Place) = when (p) {
    Place.LOCK -> R.string.lock
    Place.HOME -> R.string.home
    Place.NOTIFICATIONS -> R.string.notifications
    Place.OWN_APPS -> R.string.own_apps
    Place.POPUP -> R.string.popup
    Place.INSTALL -> R.string.install
}

fun hintOf(p: Place) = when (p) {
    Place.LOCK -> R.string.lock_s
    Place.HOME -> R.string.home_s
    Place.NOTIFICATIONS -> R.string.notifications_s
    Place.OWN_APPS -> R.string.own_apps_s
    Place.POPUP -> R.string.popup_s
    Place.INSTALL -> R.string.install_s
}

fun iconOf(p: Place) = when (p) {
    Place.LOCK -> R.drawable.ic_lock
    Place.HOME -> R.drawable.ic_home
    Place.NOTIFICATIONS -> R.drawable.ic_bell
    Place.OWN_APPS -> R.drawable.ic_apps
    Place.POPUP -> R.drawable.ic_popup
    Place.INSTALL -> R.drawable.ic_install
}

fun stepsOf(p: Place, f: Family) = when (p) {
    Place.LOCK -> when (f) {
        Family.OPPO -> R.string.st_lock_oppo
        Family.VIVO -> R.string.st_lock_vivo
        Family.SAMSUNG -> R.string.st_lock_samsung
        else -> R.string.st_lock_any
    }
    Place.HOME -> when (f) {
        Family.XIAOMI -> R.string.st_home_xiaomi
        Family.OPPO -> R.string.st_home_oppo
        Family.VIVO -> R.string.st_home_vivo
        Family.TRANSSION -> R.string.st_home_transsion
        else -> R.string.st_home_any
    }
    Place.OWN_APPS -> when (f) {
        Family.XIAOMI -> R.string.st_own_apps_xiaomi
        Family.SAMSUNG -> R.string.st_own_apps_samsung
        else -> R.string.st_own_apps_any
    }
    Place.NOTIFICATIONS -> R.string.st_notifications_any
    Place.POPUP -> R.string.st_popup_any
    Place.INSTALL -> R.string.st_install_any
}
