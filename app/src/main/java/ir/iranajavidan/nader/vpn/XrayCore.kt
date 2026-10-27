package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object XrayCore {
    private var isInitialized = AtomicBoolean(false)
    private var coreController: CoreController? = null

    fun init(context: Context) {
        if (isInitialized.compareAndSet(false, true)) {
            try {
                Seq.setContext(context.applicationContext)
                val assetPath = context.getDir("assets", Context.MODE_PRIVATE).absolutePath
                Libv2ray.initCoreEnv(assetPath, "nader_device_id")
                copyAssetsTo(context, File(assetPath))
            } catch (e: Exception) {
                Log.e("XrayCore", "Init failed", e)
            }
        }
    }

    fun start(xrayJson: String, tunFd: Int, onStats: (String) -> Unit): Boolean {
        return try {
            if (coreController == null) {
                val callback = object : CoreCallbackHandler {
                    override fun onEmitStatus(code: Long, message: String?): Long {
                        if (code == 0L && message != null) onStats(message)
                        return 0L
                    }
                    override fun shutdown(): Long = 0L
                    override fun startup(): Long = 0L
                }
                coreController = Libv2ray.newCoreController(callback)
            }
            coreController?.startLoop(xrayJson, tunFd)
            true
        } catch (e: Exception) {
            Log.e("XrayCore", "Start failed", e)
            false
        }
    }

    fun stop() {
        runCatching { coreController?.stopLoop() }
        coreController = null
    }

    fun getStats(): String? = try { coreController?.queryAllOutboundTrafficStats() } catch (e: Exception) { null }

    fun measurePing(configJson: String): Long = try { Libv2ray.measureOutboundDelay(configJson, "https://www.google.com") } catch (e: Exception) { -1L }

    private fun copyAssetsTo(context: Context, destDir: File) {
        if (!destDir.exists()) destDir.mkdirs()
        listOf("geoip.dat", "geosite.dat").forEach { name ->
            val f = File(destDir, name)
            if (!f.exists()) { try { context.assets.open(name).use { i -> f.outputStream().use { o -> i.copyTo(o) } } } catch (e: Exception) {} }
        }
    }
}
