package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor

class NaderVpnService : VpnService() {
    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ir.iranajavidan.nader.CONNECT") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel("nader", "Nader VPN", NotificationManager.IMPORTANCE_LOW)
                getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
            }
            val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, "nader")
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }.setContentTitle("نادر").setContentText("متصل").setSmallIcon(android.R.drawable.stat_sys_warning).build()

            startForeground(1, notification)

            try {
                vpnInterface = Builder()
                    .setSession("NaderVPN")
                    .addAddress("10.0.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("8.8.8.8")
                    .establish()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            try {
                vpnInterface?.close()
                vpnInterface = null
            } catch (_: Exception) {}
            stopForeground(true)
            stopSelf()
        }
        return START_NOT_STICKY
    }
}
