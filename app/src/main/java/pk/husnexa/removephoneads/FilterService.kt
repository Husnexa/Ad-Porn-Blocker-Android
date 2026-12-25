package pk.husnexa.removephoneads

import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.DnsResolver
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.service.quicksettings.TileService
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.widget.Toast
import java.io.DataInputStream
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.channels.FileChannel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Stops ads inside apps. Android hands this service only the name lookups ("where is ads.example.com?").
 * Known ad servers get "no such server"; every other lookup goes to the network's own DNS server.
 * All other traffic never passes through here, and nothing is sent to us or anyone else.
 */
class FilterService : VpnService() {

    private class Tunnel(val tun: ParcelFileDescriptor, val wakeRead: FileDescriptor, val wakeWrite: FileDescriptor, @Volatile var choices: Choices)
    private data class Choices(val untouched: Set<String>, val allowed: Set<String>, val adult: Boolean, val sites: Set<String>)

    @Volatile private var tunnel: Tunnel? = null
    private var reader: Thread? = null
    @Volatile private var stopping = false
    /** Opens and closes the tunnel, one step after the other. */
    private val work = Executors.newSingleThreadExecutor()
    private class Upstream(val network: Network, val servers: List<InetAddress>, val encrypted: Boolean) {
        /** The server that answered last is asked first, so a dead one does not slow down every lookup. */
        @Volatile var best = 0
    }
    /** The real network under the filter (Wi-Fi or mobile) and its DNS servers. */
    @Volatile private var upstream: Upstream? = null
    private val pool = ThreadPoolExecutor(0, 64, 20, TimeUnit.SECONDS, SynchronousQueue(), ThreadPoolExecutor.DiscardPolicy())

    private val network = object : ConnectivityManager.NetworkCallback() {
        // Android 7 does not send the DNS servers by itself when a network appears; without them no site opens.
        override fun onAvailable(n: Network) {
            if (Build.VERSION.SDK_INT < 26) getSystemService(ConnectivityManager::class.java).getLinkProperties(n)?.let { onLinkPropertiesChanged(n, it) }
        }

        override fun onLinkPropertiesChanged(n: Network, link: LinkProperties) {
            // "Automatic" Private DNS: this network's server can be asked in secret.
            val encrypted = Build.VERSION.SDK_INT >= 29 && link.isPrivateDnsActive && link.privateDnsServerName == null
            upstream = Upstream(n, link.dnsServers.sortedBy { it !is Inet4Address }, encrypted)
            // With a fixed Private DNS server Android skips every filter on the phone.
            val fixed = Build.VERSION.SDK_INT >= 28 && link.privateDnsServerName != null
            if (fixed != privateDns) { privateDns = fixed; showState() }
        }

        override fun onLost(n: Network) { if (upstream?.network == n) upstream = null }
    }

    override fun onCreate() {
        super.onCreate()
        service = this
        // Not the "default network": once the filter runs, Android reports the filter itself there.
        val real = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build() // never a VPN
        val manager = getSystemService(ConnectivityManager::class.java)
        if (Build.VERSION.SDK_INT >= 31) manager.registerBestMatchingNetworkCallback(real, network, Handler(Looper.getMainLooper()))
        else manager.requestNetwork(real, network)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { stop(); return START_NOT_STICKY }
        // Android brings the filter back by itself after ending the app. If the user has started another VPN since, leave that alone.
        if (intent == null && otherVpn(this)) { giveWay(this); stopSelf(); return START_NOT_STICKY }
        stopping = false
        try {
            goForeground()
        } catch (e: RuntimeException) {
            // Newer Android versions refuse this without the VPN permission, or from the background.
            warn(this, R.string.stopped)
            stopSelf()
            return START_NOT_STICKY
        }
        // Also called with the filter running, after a choice changed.
        work.execute { restart() }
        return START_STICKY
    }

    private fun restart() {
        val choices = Choices(untouched(this), allowed(this), blocksAdult(this), allowedSites(this))
        val now = tunnel
        // Opening the tunnel anew cuts other apps' connections before Android 12, so only when Android itself has to know the change:
        // which apps are left alone. Everything else the running filter just does differently from now on.
        if (now != null && now.choices.untouched == choices.untouched && reader?.isAlive == true) {
            now.choices = choices
            main.post { if (!stopping) setOn(true) }
            return
        }
        if (tunnel != null) {
            // Close it completely first. If the new one follows too early, Android keeps the old network.
            close()
            reader?.join(2000)
            Thread.sleep(500)
        }
        val fresh = try { if (stopping) null else open(choices) } catch (e: Exception) { null }
        if (fresh == null) { main.post { fail() }; return }
        tunnel = fresh
        reader = thread(name = "filter") { run(fresh) }
        main.post { if (!stopping) setOn(true) }
    }

