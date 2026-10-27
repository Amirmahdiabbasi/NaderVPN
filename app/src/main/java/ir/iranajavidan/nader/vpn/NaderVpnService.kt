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
        try {
            settingsStore = SettingsStore(this)
            XrayCore.init(this)

            when (intent?.action) {
                ACTION_CONNECT -> {
                    currentConfigName = intent.getStringExtra("config_name") ?: "نادر VPN"
                    connect(intent.getStringExtra(EXTRA_CONFIG) ?: "")
                }
                ACTION_DISCONNECT -> disconnect()
            }
        } catch (e: Throwable) {
            Log.e("NaderVPN", "Service start error", e)
        }
        return START_NOT_STICKY
    }

    private fun connect(configText: String) {
        if (running.compareAndSet(false, true).not()) return
        
        // ۱. ایجاد TUN با تنظیمات استاندارد
        try {
            createNotificationChannel()
            startForeground(NOTIFICATION_ID, notification("در حال اتصال...", true))
            sendStateBroadcast("CONNECTING")
        } catch (e: Throwable) {
            Log.e("NaderVPN", "Foreground start error", e)
        }

        scope.launch {
            try {
                // ۲. ساخت Tun (MTU و DNS)
                val builder = Builder()
                    .setSession("Nader VPN")
                    .setMtu(1400)
                    .addAddress("10.8.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0)
                    .addDnsServer(settingsStore.dnsServers.split(",").firstOrNull() ?: "1.1.1.1")
                    .addDisallowedApplication(packageName)

                vpnInterface = builder.establish()
                checkNotNull(vpnInterface) { "Unable to establish VPN interface" }
                
                // ۳. آماده‌سازی JSON نهایی (تزریق Sniffing و DNS)
                val xrayJson = prepareXrayConfig(configText)
                
                // ۴. اجرای هسته
                val isStarted = XrayCore.start(xrayJson, vpnInterface!!.fd) { stats -> broadcastStats(stats) }
                
                if (!isStarted) throw Exception("هسته Xray نتوانست اجرا شود. کانفیگ را بررسی کنید.")

                // ۵. موفقیت
                startStatsLoop()
                updateNotification("متصل به: $currentConfigName", true)
                sendStateBroadcast("CONNECTED")
                
            } catch (e: Throwable) {
                Log.e("NaderVPN", "Connect error", e)
                running.set(false)
                sendStateBroadcast("FAILED")
                try {
                    scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا در اتصال: ${e.message}", Toast.LENGTH_LONG).show() }
                } catch (t: Throwable) {}
                disconnectInternal()
            }
        }
    }

    private fun prepareXrayConfig(configText: String): String {
        val cleanConfig = configText.replace("\uFEFF", "").replace("\u200B", "").replace("\r", "").replace("\n", "").trim()
        val xrayJson = try { JSONObject(cleanConfig) } catch (e: Throwable) { throw Exception("فرمت JSON نامعتبر است") }
        
        // تزریق DNS
        val dnsList = JSONArray()
        settingsStore.dnsServers.split(",").forEach { dnsList.put(it.trim()) }
        xrayJson.put("dns", JSONObject().put("servers", dnsList))
        
        // تزریق Sniffing
        val inbounds = xrayJson.optJSONArray("inbounds") ?: JSONArray()
        for (i in 0 until inbounds.length()) {
            if (settingsStore.enableSniffing) {
                inbounds.getJSONObject(i).put("sniffing", JSONObject().apply { put("enabled", true); put("destOverride", JSONArray().apply { put("http"); put("tls"); put("quic") }) })
            }
        }
        xrayJson.put("inbounds", inbounds)

        // تزریق Routing
        val routing = JSONObject().put("domainStrategy", settingsStore.domainStrategy)
        val rules = JSONArray()
        if (settingsStore.bypassAds) { rules.put(JSONObject().apply { put("type", "field"); put("outboundTag", "block"); put("domain", JSONArray().apply { put("geosite:category-ads-all") }) }) }
        if (settingsStore.bypassIran) { rules.put(JSONObject().apply { put("type", "field"); put("outboundTag", "direct"); put("ip", JSONArray().apply { put("geoip:ir") }); put("domain", JSONArray().apply { put("geosite:category-ir") }) }) }
        if (settingsStore.bypassLan) { rules.put(JSONObject().apply { put("type", "field"); put("outboundTag", "direct"); put("ip", JSONArray().apply { put("geoip:private") }); put("domain", JSONArray().apply { put("geosite:private") }) }) }
        routing.put("rules", rules)
        xrayJson.put("routing", routing)
        return xrayJson.toString()
    }

    private fun startStatsLoop() { 
        scope.launch { 
            while (running.get()) { 
                try { XrayCore.getStats()?.let { broadcastStats(it) } } catch (e: Throwable) {}; 
                kotlinx.coroutines.delay(1000) 
            } 
        } 
    }
    private fun broadcastStats(statsJson: String) { try { sendBroadcast(Intent(ACTION_STATS).apply { putExtra("data", statsJson) }) } catch (e: Throwable) {} }
    private fun sendStateBroadcast(state: String) { try { sendBroadcast(Intent(ACTION_STATE).apply { putExtra("state", state) }) } catch (e: Throwable) {} }
    
    private fun disconnect() { 
        if (running.compareAndSet(true, false).not()) return
        disconnectInternal()
    }

    private fun disconnectInternal() { 
        sendStateBroadcast("DISCONNECTED")
        scope.launch { 
            XrayCore.stop()
            try { vpnInterface?.close() } catch (e: Throwable) {}
            vpnInterface = null
            try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (e: Throwable) {}
            stopSelf()
        } 
    }

    override fun onDestroy() { XrayCore.stop(); try { vpnInterface?.close() } catch (e: Throwable) {}; vpnInterface = null; running.set(false); scope.cancel(); super.onDestroy() }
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
        builder.setContentTitle("نادر VPN").setContentText(text).setOngoing(true).setSmallIcon(android.R.drawable.stat_sys_warning).setContentIntent(openPendingIntent)
        if (showDisconnectAction) {
            val disconnectIntent = Intent(this, NaderVpnService::class.java).apply { action = ACTION_DISCONNECT }
            val disconnectPendingIntent = PendingIntent.getService(this, 0, disconnectIntent, PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "قطع اتصال", disconnectPendingIntent).build())
        }
        return builder.build()
    }
    private fun updateNotification(text: String, showAction: Boolean) { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification(text, showAction)) }
}
