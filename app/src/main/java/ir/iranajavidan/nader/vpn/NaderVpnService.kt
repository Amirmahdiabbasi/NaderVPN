package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import libXray.LibXray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

interface TunnelEngine {
    suspend fun start(): Result<Unit>
    suspend fun stop()
}

class XrayTunnelEngine(
    private val vpnService: VpnService,
    private val configText: String
) : TunnelEngine {

    private var vpnInterface: ParcelFileDescriptor? = null

    override suspend fun start(): Result<Unit> = runCatching {

        // ایجاد رابط VPN اندروید
        val builder = vpnService.Builder()
            .setSession("Nader VPN")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("8.8.8.8")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder.addRoute("::", 0)
        }

        vpnInterface = builder.establish()

        check(vpnInterface != null) {
            "ایجاد رابط VPN ناموفق بود"
        }

        // اطمینان از معتبر بودن JSON کانفیگ
        val config = JSONObject(configText)

        // فراخوانی API واقعی libXray
        val payload = JSONObject()
            .put("xrayJson", config.toString())

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "runXray")
            .put("payload", payload)

        val responseText = LibXray.invoke(request.toString())

        check(responseText.isNotBlank()) {
            "libXray پاسخ خالی برگرداند"
        }

        val response = JSONObject(responseText)

        check(response.optBoolean("success", false)) {
            response.optString(
                "error",
                "اجرای Xray ناموفق بود"
            )
        }
    }

    override suspend fun stop() {

        runCatching {

            val request = JSONObject()
                .put("apiVersion", 1)
                .put("method", "stopXray")

            LibXray.invoke(request.toString())
        }

        runCatching {
            vpnInterface?.close()
        }

        vpnInterface = null
    }
}

class NaderVpnService : VpnService() {

    companion object {

        const val ACTION_CONNECT =
            "ir.iranajavidan.nader.CONNECT"

        const val ACTION_DISCONNECT =
            "ir.iranajavidan.nader.DISCONNECT"

        const val EXTRA_CONFIG =
            "wireguard_config"

        private const val CHANNEL_ID =
            "nader_controller"

        private const val NOTIFICATION_ID = 1001
    }

    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

    private val running =
        AtomicBoolean(false)

    private var engine: TunnelEngine? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_CONNECT -> {

                val config =
                    intent.getStringExtra(EXTRA_CONFIG)

                if (config.isNullOrBlank()) {

                    stopSelf()

                } else {

                    connect(config)
                }
            }

            ACTION_DISCONNECT -> {

                disconnect()
            }
        }

        return START_NOT_STICKY
    }

    private fun connect(configText: String) {

        if (!running.compareAndSet(false, true)) {
            return
        }

        createNotificationChannel()

        startForeground(
            NOTIFICATION_ID,
            notification("در حال اتصال...")
        )

        scope.launch {

            val candidate =
                XrayTunnelEngine(
                    vpnService = this@NaderVpnService,
                    configText = configText
                )

            val result = candidate.start()

            if (result.isSuccess) {

                engine = candidate

                updateNotification(
                    "نادر VPN متصل است"
                )

            } else {

                running.set(false)
                engine = null

                val error =
                    result.exceptionOrNull()
                        ?.message
                        ?: "خطای نامشخص"

                updateNotification(
                    "اتصال ناموفق: $error"
                )

                candidate.stop()

                stopForeground(
                    STOP_FOREGROUND_REMOVE
                )

                stopSelf()
            }
        }
    }

    private fun disconnect() {

        if (!running.compareAndSet(true, false)) {
            return
        }

        scope.launch {

            engine?.stop()

            engine = null

            stopForeground(
                STOP_FOREGROUND_REMOVE
            )

            stopSelf()
        }
    }

    override fun onDestroy() {

        engine?.let { currentEngine ->

            scope.launch {
                currentEngine.stop()
            }
        }

        engine = null

        scope.cancel()

        super.onDestroy()
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "Nader VPN",
                    NotificationManager.IMPORTANCE_LOW
                )

            getSystemService(
                NotificationManager::class.java
            )?.createNotificationChannel(channel)
        }
    }

    private fun notification(
        text: String
    ): Notification {

        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

                Notification.Builder(
                    this,
                    CHANNEL_ID
                )

            } else {

                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }

        return builder
            .setContentTitle("نادر VPN")
            .setContentText(text)
            .setOngoing(true)
            .setSmallIcon(
                android.R.drawable.stat_sys_warning
            )
            .build()
    }

    private fun updateNotification(
        text: String
    ) {

        getSystemService(
            NotificationManager::class.java
        )?.notify(
            NOTIFICATION_ID,
            notification(text)
        )
    }
}
