package pk.husnexa.removephoneads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

/** Switches the filter back on after a restart or an update, if it was on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            FilterService.forgetUpdate(context)
            Update.forget(context)
        }
        if (!FilterService.wanted(context) || FilterService.running) return
        if (FilterService.otherVpn(context)) FilterService.giveWay(context)
        else if (VpnService.prepare(context) == null) FilterService.start(context)
    }
}
