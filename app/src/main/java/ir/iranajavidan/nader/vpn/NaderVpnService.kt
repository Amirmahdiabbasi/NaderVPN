package ir.iranajavidan.nader.vpn

import android.content.Intent
import android.net.VpnService

class NaderVpnService : VpnService() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int, startCount: Int): Int {
        return START_NOT_STICKY
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }
}
