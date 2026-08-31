package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import java.util.concurrent.atomic.AtomicBoolean

class NaderVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT =
            "ir.iranajavidan.nader.CONNECT"

        const val ACTION_DISCONNECT =
            "ir.iranajavidan.nader.DISCONNECT"

        const val EXTRA_CONFIG =
            "wireguard_config"

        private const val CHANNEL_ID = "nader_vpn_test"
        private const val NOTIFICATION_ID = 1001
    }

    private var vpnInterface: ParcelFileDescriptor? = null

    private val running = AtomicBoolean(false)

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_CONNECT -> startTestVpn()

            ACTION_DISCONNECT -> stopTestVpn()
        }

        return START_NOT_STICKY
    }

    private fun startTestVpn() {

        if (!running.compareAndSet(false, true)) {
            return
        }

        createNotificationChannel()

        startForeground(
            NOTIFICATION_ID,
            createNotification("در حال راه‌اندازی VPN...")
        )

        try {

            vpnInterface = Builder()
                .setSession("Nader VPN TEST")
                .addAddress("10.8.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .addDnsServer("1.1.1.1")
                .establish()

            check(vpnInterface != null) {
                "VpnService.Builder.establish() failed"
            }

            updateNotification(
                "VPN فعال است"
            )

        } catch (e: Exception) {

            running.set(false)

            vpnInterface?.close()
            vpnInterface = null

            updateNotification(
                "خطای VPN: ${e.message ?: "unknown"}"
            )

            stopForeground(
                STOP_FOREGROUND_REMOVE
            )

            stopSelf()
        }
    }

    private fun stopTestVpn() {

        if (!running.compareAndSet(true, false)) {
            return
        }

        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }

        vpnInterface = null

        stopForeground(
            STOP_FOREGROUND_REMOVE
        )

        stopSelf()
    }

    override fun onDestroy() {

        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }

        vpnInterface = null
        running.set(false)

        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        return super.onBind(intent)
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nader VPN",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(
                NotificationManager::class.java
            )?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(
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
            .setContentTitle("Nader VPN")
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
            createNotification(text)
        )
    }
}
