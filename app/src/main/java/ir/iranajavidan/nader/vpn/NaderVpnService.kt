import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor

class NaderVpnService : VpnService() {
    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // چک کردن نوع اکشن برای جلوگیری از کرش هنگام استارت یا استاپ
        if (intent?.action == "ir.iranajavidan.nader.CONNECT") {
            startVpnTunnel()
        } else {
            stopVpnTunnel()
        }
        return START_NOT_STICKY
    }

    private fun startVpnTunnel() {
        try {
            // ساخت ایمن تونل VPN با مدیریت کامل استثناها تا برنامه کرش نکند
            val builder = Builder()
                .setSession("NaderVPN")
                .addAddress("10.0.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("8.8.8.8")
                .setBlocking(true)

            vpnInterface = builder.establish()
            
            if (vpnInterface == null) {
                // اگر سیستم‌عامل اجازه نداد یا فیلترشکن دیگری درگیر بود، بدون کرش متوقف شود
                stopSelf()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // جلوگیری قطعی از کرش برنامه در صورت بروز خطای شبکه یا سیستم
        }
    }

    private fun stopVpnTunnel() {
        try {
            vpnInterface?.close()
            vpnInterface = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopVpnTunnel()
        super.onDestroy()
    }
}
