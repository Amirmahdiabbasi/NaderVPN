package ir.iranajavidan.nader.vpn

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import ca.psiphon.PsiphonTunnel
import java.io.File

/**
 * این سرویس در یک پروسه کاملاً جداگانه (":psiphon") اجرا می‌شود
 * تا از تداخل کتابخانه Go با هسته Xray جلوگیری کند.
 */
class PsiphonService : Service(), PsiphonTunnel.HostService {

    private var tunnel: PsiphonTunnel? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i("PsiphonService", "Starting Psiphon in separate process...")
        startPsiphon()
        return START_NOT_STICKY
    }

    private fun startPsiphon() {
        try {
            tunnel = PsiphonTunnel.newPsiphonTunnel(this)
            tunnel?.start()
        } catch (e: Exception) {
            Log.e("PsiphonService", "Failed to start", e)
        }
    }

    override fun onDestroy() {
        runCatching { tunnel?.stop() }
        tunnel = null
        super.onDestroy()
    }

    // *** پیاده‌سازی متدهای اجباری PsiphonTunnel.HostService ***
    override fun getContext() = this
    override fun getPsiphonConfig(): String {
        val config = org.json.JSONObject()
        try {
            val prefs = getSharedPreferences("psiphon_prefs", MODE_PRIVATE)
            val host = prefs.getString("proxy_host", "") ?: ""
            val port = prefs.getInt("proxy_port", 0)
            if (host.isNotEmpty() && port > 0) {
                config.put("UpstreamProxyUrl", "http://$host:$port")
            }
        } catch (e: Exception) {}
        return config.toString()
    }

    override fun onListeningSocksProxyPort(port: Int) {
        Log.i("PsiphonService", "SOCKS proxy ready on port: $port")
        // نوشتن پورت در فایل برای خواندن توسط پروسه اصلی
        try {
            val file = File(filesDir, "psiphon_port.txt")
            file.writeText(port.toString())
        } catch (e: Exception) {
            Log.e("PsiphonService", "Failed to write port file", e)
        }
    }

    override fun onDiagnosticMessage(message: String) {
        Log.d("PsiphonDiag", message)
    }
    override fun onExiting() {}
}
