package ir.iranajavidan.nader.vpn

import android.net.VpnService
import libXray.DialerController

class XrayDialerController(
    private val vpnService: VpnService
) : DialerController {

    override fun protectFd(fd: Long): Boolean {
        return try {
            vpnService.protect(fd.toInt())
        } catch (_: Exception) {
            false
        }
    }
}
