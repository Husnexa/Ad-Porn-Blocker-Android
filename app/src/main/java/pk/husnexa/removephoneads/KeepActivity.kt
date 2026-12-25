package pk.husnexa.removephoneads

import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.LinearLayout

/** Many phones stop apps in the background to save battery, and the filter with them. Here is how to prevent that. */
class KeepActivity : Screen() {

    override fun fill(page: LinearLayout, found: List<Found>) {
        val xiaomi = family == Family.XIAOMI
        page.addView(back())
        page.addView(text(getString(R.string.keep_title), 28f, bold = true, top = 4))
        page.addView(text(getString(R.string.keep_text), 16f, R.color.muted, top = 4))

        page.addView(steps(getString(if (xiaomi) R.string.keep_steps_xiaomi else R.string.keep_steps)))
        if (xiaomi) page.addView(button(R.string.keep_autostart, top = 10, main = false) { openAutostart() })
        page.addView(button(R.string.keep_app, top = 10, main = false) { openThisApp() })
        page.addView(text(getString(R.string.steps_note), 14f, R.color.muted, top = 8))

        page.addView(text(getString(R.string.always_title), 19f, bold = true, top = 24))
        page.addView(steps(getString(R.string.always_steps)))
        page.addView(text(getString(R.string.always_warn), 15f, R.color.warn, top = 8))
        page.addView(button(R.string.always_open, top = 10, main = false) { openSettings(Settings.ACTION_VPN_SETTINGS) })

        page.addView(text(getString(R.string.tile_title), 19f, bold = true, top = 24))
        page.addView(text(getString(if (Build.VERSION.SDK_INT >= 33) R.string.tile_text else R.string.tile_steps), 16f, R.color.muted, top = 4))
        if (Build.VERSION.SDK_INT >= 33) page.addView(button(R.string.tile_add, top = 10, main = false) {
            getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(this, FilterTile::class.java), getString(R.string.filter_start), Icon.createWithResource(this, R.drawable.ic_shield), mainExecutor,
            ) {}
        })
    }

    private fun openThisApp() = openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) { it.data = Uri.fromParts("package", packageName, null) }

    /** Xiaomi's list of apps that may start by themselves. Its place differs between versions. */
    private fun openAutostart() = try {
        startActivity(Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
    } catch (e: ActivityNotFoundException) {
        openThisApp()
    } catch (e: SecurityException) {
        openThisApp()
    }
}
