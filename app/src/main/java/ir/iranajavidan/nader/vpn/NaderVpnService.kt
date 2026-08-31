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

        // ایجاد رابط TUN اندروید
        val builder = vpnService.Builder()
            .setSession("Nader VPN")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer("8.8.8.8")

        vpnInterface = builder.establish()

        check(vpnInterface != null) {
            "VPN interface establishment failed"
        }

        val fd = vpnInterface!!.fd

        // Xray config
        val xrayConfig = JSONObject(configText)

        // libXray/Xray برای TUN از env ریشه config استفاده می‌کند.
        val env = if (
            xrayConfig.has("env") &&
            !xrayConfig.isNull("env")
        ) {
            xrayConfig.getJSONObject("env")
        } else {
            JSONObject().also {
                xrayConfig.put("env", it)
            }
        }

        env.put("xray.tun.fd", fd)

        val finalConfig = xrayConfig.toString()

        // ابتدا config را اعتبارسنجی می‌کنیم.
        val testRequest = JSONObject()
            .put("apiVersion", 1)
            .put("method", "testXray")
            .put(
                "payload",
                JSONObject()
                    .put("xrayJson", finalConfig)
            )

        val testResponseText =
            libXray.LibXray.invoke(testRequest.toString())

        val testResponse =
            JSONObject(testResponseText)

        check(testResponse.optBoolean("success", false)) {
            testResponse.optString(
                "error",
                "Xray configuration is invalid"
            )
        }

        // شروع Xray
        val runRequest = JSONObject()
            .put("apiVersion", 1)
            .put("method", "runXray")
            .put(
                "payload",
                JSONObject()
                    .put("xrayJson", finalConfig)
            )

        val runResponseText =
            libXray.LibXray.invoke(runRequest.toString())

        val runResponse =
            JSONObject(runResponseText)

        check(runResponse.optBoolean("success", false)) {
            runResponse.optString(
                "error",
                "Xray start failed"
            )
        }

        // بررسی اینکه Xray واقعاً Running شده است.
        val stateRequest = JSONObject()
            .put("apiVersion", 1)
            .put("method", "getXrayState")

        val stateResponseText =
            libXray.LibXray.invoke(stateRequest.toString())

        val stateResponse =
            JSONObject(stateResponseText)

        check(stateResponse.optBoolean("success", false)) {
            stateResponse.optString(
                "error",
                "Unable to get Xray state"
            )
        }

        val running =
            stateResponse
                .optJSONObject("data")
                ?.optBoolean("running", false)
                ?: false

        check(running) {
            "Xray did not enter running state"
        }
    }

    override suspend fun stop() {

        runCatching {

            val request = JSONObject()
                .put("apiVersion", 1)
                .put("method", "stopXray")

            libXray.LibXray.invoke(
                request.toString()
            )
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
            "nader_vpn"

        private const val NOTIFICATION_ID =
            1001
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

                    stopSelf(startId)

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

    private fun connect(
        configText: String
    ) {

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

            val result =
                candidate.start()

            if (result.isSuccess) {

                engine = candidate

                updateNotification(
                    "نادر VPN متصل است"
                )

            } else {

                val error =
                    result.exceptionOrNull()
                        ?.message
                        ?: "خطای ناشناخته"

                running.set(false)
                engine = null

                candidate.stop()

                updateNotification(
                    "اتصال ناموفق: $error"
                )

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

            runCatching {
                engine?.stop()
            }

            engine = null

            stopForeground(
                STOP_FOREGROUND_REMOVE
            )

            stopSelf()
        }
    }

    override fun onDestroy() {

        runCatching {
            engine?.let { current ->
                scope.launch {
                    current.stop()
                }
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

            channel.description =
                "وضعیت اتصال نادر VPN"

            getSystemService(
                NotificationManager::class.java
            )?.createNotificationChannel(
                channel
            )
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
