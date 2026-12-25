package pk.husnexa.removephoneads

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** The button in the panel at the top of the phone. */
class FilterTile : TileService() {
    override fun onStartListening() = show(FilterService.running)

    // On a locked phone Android asks to unlock first, so nobody else can switch the filter off.
    override fun onClick() = if (isLocked) unlockAndRun { switch() } else switch()

    private fun switch() {
        if (FilterService.running) { FilterService.stop(this); show(false) }
        else if (VpnService.prepare(this) != null) openApp() // Android has to ask the user first
        else try { FilterService.start(this); show(true) } catch (e: IllegalStateException) { openApp() } // not allowed from here
    }

    private fun show(on: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = inLanguage(this).getString(if (!on) R.string.filter_start else if (FilterService.privateDns) R.string.filter_off else R.string.filter_on)
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val open = FilterService.home(this).putExtra(MainActivity.START, true)
            // So that an app that is already open gets the request too.
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE))
        else @Suppress("DEPRECATION") startActivityAndCollapse(open)
    }
}
