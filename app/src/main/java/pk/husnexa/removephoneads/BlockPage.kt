package pk.husnexa.removephoneads

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.window.OnBackInvokedDispatcher

/**
 * Our own page over the browser's "This site can't be reached": who blocked the site, and what to do about it.
 * The browser's page itself cannot be changed. Needs "Display over other apps". Used on the main thread only.
 */
class BlockPage(private val service: Context) {

    private val windows = service.getSystemService(WindowManager::class.java)
    private var page: View? = null
    private var shown = ""
    private var closed = -QUIET

    /** Leaving the browser must take the page away too. */
    private val leaving = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = hide()
    }

    /** False when it may not be shown, so that the caller can say it in another way. */
    @SuppressLint("UnspecifiedRegisterReceiverFlag") // Both messages come from Android itself.
    fun show(site: String): Boolean {
        if (!Settings.canDrawOverlays(service)) return false
        // A browser asks several times for one page, also just after the user closed it.
        if (site == shown && (page != null || SystemClock.elapsedRealtime() - closed < QUIET)) return true
        hide() // The page of another site.
        if (!service.getSystemService(PowerManager::class.java).isInteractive || service.getSystemService(KeyguardManager::class.java).isKeyguardLocked) return true
        val view = build(site)
        // Everything outside stays usable, and touching it closes the page: the address bar, Back and Home.
        val flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val look = WindowManager.LayoutParams(-1, room() - dp(ADDRESS_BAR), type, flags, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM
            title = service.getString(R.string.app_name)
        }
        try {
            windows.addView(view, look)
        } catch (e: RuntimeException) {
            return false // Some phones have a second switch for this.
        }
        page = view
        shown = site
        if (Build.VERSION.SDK_INT >= 33) view.findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { hide() }
        @Suppress("DEPRECATION")
        val away = IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        if (Build.VERSION.SDK_INT >= 33) service.registerReceiver(leaving, away, Context.RECEIVER_EXPORTED) else service.registerReceiver(leaving, away)
        return true
    }

    /** The phone was turned, or light and dark changed: the same page again in the new size and colours. */
    fun rebuild() {
        if (page == null) return
        val site = shown
        hide()
        shown = ""
        show(site)
    }

    fun hide() {
        val view = page ?: return
        page = null
        closed = SystemClock.elapsedRealtime()
        runCatching { service.unregisterReceiver(leaving) }
        runCatching { windows.removeViewImmediate(view) }
    }

    /** The height between the bars at the top and the bottom. */
    private fun room(): Int {
        if (Build.VERSION.SDK_INT >= 30) {
            val all = windows.maximumWindowMetrics
            val bars = all.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            return all.bounds.height() - bars.top - bars.bottom
        }
        val size = Point()
        @Suppress("DEPRECATION") windows.defaultDisplay.getSize(size)
        @SuppressLint("InternalInsetResource", "DiscouragedApi") // There is no other way before Android 11.
        val id = service.resources.getIdentifier("status_bar_height", "dimen", "android")
        return size.y - if (id != 0) service.resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun build(site: String): View {
        val words = ContextThemeWrapper(inLanguage(service), R.style.App)
        fun text(s: String, size: Float, color: Int, top: Int, bold: Boolean = false) = TextView(words).apply {
            text = s
            textSize = size
            setTextColor(words.getColor(color))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
        }
        val column = LinearLayout(words).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(24))
            addView(ImageView(words).apply { setImageResource(R.drawable.logo) }, LinearLayout.LayoutParams(dp(84), dp(84)))
            addView(text(words.getString(R.string.blocked_title), 26f, R.color.ink, 20, bold = true).apply { if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true })
            // The name stays in one piece inside Urdu.
            addView(text(words.getString(R.string.blocked_site, "\u2066${site.removePrefix("www.")}\u2069"), 17f, R.color.muted, 12))
            addView(View(words).apply { setBackgroundColor(words.getColor(R.color.line)) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(24) })
            addView(text(words.getString(R.string.blocked_mistake), 16f, R.color.muted, 20))
        }
        val close = text(words.getString(R.string.blocked_close), 17f, R.color.on_button, 4, bold = true).apply {
            val shape = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(words.getColor(R.color.button)) }
            background = RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), shape, null)
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            minHeight = dp(52)
            setOnClickListener { hide() }
        }
        // With very large text only the words scroll: the button always stays on the screen.
        val whole = LinearLayout(words).apply {
            orientation = LinearLayout.VERTICAL
            addView(ScrollView(words).apply { addView(column) }, LinearLayout.LayoutParams(-1, -2, 1f))
            addView(close, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(24), dp(4), dp(24), dp(24)) })
        }
        return object : FrameLayout(words) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                if (event.action == KeyEvent.ACTION_UP) hide()
                return true
            }

            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) { hide(); return true }
                return super.dispatchTouchEvent(event)
            }
        }.apply {
            layoutDirection = words.resources.configuration.layoutDirection
            setBackgroundColor(words.getColor(R.color.page))
            addView(whole, FrameLayout.LayoutParams(-1, -2))
        }
    }

    private fun dp(v: Int) = (v * service.resources.displayMetrics.density).toInt()

    private companion object {
        /** Left free at the top, where most browsers have their address bar. */
        const val ADDRESS_BAR = 56
        const val QUIET = 3000L
    }
}
