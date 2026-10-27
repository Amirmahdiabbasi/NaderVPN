package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import org.json.JSONObject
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
                Libv2ray.initCoreEnv(assetPath, "nader_device_v1")
                copyAssetsTo(context, File(assetPath))
                Log.i("XrayCore", "✅ Core initialized successfully")
            } catch (e: Throwable) {
                Log.e("XrayCore", "❌ Init failed", e)
                isInitialized.set(false)
            }
        }
    }

    fun start(xrayJson: String, tunFd: Int, onStats: (String) -> Unit): Boolean {
        return try {
            // اعتبارسنجی سخت‌گیرانه قبل از ارسال به هسته
            val jsonObj = JSONObject(xrayJson)
            if (!jsonObj.has("outbounds") || jsonObj.getJSONArray("outbounds").length() == 0) {
                throw Exception("کانفیگ دارای بخش outbounds نیست.")
            }

            if (coreController == null) {
                val callback = object : CoreCallbackHandler {
                    override fun onEmitStatus(code: Long, message: String?): Long {
                        Log.d("XrayCore", "Status: $code - $message")
                        if (code == 0L && message != null) onStats(message)
                        return 0L
                    }
                    override fun shutdown(): Long = 0L
                    override fun startup(): Long = 0L
                }
                coreController = Libv2ray.newCoreController(callback)
            }
            coreController?.startLoop(xrayJson, tunFd)
            Log.i("XrayCore", "✅ Core started on fd: $tunFd")
            true
        } catch (e: Throwable) {
            Log.e("XrayCore", "❌ Start failed", e)
            false
        }
    }

    fun stop() {
        try { coreController?.stopLoop(); Log.i("XrayCore", "🛑 Core stopped") } catch (e: Throwable) {}
        coreController = null
    }

    fun getStats(): String? {
        return try { coreController?.queryAllOutboundTrafficStats() } catch (e: Throwable) { null }
    }

    fun measurePing(configJson: String): Long {
        return try {
            if (configJson.isBlank()) return -1L
            val cleanJson = configJson.replace("\uFEFF", "").replace("\u200B", "").replace("\n", "").replace("\r", "").trim()
            val jsonObj = JSONObject(cleanJson)
            if (!jsonObj.has("outbounds") || jsonObj.getJSONArray("outbounds").length() == 0) return -1L
            
            val delay = Libv2ray.measureOutboundDelay(cleanJson, "https://www.google.com")
            if (delay < 0) -1L else delay
        } catch (e: Throwable) {
            Log.e("XrayCore", "❌ Ping failed", e)
            -1L
        }
    }

    private fun copyAssetsTo(context: Context, destDir: File) {
        if (!destDir.exists()) destDir.mkdirs()
        listOf("geoip.dat", "geosite.dat").forEach { name ->
            val f = File(destDir, name)
            if (!f.exists()) { try { context.assets.open(name).use { i -> f.outputStream().use { o -> i.copyTo(o) } } } catch (e: Throwable) {} }
        }
    }
}
