package ir.iranajavidan.nader.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("vpn_settings", Context.MODE_PRIVATE)

    var mode by mutableStateOf(prefs.getString("mode", "XRAY") ?: "XRAY")
    var psiphonHost by mutableStateOf(prefs.getString("psiphon_host", "") ?: "")
    var psiphonPort by mutableStateOf(prefs.getInt("psiphon_port", 0))

    var enableMux by mutableStateOf(prefs.getBoolean("enable_mux", false))
    var muxConcurrency by mutableStateOf(prefs.getInt("mux_concurrency", 8))
    var enableFragment by mutableStateOf(prefs.getBoolean("enable_fragment", false))
    var fragmentLength by mutableStateOf(prefs.getString("fragment_length", "100-200") ?: "100-200")
    var bypassLan by mutableStateOf(prefs.getBoolean("bypass_lan", true))
    var enableSniffing by mutableStateOf(prefs.getBoolean("enable_sniffing", true))

    fun save() {
        prefs.edit().apply {
            putString("mode", mode)
            putString("psiphon_host", psiphonHost)
            putInt("psiphon_port", psiphonPort)
            putBoolean("enable_mux", enableMux)
            putInt("mux_concurrency", muxConcurrency)
            putBoolean("enable_fragment", enableFragment)
            putString("fragment_length", fragmentLength)
            putBoolean("bypass_lan", bypassLan)
            putBoolean("enable_sniffing", enableSniffing)
            apply()
        }
    }
}
