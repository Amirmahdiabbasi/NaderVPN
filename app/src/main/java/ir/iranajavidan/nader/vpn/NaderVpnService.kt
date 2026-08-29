package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean

interface TunnelEngine {
    suspend fun start()
    suspend fun stop()
}

class WireGuardTunnelEngine(
    private val vpnService: VpnService,
    private val configText: String
) : TunnelEngine {
    
    private var vpnInterface: ParcelFileDescriptor? = null

    override suspend fun start() {
        withContext(Dispatchers.IO) {
            val builder = vpnService.Builder().apply {
                setSession("NaderVPN")
                addAddress("10.0.0.2", 32)
                addRoute("0.0.0.0", 0)
                addDnsServer("8.8.8.8")
                addDnsServer("1.1.1.1")
                setBlocking(true)
            }

            vpnInterface = builder.establish()
            if (vpnInterface == null) {
                throw IllegalStateException("VPN interface establishment failed by system")
            }
        }
    }

    override suspend fun stop() {
        withContext(Dispatchers.IO) {
            try {
                vpnInterface?.close()
                vpnInterface = null
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

class NaderVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "ir.iranajavidan.nader.CONNECT"
        const val ACTION_DISCONNECT = "ir.iranajavidan.nader.DISCONNECT"
        const val EXTRA_CONFIG = "wireguard_config"
        private const val CHANNEL_ID = "nader_controller"
        private const val NOTIFICATION_ID = 1001
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var engine: TunnelEngine? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                val config = intent.getStringExtra(EXTRA_CONFIG)
                if (config.isNullOrBlank()) {
                    stopSelf()
                } else {
                    connect(config)
                }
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
            // چون NaderVpnService از VpnService ارث می‌برد، همینجا 'this@NaderVpnService' را پاس می‌دهیم
            val candidate = WireGuardTunnelEngine(this@NaderVpnService, configText)
            val result = runCatching { candidate.start() }
            if (result.isSuccess) {
                engine = candidate
                updateNotification("نادر متصل است")
            } else {
                running.set(false)
                engine = null
                updateNotification("اتصال ناموفق بود")
                stopForeground(true)
                stopSelf()
            }
        }
    }

    private fun disconnect() {
        if (!running.compareAndSet(true, false)) return
        scope.launch {
            runCatching { engine?.stop() }
            engine = null
            stopForeground(true)
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { engine?.let { scope.launch { it.stop() } } }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): android.os.IBinder? = super.onBind(intent)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nader VPN",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun notification(text: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("نادر")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification(text))
    }
}
