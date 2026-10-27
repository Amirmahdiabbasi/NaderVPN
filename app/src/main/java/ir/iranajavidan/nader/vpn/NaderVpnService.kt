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
    private var psiphonManager: PsiphonManager? = null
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
                    .setMtu(1400)
                    .addAddress("10.8.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0)
                    .addDnsServer("1.1.1.1")
                    .addDisallowedApplication(packageName)
                    .establish()

                check(vpnInterface != null) { "Unable to establish VPN interface" }

                if (settingsStore.mode == "PSIPHON") {
                    startPsiphon(vpnInterface!!.fd)
                } else {
                    startXray(configText, vpnInterface!!.fd)
                }

                startStatsLoop()
                updateNotification("نادر متصل است")

            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا", e)
                running.set(false)
                scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
                disconnectInternal()
            }
        }
    }

    private fun startXray(configText: String, fd: Int) {
        // *** کتابخانه خودش TUN را مدیریت می‌کند، ما inbounds را تزریق نمی‌کنیم ***
        val xrayJson = try { JSONObject(configText.trim()) } catch (e: Exception) { JSONObject() }
        
        xrayJson.put("dns", JSONObject().put("servers", JSONArray().apply { put("1.1.1.1"); put("8.8.8.8") }))
        
        xrayEngine.start(xrayJson.toString(), fd) { stats -> broadcastStats(stats) }
    }

    private fun startPsiphon(fd: Int) {
        psiphonManager = PsiphonManager(this, { port ->
            Log.i("NaderVPN", "Psiphon proxy ready on $port")
            
            // ساختن یک کانفیگ Xray که کل ترافیک را به سایفون بفرستد
            val dummyConfig = JSONObject().apply {
                put("log", JSONObject().put("loglevel", "warning"))
                put("dns", JSONObject().put("servers", JSONArray().apply { put("1.1.1.1") }))
                put("outbounds", JSONArray().apply {
                    put(JSONObject().apply {
                        put("protocol", "socks")
                        put("settings", JSONObject().put("servers", JSONArray().apply {
                            put(JSONObject().put("address", "127.0.0.1").put("port", port))
                        }))
                    })
                })
            }.toString()
            
            xrayEngine.start(dummyConfig, fd) { stats -> broadcastStats(stats) }
            
        }, { error ->
            Log.e("NaderVPN", "Psiphon error: $error")
        })

        psiphonManager?.start(settingsStore.psiphonHost, settingsStore.psiphonPort)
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
            psiphonManager?.stop()
            psiphonManager = null
            runCatching { vpnInterface?.close() }
            vpnInterface = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        xrayEngine.stop()
        psiphonManager?.stop()
        psiphonManager = null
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
