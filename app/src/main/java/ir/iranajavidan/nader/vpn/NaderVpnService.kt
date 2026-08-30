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

        val builder = vpnService.Builder()
            .setSession("Nader VPN")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer("8.8.8.8")
            .setBlocking(true)

        vpnInterface = builder.establish()

        check(vpnInterface != null) {
            "VPN interface establishment failed"
        }

        val fd = vpnInterface!!.fd

        val xrayJson = JSONObject(configText)

        val env = if (xrayJson.has("env")) {
            xrayJson.getJSONObject("env")
        } else {
            JSONObject().also {
                xrayJson.put("env", it)
            }
        }

        env.put("xray.tun.fd", fd)

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "runXray")
            .put(
                "payload",
                JSONObject().put(
                    "configJSON",
                    xrayJson.toString()
                )
            )

        val responseText = invokeXray(request.toString())
        val response = JSONObject(responseText)

        if (!response.optBoolean("success", false)) {
            throw IllegalStateException(
                response.optString("error", "Xray start failed")
            )
        }
    }

    override suspend fun stop() {
        runCatching {
            val request = JSONObject()
                .put("apiVersion", 1)
                .put("method", "stopXray")

            invokeXray(request.toString())
        }

        vpnInterface?.let {
            runCatching {
                it.close()
            }
        }

        vpnInterface = null
    }

    private external fun invokeXray(request: String): String

    companion object {
        init {
            System.loadLibrary("xray")
        }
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
                    this@NaderVpnService,
                    configText
                )

            val result = candidate.start()

            if (result.isSuccess) {

                engine = candidate

                updateNotification(
                    "نادر متصل است"
                )

            } else {

                running.set(false)
                engine = null

                updateNotification(
                    "اتصال موفق نبود: ${result.exceptionOrNull()?.message ?: ""}"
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

        scope.launch {
            engine?.stop()
            engine = null
        }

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
