package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object XrayCore {
    private var isInitialized = AtomicBoolean(false)
    private var coreController: CoreController? = null

    // سیستم لاگ زنده
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs

    private fun addLog(message: String) {
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        _logs.value = (_logs.value + "[$time] $message").takeLast(200) // نگه داشتن ۲۰۰ لاگ آخر
    }

    fun init(context: Context) {
        if (isInitialized.compareAndSet(false, true)) {
            try {
                Seq.setContext(context.applicationContext)
                val assetPath = context.getDir("assets", Context.MODE_PRIVATE).absolutePath
                Libv2ray.initCoreEnv(assetPath, "nader_device_id")
                copyAssetsTo(context, File(assetPath))
                addLog("هسته Xray با موفقیت مقداردهی اولیه شد.")
            } catch (e: Exception) {
                Log.e("XrayCore", "Init failed", e)
                addLog("خطا در مقداردهی اولیه هسته: ${e.message}")
            }
        }
    }

    fun start(xrayJson: String, tunFd: Int, onStats: (String) -> Unit): Boolean {
        return try {
            if (coreController == null) {
                val callback = object : CoreCallbackHandler {
                    override fun onEmitStatus(code: Long, message: String?): Long {
                        addLog("وضعیت: $code - $message")
                        if (code == 0L && message != null) onStats(message)
                        return 0L
                    }
                    override fun shutdown(): Long = 0L
                    override fun startup(): Long = 0L
                }
                coreController = Libv2ray.newCoreController(callback)
            }
            addLog("در حال اجرای هسته Xray...")
            coreController?.startLoop(xrayJson, tunFd)
            addLog("هسته Xray با موفقیت اجرا شد.")
            true
        } catch (e: Exception) {
            Log.e("XrayCore", "Start failed", e)
            addLog("خطا در اجرای هسته: ${e.message}")
            false
        }
    }

    fun stop() {
        runCatching { coreController?.stopLoop() }
        coreController = null
        addLog("هسته Xray متوقف شد.")
    }

    fun getStats(): String? = try { coreController?.queryAllOutboundTrafficStats() } catch (e: Exception) { null }

    fun measurePing(configJson: String): Long {
        return try {
            addLog("در حال تست پینگ...")
            val delay = Libv2ray.measureOutboundDelay(configJson, "https://www.google.com")
            addLog("نتیجه پینگ: $delay ms")
            delay
        } catch (e: Exception) {
            addLog("خطا در تست پینگ: ${e.message}")
            -1L
        }
    }

    private fun copyAssetsTo(context: Context, destDir: File) {
        if (!destDir.exists()) destDir.mkdirs()
        listOf("geoip.dat", "geosite.dat").forEach { name ->
            val f = File(destDir, name)
            if (!f.exists()) { try { context.assets.open(name).use { i -> f.outputStream().use { o -> i.copyTo(o) } } } catch (e: Exception) {} }
        }
    }
}
