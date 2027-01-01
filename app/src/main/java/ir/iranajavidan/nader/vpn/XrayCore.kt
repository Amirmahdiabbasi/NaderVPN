package ir.iranajavidan.nader.vpn

import android.content.Context
import android.util.Log
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object XrayCore {
    private var isInitialized = AtomicBoolean(false)
    private var coreController: CoreController? = null

    // فایل لاگ هسته (بخش log در کانفیگ Xray) و آفست خوانده‌شده تا فقط خطوط جدید اضافه شوند
    private var coreLogFile: File? = null
    private var coreLogOffset: Long = 0L

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs

    @Synchronized
    private fun addLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _logs.value = (_logs.value + "[$time] $message").takeLast(500)
        Log.d("XrayCoreLog", message)
    }

    /** مسیر فایل لاگ هسته؛ در کانفیگ Xray به عنوان log.error استفاده می‌شود. */
    fun coreLogPath(): String = coreLogFile?.absolutePath ?: ""

    /** پاک کردن فایل لاگ هسته قبل از هر تلاش اتصال. */
    @Synchronized
    fun resetCoreLog() {
        try { coreLogFile?.delete() } catch (_: Throwable) {}
        coreLogOffset = 0L
    }

    /**
     * خواندن خطوط جدید فایل لاگ هسته و افزودن آن‌ها به XrayCore.logs.
     * باید از ترد پس‌زمینه (IO) صدا زده شود، نه از UI thread.
     */
    @Synchronized
    fun refreshCoreLogs() {
        val file = coreLogFile ?: return
        try {
            if (!file.exists()) return
            val bytes = file.readBytes()
            if (bytes.size < coreLogOffset) coreLogOffset = 0L // فایل کوتاه‌تر شده (پاک/بازنویسی شده)
            if (bytes.size <= coreLogOffset) return
            val start = coreLogOffset.toInt()
            val newText = String(bytes, start, bytes.size - start, Charsets.UTF_8)
            coreLogOffset = bytes.size.toLong()
            val lines = newText.split('\n').map { it.trimEnd('\r') }.filter { it.isNotBlank() }
            // لاگ debug می‌تواند طولانی باشد؛ فقط بخش جدید را (با سقف) به لیست اضافه می‌کنیم
            lines.takeLast(200).forEach { line -> addLog("[core] $line") }
        } catch (e: Throwable) {
            addLog("خطا در خواندن لاگ هسته: ${e.message}")
        }
    }

    fun init(context: Context) {
        coreLogFile = File(context.filesDir, "xray-error.log")
        if (isInitialized.compareAndSet(false, true)) {
            try {
                Seq.setContext(context.applicationContext)
                val assetPath = context.getDir("assets", Context.MODE_PRIVATE).absolutePath
                Libv2ray.initCoreEnv(assetPath, "nader_device_v1")
                copyAssetsTo(context, File(assetPath))
                addLog("هسته Xray مقداردهی اولیه شد.")
            } catch (e: Throwable) {
                addLog("خطا در Init: ${e.message}")
                isInitialized.set(false)
            }
        }
    }

    fun start(xrayJson: String, tunFd: Int, onStats: (String) -> Unit): Boolean {
        return try {
            val jsonObj = JSONObject(xrayJson)
            if (!jsonObj.has("outbounds") || jsonObj.getJSONArray("outbounds").length() == 0) {
                throw Exception("کانفیگ دارای بخش outbounds نیست.")
            }

            if (coreController == null) {
                val callback = object : CoreCallbackHandler {
                    override fun onEmitStatus(code: Long, message: String?): Long {
                        addLog("وضعیت هسته: $code - $message")
                        if (code == 0L && message != null) onStats(message)
                        return 0L
                    }
                    override fun shutdown(): Long = 0L
                    override fun startup(): Long = 0L
                }
                coreController = Libv2ray.newCoreController(callback)
            }
            coreController?.startLoop(xrayJson, tunFd)
            addLog("اتصال Xray برقرار شد.")
            refreshCoreLogs()
            true
        } catch (e: Throwable) {
            addLog("خطا در اتصال: ${e.message}")
            refreshCoreLogs()
            false
        }
    }

    fun stop() {
        try {
            coreController?.stopLoop()
            addLog("اتصال Xray قطع شد.")
        } catch (e: Throwable) {
            addLog("خطا در قطع اتصال: ${e.message}")
        }
        refreshCoreLogs()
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
            addLog("خطا در پینگ: ${e.message}")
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
