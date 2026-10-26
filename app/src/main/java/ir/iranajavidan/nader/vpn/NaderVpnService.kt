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
    private var dialerController: XrayDialerController? = null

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
                dialerController = XrayDialerController(this@NaderVpnService)
                LibXray.registerDialerController(dialerController)

                val xrayJson = try { JSONObject(configText) } catch (e: Exception) { throw Exception("فرمت JSON معتبر نیست") }
                
                val newInbounds = JSONArray()
                newInbounds.put(JSONObject().apply {
                    put("protocol", "tun")
                    put("settings", JSONObject().apply { put("mtu", 1500) })
                })
                xrayJson.put("inbounds", newInbounds)

                val env = xrayJson.optJSONObject("env") ?: JSONObject()
                env.put("xray.tun.fd", vpnInterface!!.fd)
                xrayJson.put("env", env)

                // *** حمله جستجوی فراگیر برای پیدا کردن نسخه صحیح ***
                if (!tryConnectWithBruteForce(xrayJson)) {
                    throw Exception("هیچ نسخه‌ای از API کار نکرد. فایل libXray.aar شما با کدهای استاندارد سازگار نیست.")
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

    private fun tryConnectWithBruteForce(xrayJson: JSONObject): Boolean {
        val payloads = listOf(
            JSONObject().put("xrayJson", xrayJson),                 // به صورت آبجکت
            JSONObject().put("xrayJson", xrayJson.toString()),      // به صورت رشته در آبجکت
            xrayJson.toString()                                     // به صورت رشته خام
        )
        
        val versionsInt = (0..5).toList()                           // 0, 1, 2, 3, 4, 5
        val versionsStr = (0..5).map { it.toString() }              // "0", "1", "2", ...

        for (v in versionsInt) {
            for (p in payloads) {
                if (tryInvoke(v, "runXray", p)) return true
            }
        }
        
        for (v in versionsStr) {
            for (p in payloads) {
                if (tryInvoke(v, "runXray", p)) return true
            }
        }
        return false
    }

    private fun tryInvoke(apiVersion: Any, method: String, payload: Any): Boolean {
        return try {
            val req = JSONObject()
                .put("apiVersion", apiVersion)
                .put("method", method)
                .put("payload", payload)
            
            val res = LibXray.invoke(req.toString())
            Log.d("NaderVPN", "Trying API: $apiVersion | PayloadType: ${payload.javaClass.simpleName} | Result: $res")
            
            if (res.isNotBlank()) {
                val obj = JSONObject(res)
                obj.optBoolean("success", false)
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun disconnect() {
        if (!running.compareAndSet(true, false)) return
        scope.launch { 
            runCatching { LibXray.invoke(JSONObject().put("apiVersion", 1).put("method", "stopXray").toString()) }
            runCatching { LibXray.resetDNS() }
            closeVpn() 
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf() 
        }
    }

    private fun closeVpn() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        dialerController = null
    }

    override fun onDestroy() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        dialerController = null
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