    private val page by lazy { BlockPage(this) }
    private var said = -MOMENT
    /** The browser only says that the site cannot be reached, so say who blocked it. */
    private fun sayBlocked(site: String) = main.post {
        val now = SystemClock.elapsedRealtime()
        // A browser asks several times for one page. The line at the bottom needs notifications to be allowed.
        if (stopping || page.show(site) || now - said < 5000) return@post
        said = now
        Toast.makeText(this, inLanguage(this).getString(R.string.blocked_by), Toast.LENGTH_LONG).show()
    }

    override fun onConfigurationChanged(new: Configuration) { super.onConfigurationChanged(new); page.rebuild() }

    /** The filter ended by itself: never keep saying that ads are being stopped. */
    private fun fail() {
        if (stopping) return
        stop()
        warn(this, R.string.stopped)
    }

    /** Another VPN app took over (Android allows one at a time), or the user ended it in Settings. Say so: ads are back. */
    override fun onRevoke() {
        // Android does not call this on the main thread, where everything else about on and off happens.
        main.post {
            prefs(this).edit().putBoolean(TAKEN, true).apply()
            stop()
            warn(this, R.string.vpn_taken)
        }
    }

    override fun onDestroy() {
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(network)
        stopping = true
        page.hide()
        work.execute { close() }
        work.shutdown()
        pool.shutdownNow()
        running = false
        if (service === this) service = null
        changed()
        super.onDestroy()
    }

