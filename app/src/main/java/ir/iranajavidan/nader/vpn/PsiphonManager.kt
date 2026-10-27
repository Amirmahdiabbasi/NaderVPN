package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import ca.psiphon.PsiphonTunnel
import java.io.File

class PsiphonManager(
    private val context: Context,
    private val onProxyReady: (Int) -> Unit,
    private val onError: (String) -> Unit
) : PsiphonTunnel.HostService {

    private var tunnel: PsiphonTunnel? = null
    var socksPort: Int = 0

    fun start(customProxyHost: String? = null, customProxyPort: Int = 0) {
        try {
            tunnel = PsiphonTunnel.newPsiphonTunnel(this)
            val config = PsiphonTunnel.Config()
            if (!customProxyHost.isNullOrEmpty() && customProxyPort > 0) {
                config.upstreamProxyUrl = "http://$customProxyHost:$customProxyPort"
            }
            tunnel?.start(config)
        } catch (e: Exception) {
            Log.e("PsiphonManager", "Start failed", e)
            onError(e.message ?: "Psiphon start failed")
        }
    }

    fun stop() {
        runCatching { tunnel?.stop() }
        tunnel = null
    }

    override fun getAppName(): String = "NaderVPN"
    override fun getContext(): Context = context
    override fun getFilesDir(): File = context.filesDir
    override fun onDiagnosticMessage(message: String) { Log.d("PsiphonDiag", message) }
    override fun onListeningHttpProxyPort(port: Int) {
        socksPort = port
        onProxyReady(port)
    }
    override fun onExiting() {}
}
