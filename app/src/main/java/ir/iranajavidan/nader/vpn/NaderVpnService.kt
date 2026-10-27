package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.util.Base64
import android.util.Log
import android.widget.Toast
import go.Seq
import ir.iranajavidan.nader.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class NaderVpnService : VpnService() {
    companion object {
        const val ACTION_CONNECT = "ir.iranajavidan.nader.CONNECT"
        const val ACTION_DISCONNECT = "ir.iranajavidan.nader.DISCONNECT"
        const val EXTRA_CONFIG = "vpn_config"
        const val ACTION_STATS = "ir.iranajavidan.nader.STATS"
        private const val CHANNEL_ID = "nader_vpn"
        private const val NOTIFICATION_ID = 1001
        private val coreInitialized = AtomicBoolean(false)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var coreController: CoreController? = null
    private lateinit var settingsStore: SettingsStore

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        settingsStore = SettingsStore(this)
        when (intent?.action) {
            ACTION_CONNECT -> {
                val config = intent.getStringExtra(EXTRA_CONFIG)
                if (config.isNullOrBlank()) stopSelf(startId) else connect(config)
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
                if (coreInitialized.compareAndSet(false, true)) {
                    Seq.setContext(applicationContext)
                    val assetPath = getDir("assets", MODE_PRIVATE).absolutePath
                    val deviceId = getXrayDeviceId()
                    Libv2ray.initCoreEnv(assetPath, deviceId)
                    copyAssetsTo(File(assetPath))
                }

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

                val callback = object : CoreCallbackHandler {
                    override fun onEmitStatus(code: Long, message: String?): Long {
                        if (code == 0L && message != null) broadcastStats(message)
                        return 0L
                    }
                    override fun shutdown(): Long = 0L
                    override fun startup(): Long = 0L
                }

                coreController = Libv2ray.newCoreController(callback)
                val cleanConfig = configText.replace("\uFEFF", "").replace("\u200B", "").replace("\r", "").replace("\n", "").trim()
                
                val xrayJson = JSONObject(cleanConfig)

                // ۱. اعمال تنظیمات DNS
                xrayJson.put("dns", JSONObject().apply {
                    put("servers", JSONArray().apply { put("1.1.1.1"); put("8.8.8.8") })
                })

                // ۲. اعمال تنظیمات Routing
                val routing = xrayJson.optJSONObject("routing") ?: JSONObject()
                routing.put("domainStrategy", settingsStore.domainStrategy)
                if (settingsStore.bypassLan) {
                    val rules = routing.optJSONArray("rules") ?: JSONArray()
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "direct")
                        put("ip", JSONArray().apply { put("geoip:private"); put("geoip:ir") })
                        put("domain", JSONArray().apply { put("geosite:private"); put("geosite:category-ir") })
                    })
                    routing.put("rules", rules)
                }
                xrayJson.put("routing", routing)

                // ۳. اعمال Sniffing (اگر در کانفیگ وجود نداشت، اضافه کن)
                val inbounds = xrayJson.optJSONArray("inbounds") ?: JSONArray()
                for (i in 0 until inbounds.length()) {
                    val inbound = inbounds.getJSONObject(i)
                    if (inbound.optString("protocol") == "tun" || inbound.optString("protocol") == "socks") {
                        if (settingsStore.enableSniffing) {
                            inbound.put("sniffing", JSONObject().apply {
                                put("enabled", true)
                                put("destOverride", JSONArray().apply { put("http"); put("tls") })
                            })
                        }
                    }
                }

                // ۴. اعمال Mux و Fragment در Outbounds
                val outbounds = xrayJson.optJSONArray("outbounds") ?: JSONArray()
                var hasDirect = false; var hasBlock = false
                for (i in 0 until outbounds.length()) {
                    val ob = outbounds.getJSONObject(i)
                    val tag = ob.optString("tag")
                    if (tag == "direct") hasDirect = true
                    if (tag == "block") hasBlock = true

                    if (tag != "direct" && tag != "block") {
                        if (settingsStore.enableMux) {
                            ob.put("mux", JSONObject().apply {
                                put("enabled", true)
                                put("concurrency", settingsStore.muxConcurrency)
                            })
                        }
                        if (settingsStore.enableFragment) {
                            val streamSettings = ob.optJSONObject("streamSettings") ?: JSONObject()
                            val fragment = JSONObject().apply {
                                put("packets", "tlshello")
                                put("length", settingsStore.fragmentLength.split("-").firstOrNull() ?: "100")
                                put("interval", settingsStore.fragmentLength.split("-").lastOrNull() ?: "200")
                            }
                            streamSettings.put("fragment", fragment)
                            ob.put("streamSettings", streamSettings)
                        }
                    }
                }
                if (!hasDirect) outbounds.put(JSONObject().put("protocol", "freedom").put("tag", "direct"))
                if (!hasBlock) outbounds.put(JSONObject().put("protocol", "blackhole").put("tag", "block"))
                xrayJson.put("outbounds", outbounds)

                coreController?.startLoop(xrayJson.toString(), vpnInterface?.fd ?: 0)
                startStatsLoop()
                updateNotification("نادر متصل است")

            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا", e)
                running.set(false)
                scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
                updateNotification("اتصال ناموفق: ${e.message}")
                closeVpn(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            }
        }
    }

    private fun startStatsLoop() {
        scope.launch {
            while (running.get()) {
                try {
                    val stats = coreController?.queryAllOutboundTrafficStats()
                    if (stats != null) broadcastStats(stats)
                } catch (e: Exception) {}
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    private fun broadcastStats(statsJson: String) {
        try { sendBroadcast(Intent(ACTION_STATS).apply { putExtra("data", statsJson) }) } catch (e: Exception) {}
    }

    private fun getXrayDeviceId(): String {
        return try {
            val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID).toByteArray(Charsets.UTF_8)
            Base64.encodeToString(androidId.copyOf(32), Base64.NO_PADDING or Base64.URL_SAFE)
        } catch (e: Exception) { "" }
    }

    private fun copyAssetsTo(destDir: File) {
        if (!destDir.exists()) destDir.mkdirs()
        listOf("geoip.dat", "geosite.dat").forEach { assetName ->
            val destFile = File(destDir, assetName)
            if (!destFile.exists()) {
                try { assets.open(assetName).use { input -> destFile.outputStream().use { output -> input.copyTo(output) } } } 
                catch (e: Exception) { Log.e("NaderVPN", "copy fail: $assetName", e) }
            }
        }
    }

    private fun disconnect() {
        if (running.compareAndSet(true, false).not()) return
        scope.launch {
            runCatching { coreController?.stopLoop() }
            coreController = null
            closeVpn(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
        }
    }

    private fun closeVpn() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
    }

    override fun onDestroy() {
        runCatching { coreController?.stopLoop() }
        coreController = null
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
