class WireGuardTunnelEngine(
    private val context: Context,
    private val configText: String
) : TunnelEngine {
    
    private var vpnInterface: ParcelFileDescriptor? = null

    override suspend fun start() {
        // ایجاد و ساخت تونل واقعی VPN در اندروید که باعث ظاهر شدن آیکون VPN بالای صفحه می‌شود
        val builder = (context as VpnService).Builder()
            .setSession("NaderVPN")
            .addAddress("10.0.0.2", 24)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("1.1.1.1")

        // باز کردن رابط تونل
        vpnInterface = builder.establish()
        if (vpnInterface == null) {
            throw IllegalStateException("Failed to establish VPN interface")
        }
        
        // در این بخش می‌توانید خواندن و نوشتن پاکت‌ها یا اتصال به هسته را مدیریت کنید
    }

    override suspend fun stop() {
        try {
            vpnInterface?.close()
            vpnInterface = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
