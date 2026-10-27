package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class XrayEngine(private val context: Context) {
    private var coreController: CoreController? = null
    private val isInitialized = AtomicBoolean(false)

    fun start(xrayJson: String, tunFd: Int, onStats: (String) -> Unit): Boolean {
        return try {
            if (isInitialized.compareAndSet(false, true)) {
                Seq.setContext(context)
                val assetPath = context.getDir("assets", Context.MODE_PRIVATE).absolutePath
                Libv2ray.initCoreEnv(assetPath, getDeviceId())
                copyAssetsTo(File(assetPath))
            }

            val callback = object : CoreCallbackHandler {
                override fun onEmitStatus(code: Long, message: String?): Long {
                    if (code == 0L && message != null) onStats(message)
                    return 0L
                }
                override fun shutdown(): Long = 0L
                override fun startup(): Long = 0L
            }

            coreController = Libv2ray.newCoreController(callback)
            coreController?.startLoop(xrayJson, tunFd)
            true
        } catch (e: Exception) {
            Log.e("XrayEngine", "Start failed", e)
            false
        }
    }

    fun stop() {
        runCatching { coreController?.stopLoop() }
        coreController = null
    }

    fun getStats(): String? {
        return try { coreController?.queryAllOutboundTrafficStats() } catch (e: Exception) { null }
    }

    private fun getDeviceId(): String {
        return try {
            val id = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID).toByteArray()
            android.util.Base64.encodeToString(id.copyOf(32), android.util.Base64.NO_PADDING or android.util.Base64.URL_SAFE)
        } catch (e: Exception) { "" }
    }

    private fun copyAssetsTo(destDir: File) {
        if (!destDir.exists()) destDir.mkdirs()
        listOf("geoip.dat", "geosite.dat").forEach { name ->
            val f = File(destDir, name)
            if (!f.exists()) {
                try { context.assets.open(name).use { i -> f.outputStream().use { o -> i.copyTo(o) } } } catch (e: Exception) {}
            }
        }
    }
}
