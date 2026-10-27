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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import libXray.LibXray
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class NaderVpnService : VpnService() {
    companion object {
        const val ACTION_CONNECT = "ir.iranajavidan.nader.CONNECT"
        const val ACTION_DISCONNECT = "ir.iranajavidan.nader.DISCONNECT"
        const val EXTRA_CONFIG = "vpn_config"
        private const val CHANNEL_ID = "nader_vpn"
        private const val NOTIFICATION_ID = 1001
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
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
        if (!running.compareAndSet(false, true)) return
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("در حال اتصال..."))

        scope.launch {
            try {
                vpnInterface = Builder()
                    .setSession("Nader VPN")
                    .setMtu(1500)
                    .addAddress("10.8.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0)
                    .addDnsServer("1.1.1.1")
                    .addDisallowedApplication(packageName)
                    .establish()

                check(vpnInterface != null) { "Unable to establish VPN interface" }

                val cleanConfig = configText.replace("\uFEFF", "").replace("\u200B", "").replace("\r", "").replace("\n", "").trim()
                val xrayJson = JSONObject(cleanConfig)
                
                val newInbounds = JSONArray()
                newInbounds.put(JSONObject().apply {
                    put("protocol", "tun")
                    put("settings", JSONObject().apply {
                        put("mtu", 1500)
                        put("fd", vpnInterface!!.fd)
                    })
                })
                xrayJson.put("inbounds", newInbounds)

                val env = xrayJson.optJSONObject("env") ?: JSONObject()
                env.put("xray.tun.fd", vpnInterface!!.fd)
                xrayJson.put("env", env)

                // *** روش جدید: همه چیز به صورت JSONObject ***
                val payload = JSONObject()
                payload.put("xrayJson", xrayJson) // به صورت آبجکت، نه رشته
                payload.put("datDir", filesDir.absolutePath)

                val request = JSONObject()
                request.put("apiVersion", LibXray.LibXrayAPIVersion) // استفاده از نسخه خود کتابخانه
                request.put("method", "runXray")
                request.put("payload", payload) // به صورت آبجکت

                val requestString = request.toString()
                Log.d("NaderVPN", "Sending Request: $requestString")

                val responseText = LibXray.invoke(requestString)
                Log.d("NaderVPN", "Response: $responseText")
                
                val response = JSONObject(responseText)
                if (!response.optBoolean("success", false)) {
                    throw Exception("Xray Error: ${response.optString("error", "Unknown")}")
                }
                updateNotification("نادر متصل است")

            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا", e)
                running.set(false)
                scope.launch(Dispatchers.Main) { Toast.makeText(this@NaderVpnService, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
                updateNotification("اتصال ناموفق: ${e.message}")
                closeVpn()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun disconnect() {
        if (!running.compareAndSet(true, false)) return
        scope.launch { 
            runCatching { 
                LibXray.invoke(JSONObject().put("apiVersion", LibXray.LibXrayAPIVersion).put("method", "stopXray").toString()) 
            }
            closeVpn() 
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf() 
        }
    }

    private fun closeVpn() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
    }

    override fun onDestroy() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        running.set(false)
        scope.cancel()
        super.onDestroy()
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
