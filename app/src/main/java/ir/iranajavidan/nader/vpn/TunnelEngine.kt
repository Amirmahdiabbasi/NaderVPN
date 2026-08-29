package ir.iranajavidan.nader.vpn

import android.content.Context
import com.wireguard.android.backend.Backend
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class NaderTunnel(private val context: Context) : Tunnel {
    override fun getName(): String = "nader"
    override fun onStateChange(newState: Tunnel.State) = Unit
}

class WireGuardEngine(context: Context) {
    private val backend: Backend = GoBackend(context.applicationContext)
    private val tunnel = NaderTunnel(context)
    private var active = false

    @Synchronized
    fun connect(configText: String): Result<Unit> = runCatching {
        val config = Config.parse(
            ByteArrayInputStream(configText.toByteArray(StandardCharsets.UTF_8))
        )
        backend.setState(tunnel, Tunnel.State.UP, config)
        active = true
    }

    @Synchronized
    fun disconnect(): Result<Unit> = runCatching {
        backend.setState(tunnel, Tunnel.State.DOWN, null)
        active = false
    }

    fun isConnected(): Boolean = active

    fun backendVersion(): String = runCatching { backend.version }.getOrDefault("unknown")
}
