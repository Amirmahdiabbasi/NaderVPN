package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import android.widget.Toast
import go.Seq // *** اضافه کردن ایمپورت حیاتی go.Seq ***
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.io.File
import java.io.IOException
import java.util.UUID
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
    private var coreController: CoreController? = null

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
        if (running.compareAndSet(false, true).not()) return
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("در حال اتصال..."))

        scope.launch {
            try {
                // ۱. کپی کردن فایل‌های dat از assets به filesDir (رفع مشکل ۱ درصدی)
                copyAssetsIfNeeded()

                // ۲. ساخت TUN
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

                // ۳. مقداردهی اولیه محیط هسته
                Seq.setContext(applicationContext) // استفاده از Seq ایمپورت شده
                val deviceId = UUID.randomUUID().toString()
                Libv2ray.initCoreEnv(filesDir.absolutePath, deviceId)

                // ۴. تعریف Callback
                val callback = object : CoreCallbackHandler {
                    override fun onEmitStatus(code: Long, message: String?): Long {
                        Log.d("NaderVPN", "Core Status: $code - $message")
                        return 0L
                    }
                    override fun shutdown(): Long = 0L
                    override fun startup(): Long = 0L
                }

                // ۵. ساخت کنترلر و اجرا
                coreController = Libv2ray.newCoreController(callback)

                val cleanConfig = configText.replace("\uFEFF", "").replace("\u200B", "").replace("\r", "").replace("\n", "").trim()
                coreController?.startLoop(cleanConfig, vpnInterface?.fd ?: 0)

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

    // *** تابع کپی فایل‌های حیاتی dat ***
    private fun copyAssetsIfNeeded() {
        val assets = listOf("geoip.dat", "geosite.dat")
        for (assetName in assets) {
            val file = File(filesDir, assetName)
            if (!file.exists()) {
                try {
                    assets?.let {
                        applicationContext.assets.open(assetName).use { input ->
                            file.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                } catch (e: IOException) {
                    Log.e("NaderVPN", "Failed to copy asset: $assetName", e)
                }
            }
        }
    }

    private fun disconnect() {
        if (running.compareAndSet(true, false).not()) return
        scope.launch { 
            runCatching { coreController?.stopLoop() }
            coreController = null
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
        runCatching { coreController?.stopLoop() }
        coreController = null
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