    private fun stop() {
        stopping = true
        setOn(false)
        work.execute { close() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun setOn(on: Boolean) {
        prefs(this).edit().putBoolean(ON, on).apply { if (on) remove(TAKEN) }.apply()
        running = on
        CheckJob.set(this, on)
        if (on) getSystemService(NotificationManager::class.java).cancel(2)
        showState()
    }

    /** Screen, note and panel button say the same. */
    private fun showState() {
        changed()
        if (running) getSystemService(NotificationManager::class.java).notify(1, state())
        TileService.requestListeningState(this, ComponentName(this, FilterTile::class.java))
    }

    private fun open(choices: Choices): Tunnel? {
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(MTU)
            .addAddress(ADDRESS, 32)
            .addDnsServer(DNS)
            .addRoute(DNS, 32)
            .allowFamily(OsConstants.AF_INET)
            .allowFamily(OsConstants.AF_INET6)
            .setConfigureIntent(openApp(this))
        if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false)
        // No allowBypass(): with it, connections opened while the filter ran hang after it ends instead of closing (measured on 7, 11, 13, 15).
        // Android 9 counts a VPN with few routes as "no internet", and browsers then ask the real network's DNS server themselves.
        // More than 150 routes are enough for it. These addresses are reserved for examples; nothing is there.
        if (Build.VERSION.SDK_INT == 28) for (i in 0..159) builder.addRoute("192.0.2.$i", 32)
        // This app itself stays outside, so its forwarded lookups do not come back in a circle.
        for (app in choices.untouched + packageName) try {
            builder.addDisallowedApplication(app)
        } catch (e: PackageManager.NameNotFoundException) {
            // Removed since the user chose it.
        }
        val tun = builder.establish() ?: return null
        val pipe = Os.pipe()
        return Tunnel(tun, pipe[0], pipe[1], choices)
    }

    private fun close() {
        tunnel?.let { runCatching { Os.write(it.wakeWrite, ByteArray(1), 0, 1) } }
        tunnel = null
    }

    private fun run(t: Tunnel) {
        val ads = list(this)
        val adult = adultSites(this)
        val input = FileInputStream(t.tun.fileDescriptor)
        val output = FileOutputStream(t.tun.fileDescriptor)
        val lock = Any()
        var open = true
        fun send(packet: ByteArray) = synchronized(lock) {
            if (open) try { output.write(packet) } catch (e: IOException) { /* the lookup is asked again */ }
        }
        val buffer = ByteArray(MTU)
        val polls = arrayOf(t.tun.fileDescriptor, t.wakeRead).map { StructPollfd().apply { fd = it; events = OsConstants.POLLIN.toShort() } }.toTypedArray()
        try {
            while (true) {
                try { Os.poll(polls, -1) } catch (e: ErrnoException) { if (e.errno == OsConstants.EINTR) continue else throw e }
                if (polls[1].revents.toInt() != 0) break
                val size = input.read(buffer)
                if (size < 0) throw IOException()
                if (size == 0) continue
                val lookup = Lookup.read(buffer, size) ?: continue
                val choices = t.choices
                val isAd = lookup.name in ads
                if (isAd && !choices.allowed.covers(lookup.name)) {
                    if (remember(lookup.name.lowercase())) blocked.incrementAndGet()
                    send(lookup.refuse(3))
                    continue
                }
                val isAdult = lookup.name in adult
                if (isAdult && choices.adult && !choices.sites.covers(lookup.name)) { send(lookup.refuse(3)); sayBlocked(lookup.name); continue }
                val safe = AdultSites.safeSearch(lookup.name)
                // A switch decides about these, so the phone asks for them again soon and the switch works at once.
                val life = if (isAd || isAdult || safe != null) 5 else 60
                pool.execute { send(if (safe != null && choices.adult) safeSearch(lookup, safe, life) else forward(lookup, life)) }
            }
        } catch (e: IOException) {
            // The tunnel is gone. Android normally calls onRevoke or onDestroy; give it a moment.
            main.postDelayed({ if (tunnel === t) fail() }, 2000)
        } catch (e: ErrnoException) {
            main.postDelayed({ if (tunnel === t) fail() }, 2000)
        } finally {
            synchronized(lock) { open = false }
            runCatching { t.tun.close() }
            runCatching { Os.close(t.wakeRead) }
            runCatching { Os.close(t.wakeWrite) }
        }
    }

    private fun forward(lookup: Lookup, life: Int) = ask(lookup.question)?.let { lookup.reply(Lookup.brief(it, life)) } ?: lookup.refuse(2)

    private fun safeSearch(lookup: Lookup, server: String, life: Int): ByteArray {
        if (!lookup.wantsAddress) return lookup.refuse(0) // other records could lead around it
        return ask(lookup.questionFor(server))?.let { lookup.answerWith(Lookup.brief(it, life)) } ?: lookup.refuse(2)
    }

    private fun ask(question: ByteArray): ByteArray? {
        val real = upstream ?: return null
        if (Build.VERSION.SDK_INT >= 29 && real.encrypted) askSecretly(real.network, question)?.let { return it }
        val servers = real.servers.take(3)
        val first = real.best
        for (i in servers.indices) try {
            val at = (first + i) % servers.size
            val server = servers[at]
            DatagramSocket().use { socket ->
                real.network.bindSocket(socket)
                socket.soTimeout = 3000
                socket.connect(server, 53)
                socket.send(DatagramPacket(question, question.size))
                val answer = DatagramPacket(ByteArray(MTU - 28), MTU - 28)
                do socket.receive(answer) while (answer.length < 12 || answer.data[0] != question[0] || answer.data[1] != question[1])
                val short = answer.data[2].toInt() and 2 != 0
                val full = if (short) askInFull(real.network, server, question) else answer.data.copyOf(answer.length)
                if (full != null) { real.best = at; return full }
            }
        } catch (e: IOException) {
            // Try the network's next server.
        }
        return null
    }

    /** Lets Android ask, which encrypts the question where the network's server can do that. Without the filter it would do the same. */
    @TargetApi(29)
    private fun askSecretly(network: Network, question: ByteArray): ByteArray? {
        val done = CountDownLatch(1)
        var found: ByteArray? = null
        val cancel = CancellationSignal()
        DnsResolver.getInstance().rawQuery(network, question, DnsResolver.FLAG_EMPTY, { it.run() }, cancel, object : DnsResolver.Callback<ByteArray> {
            override fun onAnswer(answer: ByteArray, code: Int) { found = answer; done.countDown() }
            override fun onError(e: DnsResolver.DnsException) = done.countDown()
        })
        try { if (!done.await(5, TimeUnit.SECONDS)) cancel.cancel() } catch (e: InterruptedException) { return null }
        val answer = found?.takeIf { it.size in 12..MTU - 28 } ?: return null
        return answer.copyOf().also { it[0] = question[0]; it[1] = question[1] }
    }

    /** The server said its answer did not fit. Over TCP it gives all of it; the asking app could not do that through the filter. */
    private fun askInFull(network: Network, server: InetAddress, question: ByteArray): ByteArray? = try {
        network.socketFactory.createSocket().use { socket ->
            socket.soTimeout = 3000
            socket.connect(InetSocketAddress(server, 53), 3000)
            socket.getOutputStream().write(byteArrayOf((question.size shr 8).toByte(), question.size.toByte()) + question)
            val input = DataInputStream(socket.getInputStream())
            val size = input.readUnsignedShort()
            if (size in 12..MTU - 28) ByteArray(size).also { input.readFully(it) } else null
        }
    } catch (e: IOException) {
        null
    }

    private fun goForeground() {
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, state(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
        else startForeground(1, state())
    }

    private fun state() = (if (privateDns) note(this, R.string.filter_off, R.string.private_dns) else note(this, R.string.filter_on, null)).setOngoing(true).build()

    companion object {
        private const val STOP = "stop"
        private const val CHANNEL = "filter"
        /** Apart from the lasting note, so that hiding that one does not hide "ads are back". */
        private const val WARNINGS = "warnings"
        private const val UPDATES = "updates"
        private const val UPDATE_NOTE = 3
        private const val ADDRESS = "10.111.222.1"
        private const val MTU = 4096
        private const val DNS = "10.111.222.2"
        private const val ON = "filter_on"
        private const val ADULT = "adult"
        private const val TAKEN = "vpn_taken"
        private const val UNTOUCHED = "untouched"
        private const val ALLOWED = "allowed"
        private const val SITES = "allowed_sites"
        private const val STOPPED = "stopped"
        private const val MOMENT = 3 * 60 * 1000L

        @Volatile var running = false; private set
        @Volatile var privateDns = false; private set
        /** Only between onCreate and onDestroy. */
        @SuppressLint("StaticFieldLeak") private var service: FilterService? = null
        /**
         * "Block connections without VPN" is on in the phone's settings. Nothing but the filter's own server goes through it,
         * so with this setting the internet stops. Asked each time, because it can change while the filter runs. Before Android 10 there is no call for it, but the setting can be read.
         */
        fun lockdown(context: Context): Boolean = if (!running) false else if (Build.VERSION.SDK_INT >= 29) service?.isLockdownEnabled == true else try {
            Settings.Secure.getString(context.contentResolver, "always_on_vpn_app") == context.packageName &&
                Settings.Secure.getInt(context.contentResolver, "always_on_vpn_lockdown", 0) != 0
        } catch (e: SecurityException) {
            false
        }
        /** This app is opened: the page over the browser must not cover it. */
        fun hidePage() { service?.page?.hide() }
        /** Lookups of ad servers refused since the filter started. */
        val blocked = AtomicInteger()
        /** Set by the visible screen; always called on the main thread. */
        var onChange: (() -> Unit)? = null

        private val main = Handler(Looper.getMainLooper())
        private fun changed() { main.post { onChange?.invoke() } }

        private fun note(context: Context, title: Int, text: Int?, warning: Boolean = false): Notification.Builder {
            val words = inLanguage(context)
            val builder = if (Build.VERSION.SDK_INT >= 26) {
                context.getSystemService(NotificationManager::class.java)
                    .createNotificationChannel(
                        if (warning) NotificationChannel(WARNINGS, words.getString(R.string.filter_off), NotificationManager.IMPORTANCE_DEFAULT)
                        else NotificationChannel(CHANNEL, words.getString(R.string.filter_on), NotificationManager.IMPORTANCE_LOW),
                    )
                Notification.Builder(context, if (warning) WARNINGS else CHANNEL)
            } else @Suppress("DEPRECATION") Notification.Builder(context)
            if (text != null) builder.setContentText(words.getString(text)).setStyle(Notification.BigTextStyle().bigText(words.getString(text)))
            return builder.setSmallIcon(R.drawable.ic_shield).setContentTitle(words.getString(title)).setContentIntent(openApp(context))
        }

        private fun openApp(context: Context) =
            PendingIntent.getActivity(context, 0, home(context), PendingIntent.FLAG_IMMUTABLE)

        /** The same request as the app's icon sends. Any other would put a second home screen on top of the open one. */
        fun home(context: Context): Intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /** Says that ads are back, and why. */
        private fun warn(context: Context, why: Int) = context.getSystemService(NotificationManager::class.java)
            .notify(2, note(context, R.string.filter_off, why, warning = true).setAutoCancel(true).setOnlyAlertOnce(true).build())

        /** Says once that a newer version is out. Touching it opens the app, where the button is at the top. */
        fun tellUpdate(context: Context) {
            val new = Update.ready(context) ?: return
            val manager = context.getSystemService(NotificationManager::class.java)
            if (!manager.areNotificationsEnabled() || !Update.tellOnce(context, new.tag)) return
            val words = inLanguage(context)
            val builder = if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel(UPDATES, words.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT))
                Notification.Builder(context, UPDATES)
            } else @Suppress("DEPRECATION") Notification.Builder(context)
            manager.notify(UPDATE_NOTE, builder.setSmallIcon(R.drawable.ic_shield).setContentTitle(words.getString(R.string.update_new, new.tag.removePrefix("v")))
                .setContentText(words.getString(R.string.update_tap)).setContentIntent(openApp(context)).setAutoCancel(true).build())
        }

        fun forgetUpdate(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(UPDATE_NOTE)

        /** True if the filter should run but the phone stopped it. Not right after a restart or an update: then it is still on its way. */
        fun wasStopped(context: Context): Boolean {
            val updated = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
            return wanted(context) && !running && SystemClock.elapsedRealtime() > MOMENT && System.currentTimeMillis() - updated > MOMENT
        }

        /** True while another app's VPN runs. Asking Android for permission would already end that one. */
        fun otherVpn(context: Context): Boolean {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            @Suppress("DEPRECATION")
            return manager.allNetworks.any { n ->
                manager.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true &&
                    manager.getLinkProperties(n)?.linkAddresses?.none { it.address.hostAddress == ADDRESS } == true
            }
        }

        /** The user started another VPN while the filter was not running: say so instead of pushing it out. */
        fun giveWay(context: Context) {
            prefs(context).edit().putBoolean(ON, false).putBoolean(TAKEN, true).apply()
            CheckJob.set(context, false)
            warn(context, R.string.vpn_taken)
            changed()
        }

        /** Remembers that it happened, so the home screen can offer help, and starts the filter again if Android lets it. */
        fun bringBack(context: Context) {
            if (otherVpn(context)) return giveWay(context)
            if (VpnService.prepare(context) != null) {
                // The permission is gone: only the user can start it again. Say so once, not at every check.
                prefs(context).edit().putBoolean(ON, false).apply()
                CheckJob.set(context, false)
                warn(context, R.string.stopped)
                changed()
                return
            }
            if (wasStopped(context)) prefs(context).edit().putBoolean(STOPPED, true).apply()
            try {
                start(context)
                return
            } catch (e: IllegalStateException) {
                // Newer Android versions do not let an app start this from the background.
            }
            warn(context, R.string.stopped)
        }

        fun stoppedBefore(context: Context) = prefs(context).getBoolean(STOPPED, false)
        fun forgetStopped(context: Context) = prefs(context).edit().remove(STOPPED).apply()

        private val names = object : LinkedHashMap<String, Long>(16, .75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>) = size > 60
        }
        /** False when it was asked a moment ago: apps ask for each server two times or more, and that is one ad request. */
        private fun remember(name: String): Boolean = synchronized(names) {
            val now = SystemClock.elapsedRealtime()
            val before = names.put(name, now)
            before == null || now - before > 5000
        }
        /** The ad servers refused last, newest first. Only kept in memory. */
        fun recent(): List<String> = synchronized(names) { names.keys.reversed() }
        /** Ad servers the user lets through. */
        fun allowed(context: Context): Set<String> = prefs(context).getStringSet(ALLOWED, null).orEmpty().toSet()
        fun setAllowed(context: Context, servers: Set<String>) = prefs(context).edit().putStringSet(ALLOWED, servers).apply()

        /** Sites the user opens again although they are on the 18+ list. */
        fun allowedSites(context: Context): Set<String> = prefs(context).getStringSet(SITES, null).orEmpty().toSet()
        fun setAllowedSites(context: Context, sites: Set<String>) = prefs(context).edit().putStringSet(SITES, sites).apply()
        fun isAdult(context: Context, site: String) = site in adultSites(context)

        private var ads: AdServers? = null
        @Synchronized private fun list(context: Context) = ads ?: AdServers(context.assets.open("adservers.txt")).also { ads = it }

        private var adult: AdultSites? = null
        @Synchronized private fun adultSites(context: Context) = adult ?: context.assets.openFd("adultsites.bin").use { file ->
            AdultSites(file.createInputStream().channel.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.length))
        }.also { adult = it }

        /** On until the user switches it off: the app's name promises it. */
        fun blocksAdult(context: Context) = prefs(context).getBoolean(ADULT, true)
        fun setBlocksAdult(context: Context, on: Boolean) = prefs(context).edit().putBoolean(ADULT, on).apply()

        private fun prefs(context: Context) = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        fun wanted(context: Context) = prefs(context).getBoolean(ON, false)
        /** True after another VPN pushed the filter out, until it is switched on again. */
        fun taken(context: Context) = prefs(context).getBoolean(TAKEN, false)
        fun untouched(context: Context): Set<String> = prefs(context).getStringSet(UNTOUCHED, null).orEmpty().toSet()
        fun setUntouched(context: Context, apps: Set<String>) = prefs(context).edit().putStringSet(UNTOUCHED, apps).apply()

        fun start(context: Context) {
            val intent = Intent(context, FilterService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun stop(context: Context) { context.startService(Intent(context, FilterService::class.java).setAction(STOP)) }
    }
}
