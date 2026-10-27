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
        const val ACTION_STATE = "ir.iranajavidan.nader.STATE" // اکشن جدید برای وضعیت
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
            ACTION_CONNECT -> connect(intent.getStringExtra(EXTRA_CONFIG) ?: "")
            ACTION_DISCONNECT -> disconnect()
        }
        return START_NOT_STICKY
    }

    private fun connect(configText: String) {
        if (running.compareAndSet(false, true).not()) return
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("در حال اتصال..."))
        sendStateBroadcast("CONNECTING")

        scope.launch {
            try {
                vpnInterface = Builder()
                    .setSession("Nader VPN")
                    .setMtu(1400)
                    .addAddress("10.8.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0)
                    .addDnsServer(settingsStore.dnsServers.split(",").firstOrNull() ?: "1.1.1.1")
                    .addDisallowedApplication(packageName)
                    .establish()

                check(vpnInterface != null) { "Unable to establish VPN interface" }

                val xrayJson = prepareXrayConfig(configText)
                xrayEngine.start(xrayJson, vpnInterface!!.fd) { stats -> broadcastStats(stats) }

                startStatsLoop()
                updateNotification("نادر متصل است")
                sendStateBroadcast("CONNECTED") // اعلام اتصال واقعی به UI

            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا", e)
                running.set(false)
                scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
                disconnectInternal()
            }
        }
    }

    private fun prepareXrayConfig(configText: String): String {
        val xrayJson = try { JSONObject(configText.trim()) } catch (e: Exception) { JSONObject() }
        
        val dnsList = JSONArray()
        settingsStore.dnsServers.split(",").forEach { dnsList.put(it.trim()) }
        xrayJson.put("dns", JSONObject().put("servers", dnsList))
        
        val inbounds = xrayJson.optJSONArray("inbounds") ?: JSONArray()
        for (i in 0 until inbounds.length()) {
            val inbound = inbounds.getJSONObject(i)
            if (settingsStore.enableSniffing) {
                inbound.put("sniffing", JSONObject().apply {
                    put("enabled", true)
                    put("destOverride", JSONArray().apply { put("http"); put("tls"); put("quic") })
                })
            }
        }
        xrayJson.put("inbounds", inbounds)

        val routing = JSONObject().put("domainStrategy", settingsStore.domainStrategy)
        val outbounds = xrayJson.optJSONArray("outbounds") ?: JSONArray()
        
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

    private fun sendStateBroadcast(state: String) {
        try { sendBroadcast(Intent(ACTION_STATE).apply { putExtra("state", state) }) } catch (e: Exception) {}
    }

    private fun disconnect() {
        if (running.compareAndSet(true, false).not()) return
        disconnectInternal()
    }

    private fun disconnectInternal() {
        sendStateBroadcast("DISCONNECTED")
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
