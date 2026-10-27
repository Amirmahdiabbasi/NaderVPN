package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import ca.psiphon.PsiphonTunnel
import org.json.JSONObject

class PsiphonManager(
    private val context: Context,
    private val onProxyReady: (Int) -> Unit,
    private val onError: (String) -> Unit
) : PsiphonTunnel.HostService {

    private var tunnel: PsiphonTunnel? = null
    var socksPort: Int = 0
    var upstreamProxyHost: String = ""
    var upstreamProxyPort: Int = 0

    fun start(host: String? = null, port: Int = 0) {
        try {
            upstreamProxyHost = host ?: ""
            upstreamProxyPort = port
            tunnel = PsiphonTunnel.newPsiphonTunnel(this)
            tunnel?.start()
        } catch (e: Exception) {
            Log.e("PsiphonManager", "Start failed", e)
            onError(e.message ?: "Psiphon start failed")
        }
    }

    fun stop() {
        runCatching { tunnel?.stop() }
        tunnel = null
    }

    // *** پیاده‌سازی دقیقا بر اساس خروجی javap ***

    override fun getContext(): Context = context

    override fun getPsiphonConfig(): String {
        val config = JSONObject()
        try {
            // تنظیمات اختیاری برای پروکسی دستی
            if (upstreamProxyHost.isNotEmpty() && upstreamProxyPort > 0) {
                config.put("UpstreamProxyUrl", "http://$upstreamProxyHost:$upstreamProxyPort")
            }
        } catch (e: Exception) {
            Log.e("PsiphonManager", "Error building config", e)
        }
        return config.toString()
    }

    override fun onListeningSocksProxyPort(port: Int) {
        socksPort = port
        Log.i("PsiphonManager", "SOCKS Proxy ready on port: $port")
        onProxyReady(port)
    }

    override fun onListeningHttpProxyPort(port: Int) {
        Log.i("PsiphonManager", "HTTP Proxy ready on port: $port")
    }

    override fun onDiagnosticMessage(message: String) {
        Log.d("PsiphonDiag", message)
    }

    override fun onExiting() {
        Log.w("PsiphonManager", "Psiphon exiting")
    }
}
