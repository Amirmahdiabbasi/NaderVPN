package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import android.widget.Toast
import ir.iranajavidan.nader.MainActivity
import ir.iranajavidan.nader.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class NaderVpnService : VpnService() {
    companion object {
        const val ACTION_CONNECT = "ir.iranajavidan.nader.CONNECT"
        const val ACTION_DISCONNECT = "ir.iranajavidan.nader.DISCONNECT"
        const val EXTRA_CONFIG = "vpn_config"
        const val ACTION_STATS = "ir.iranajavidan.nader.STATS"
        const val ACTION_STATE = "ir.iranajavidan.nader.STATE"
        private const val CHANNEL_ID = "nader_vpn"
        private const val NOTIFICATION_ID = 1001
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null
    private lateinit var settingsStore: SettingsStore
    private var currentConfigName = "نادر VPN"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        settingsStore = SettingsStore(this)
        XrayCore.init(this)

        when (intent?.action) {
            ACTION_CONNECT -> {
                currentConfigName = intent.getStringExtra("config_name") ?: "نادر VPN"
                connect(intent.getStringExtra(EXTRA_CONFIG) ?: "")
            }
            ACTION_DISCONNECT -> disconnect()
        }
        return START_NOT_STICKY
    }

    private fun connect(configText: String) {
        if (running.compareAndSet(false, true).not()) return
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("در حال اتصال...", true))
        sendStateBroadcast("CONNECTING")

        scope.launch {
            try {
                val builder = Builder()
                    .setSession("Nader VPN").setMtu(1400).addAddress("10.8.0.2", 32).addRoute("0.0.0.0", 0).addRoute("::", 0)
                    .addDnsServer(settingsStore.dnsServers.split(",").firstOrNull() ?: "1.1.1.1")

                if (settingsStore.enablePerApp) {
                    builder.addDisallowedApplication(packageName)
                    settingsStore.bypassAppsList.forEach { pkg ->
                        try { builder.addDisallowedApplication(pkg) } catch (e: Exception) { Log.e("NaderVPN", "App not found: $pkg") }
                    }
                } else {
                    builder.addDisallowedApplication(packageName)
                }

                vpnInterface = builder.establish()
                check(vpnInterface != null) { "Unable to establish VPN interface" }
                
                // *** اگر حالت HYBRID بود، ابتدا سایفون را در پروسه جداگانه اجرا می‌کنیم ***
                if (settingsStore.mode == "HYBRID") {
                    val psiphonIntent = Intent(this@NaderVpnService, PsiphonService::class.java)
                    startService(psiphonIntent)
                    // صبر می‌کنیم تا سایفون پورت خود را در فایل بنویسد
                    var psiphonPort = 0
                    for (i in 0..20) {
                        kotlinx.coroutines.delay(500)
                        val portFile = java.io.File(filesDir, "psiphon_port.txt")
                        if (portFile.exists()) {
                            psiphonPort = portFile.readText().trim().toIntOrNull() ?: 0
                            if (psiphonPort > 0) break
                        }
                    }
                    if (psiphonPort == 0) throw Exception("Psiphon failed to start in time")
                    val xrayJson = prepareXrayConfig(configText, psiphonPort)
                    XrayCore.start(xrayJson, vpnInterface!!.fd) { stats -> broadcastStats(stats) }
                } else {
                    val xrayJson = prepareXrayConfig(configText)
                    XrayCore.start(xrayJson, vpnInterface!!.fd) { stats -> broadcastStats(stats) }
                }
                startStatsLoop()
                updateNotification("متصل به: $currentConfigName", true)
                sendStateBroadcast("CONNECTED")
            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا", e)
                running.set(false)
                scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
                sendStateBroadcast("FAILED")
                disconnectInternal()
            }
        }
    }

    private fun prepareXrayConfig(configText: String, psiphonPort: Int? = null): String {
        val xrayJson = try { JSONObject(configText.trim()) } catch (e: Exception) { JSONObject() }
        val dnsList = JSONArray()
        settingsStore.dnsServers.split(",").forEach { dnsList.put(it.trim()) }
        xrayJson.put("dns", JSONObject().put("servers", dnsList))
        
        val inbounds = xrayJson.optJSONArray("inbounds") ?: JSONArray()
        for (i in 0 until inbounds.length()) {
            if (settingsStore.enableSniffing) {
                inbounds.getJSONObject(i).put("sniffing", JSONObject().apply { put("enabled", true); put("destOverride", JSONArray().apply { put("http"); put("tls"); put("quic") }) })
            }
        }
        xrayJson.put("inbounds", inbounds)

        val routing = JSONObject().put("domainStrategy", settingsStore.domainStrategy)
        val rules = JSONArray()
        if (settingsStore.bypassAds) { rules.put(JSONObject().apply { put("type", "field"); put("outboundTag", "block"); put("domain", JSONArray().apply { put("geosite:category-ads-all") }) }) }
        if (settingsStore.bypassIran) { rules.put(JSONObject().apply { put("type", "field"); put("outboundTag", "direct"); put("ip", JSONArray().apply { put("geoip:ir") }); put("domain", JSONArray().apply { put("geosite:category-ir") }) }) }
        if (settingsStore.bypassLan) { rules.put(JSONObject().apply { put("type", "field"); put("outboundTag", "direct"); put("ip", JSONArray().apply { put("geoip:private") }); put("domain", JSONArray().apply { put("geosite:private") }) }) }
        routing.put("rules", rules)

        if (psiphonPort != null) {
            outbounds.put(org.json.JSONObject().apply {
                put("protocol", "socks")
                put("tag", "psiphon-proxy")
                put("settings", org.json.JSONObject().apply {
                    put("servers", JSONArray().apply {
                        put(org.json.JSONObject().apply { put("address", "127.0.0.1"); put("port", psiphonPort) })
                    })
                })
            })
            routing.put("rules", JSONArray().apply {
                put(org.json.JSONObject().apply { put("type", "field"); put("outboundTag", "psiphon-proxy"); put("network", "tcp,udp") })
            })
        }
        xrayJson.put("routing", routing)
        return xrayJson.toString()
    }

    private fun startStatsLoop() { scope.launch { while (running.get()) { try { XrayCore.getStats()?.let { broadcastStats(it) } } catch (e: Exception) {}; kotlinx.coroutines.delay(1000) } } }
    private fun broadcastStats(statsJson: String) { try { sendBroadcast(Intent(ACTION_STATS).apply { putExtra("data", statsJson) }) } catch (e: Exception) {} }
    private fun sendStateBroadcast(state: String) { try { sendBroadcast(Intent(ACTION_STATE).apply { putExtra("state", state) }) } catch (e: Exception) {} }
    private fun disconnect() { if (running.compareAndSet(true, false).not()) return; disconnectInternal() }
    private fun disconnectInternal() { sendStateBroadcast("DISCONNECTED"); scope.launch { XrayCore.stop(); runCatching { vpnInterface?.close() }; vpnInterface = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() } }
    override fun onDestroy() { XrayCore.stop(); runCatching { vpnInterface?.close() }; vpnInterface = null; running.set(false); scope.cancel(); super.onDestroy() }
    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Nader VPN", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun notification(text: String, showDisconnectAction: Boolean): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else { @Suppress("DEPRECATION") Notification.Builder(this) }
        
        val openIntent = Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
        val openPendingIntent = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE)

        builder.setContentTitle("نادر VPN").setContentText(text).setOngoing(true).setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentIntent(openPendingIntent)

        if (showDisconnectAction) {
            val disconnectIntent = Intent(this, NaderVpnService::class.java).apply { action = ACTION_DISCONNECT }
            val disconnectPendingIntent = PendingIntent.getService(this, 0, disconnectIntent, PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "قطع اتصال", disconnectPendingIntent).build())
        }
        return builder.build()
    }

    private fun updateNotification(text: String, showAction: Boolean) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification(text, showAction))
    }
}
