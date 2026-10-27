package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import android.widget.Toast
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
        private const val CHANNEL_ID = "nader_vpn"
        private const val NOTIFICATION_ID = 1001
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null
    private lateinit var xrayEngine: XrayEngine
    private lateinit var settingsStore: SettingsStore

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        settingsStore = SettingsStore(this)
        xrayEngine = XrayEngine(this)

        when (intent?.action) {
            ACTION_CONNECT -> {
                val config = intent.getStringExtra(EXTRA_CONFIG)
                connect(config ?: "")
            }
            ACTION_DISCONNECT -> disconnect()
        }
        return START_NOT_STICKY
    }

    private fun connect(configText: String) {
        if (running.compareAndSet(false, true).not()) return
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("در حال اتصال..."))

        scope.launch {
            try {
                vpnInterface = Builder()
                    .setSession("Nader VPN")
                    .setMtu(if (settingsStore.enableFragment) 1300 else 1400)
                    .addAddress("10.8.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0)
                    .addDnsServer("1.1.1.1")
                    .addDisallowedApplication(packageName)
                    .establish()

                check(vpnInterface != null) { "Unable to establish VPN interface" }

                val xrayJson = prepareXrayConfig(configText)
                xrayEngine.start(xrayJson, vpnInterface!!.fd) { stats -> broadcastStats(stats) }

                startStatsLoop()
                updateNotification("نادر متصل است")

            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا", e)
                running.set(false)
                scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
                updateNotification("اتصال ناموفق: ${e.message}")
                disconnectInternal()
            }
        }
    }

    private fun prepareXrayConfig(configText: String): String {
        val xrayJson = try { JSONObject(configText.trim()) } catch (e: Exception) { JSONObject() }
        
        // ۱. تنظیم دقیق DNS برای رفع مشکل تلگرام
        xrayJson.put("dns", JSONObject().apply {
            put("servers", JSONArray().apply { 
                put("1.1.1.1"); put("8.8.8.8") 
            })
        })
        
        // ۲. تزریق Sniffing به صورت اجباری
        val inbounds = xrayJson.optJSONArray("inbounds") ?: JSONArray()
        for (i in 0 until inbounds.length()) {
            val inbound = inbounds.getJSONObject(i)
            if (inbound.optString("protocol") == "tun" || inbound.optString("protocol") == "socks") {
                if (settingsStore.enableSniffing) {
                    inbound.put("sniffing", JSONObject().apply {
                        put("enabled", true)
                        put("destOverride", JSONArray().apply { put("http"); put("tls"); put("quic") })
                    })
                }
            }
        }
        xrayJson.put("inbounds", inbounds)

        // ۳. تنظیم Routing
        val routing = JSONObject().put("domainStrategy", settingsStore.domainStrategy)
        val outbounds = xrayJson.optJSONArray("outbounds") ?: JSONArray()
        var hasDirect = false; var hasBlock = false

        for (i in 0 until outbounds.length()) {
            val ob = outbounds.getJSONObject(i)
            val tag = ob.optString("tag")
            if (tag == "direct") {
                hasDirect = true
                ob.put("settings", JSONObject().put("domainStrategy", "UseIP"))
            }
            if (tag == "block") hasBlock = true

            // اعمال Mux و Fragment روی کانفیگ اصلی
            if (tag != "direct" && tag != "block") {
                if (settingsStore.enableMux) {
                    ob.put("mux", JSONObject().apply { put("enabled", true); put("concurrency", settingsStore.muxConcurrency) })
                }
                if (settingsStore.enableFragment) {
                    val ss = ob.optJSONObject("streamSettings") ?: JSONObject()
                    ss.put("fragment", JSONObject().apply {
                        put("packets", "tlshello")
                        put("length", settingsStore.fragmentLength.split("-").firstOrNull() ?: "100")
                        put("interval", settingsStore.fragmentLength.split("-").lastOrNull() ?: "200")
                    })
                    ob.put("streamSettings", ss)
                }
            }
        }

        if (!hasDirect) outbounds.put(JSONObject().put("protocol", "freedom").put("tag", "direct").put("settings", JSONObject().put("domainStrategy", "UseIP")))
        if (!hasBlock) outbounds.put(JSONObject().put("protocol", "blackhole").put("tag", "block"))

        if (settingsStore.bypassLan) {
            routing.put("rules", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "field"); put("outboundTag", "direct")
                    put("ip", JSONArray().apply { put("geoip:private"); put("geoip:ir") })
                    put("domain", JSONArray().apply { put("geosite:private"); put("geosite:category-ir") })
                })
            })
        }
        
        xrayJson.put("routing", routing)
        xrayJson.put("outbounds", outbounds)
        return xrayJson.toString()
    }

    private fun startStatsLoop() {
        scope.launch {
            while (running.get()) {
                try { xrayEngine.getStats()?.let { broadcastStats(it) } } catch (e: Exception) {}
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    private fun broadcastStats(statsJson: String) {
        try { sendBroadcast(Intent(ACTION_STATS).apply { putExtra("data", statsJson) }) } catch (e: Exception) {}
    }

    private fun disconnect() {
        if (running.compareAndSet(true, false).not()) return
        disconnectInternal()
    }

    private fun disconnectInternal() {
        scope.launch {
            xrayEngine.stop()
            runCatching { vpnInterface?.close() }
            vpnInterface = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        xrayEngine.stop()
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        running.set(false); scope.cancel(); super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Nader VPN", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun notification(text: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else { @Suppress("DEPRECATION") Notification.Builder(this) }
        return builder.setContentTitle("نادر VPN").setContentText(text).setOngoing(true).setSmallIcon(android.R.drawable.stat_sys_warning).build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification(text))
    }
}
