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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import libXray.LibXray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class NaderVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "ir.iranajavidan.nader.CONNECT"
        const val ACTION_DISCONNECT = "ir.iranajavidan.nader.DISCONNECT"
        const val EXTRA_CONFIG = "vpn_config"
        private const val CHANNEL_ID = "nader_vpn"
        private const val NOTIFICATION_ID = 1001
        private const val SOCKS_PORT = 10808 // پورت پیش‌فرض Xray
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var dialerController: XrayDialerController? = null

    // فرض بر این است که یک کلاس Native برای tun2socks اضافه شده است
    // private external fun startTun2Socks(fd: Int, socksPort: Int)
    // private external fun stopTun2Socks()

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
                // 1. ساخت TUN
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

                // 2. آماده‌سازی Xray برای گوش دادن روی SOCKS
                dialerController = XrayDialerController(this@NaderVpnService)
                LibXray.registerDialerController(dialerController)

                val xrayJson = JSONObject(configText)
                
                // اطمینان از اینکه Xray روی پورت SOCKS گوش می‌دهد
                val newInbounds = org.json.JSONArray()
                newInbounds.put(JSONObject().apply {
                    put("protocol", "socks")
                    put("listen", "127.0.0.1")
                    put("port", SOCKS_PORT)
                    put("settings", JSONObject().apply { put("udp", true) })
                })
                xrayJson.put("inbounds", newInbounds)

                val request = JSONObject()
                    .put("apiVersion", 1)
                    .put("method", "runXray")
                    .put("payload", JSONObject().put("xrayJson", xrayJson.toString()))

                val responseText = LibXray.invoke(request.toString())
                check(responseText.isNotBlank()) { "Empty response from libXray" }
                val response = JSONObject(responseText)
                check(response.optBoolean("success", false)) {
                    response.optString("error", "Xray start failed")
                }

                // 3. *** مرحله کلیدی: اتصال TUN به SOCKS با tun2socks ***
                // startTun2Socks(vpnInterface!!.fd, SOCKS_PORT)
                // (این خط نیاز به اضافه کردن کتابخانه Native دارد)

                updateNotification("نادر متصل است")

            } catch (e: Exception) {
                Log.e("NaderVPN", "خطا در اتصال", e)
                running.set(false)
                updateNotification("اتصال ناموفق: ${e.message}")
                stopXrayInternal()
                closeVpn()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    // ... بقیه توابع (disconnect, stopXrayInternal, closeVpn, ...) بدون تغییر باقی می‌مانند
}
