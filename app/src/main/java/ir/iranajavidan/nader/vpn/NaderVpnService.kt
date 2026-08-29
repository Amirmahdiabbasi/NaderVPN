class WireGuardTunnelEngine(
    private val context: Context,
    private val configText: String
) : TunnelEngine {
    
    private var vpnInterface: ParcelFileDescriptor? = null

    override suspend fun start() {
        withContext(Dispatchers.IO) {
            val builder = (context as VpnService).Builder().apply {
                setSession("NaderVPN")
                // تنظیم آدرس IP مجازی برای تونل
                addAddress("10.0.0.2", 32)
                // هدایت صحیح تمام ترافیک اینترنت به داخل تونل
                addRoute("0.0.0.0", 0)
                // تنظیم دی‌ان‌اس معتبر
                addDnsServer("8.8.8.8")
                addDnsServer("1.1.1.1")
                // جلوگیری از قطع دسترسی در برخی نسخه‌های اندروید
                setBlocking(true)
            }

            vpnInterface = builder.establish()
            if (vpnInterface == null) {
                throw IllegalStateException("VPN interface establishment failed by system")
            }
        }
    }

    override suspend fun stop() {
        withContext(Dispatchers.IO) {
            try {
                vpnInterface?.close()
                vpnInterface = null
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
