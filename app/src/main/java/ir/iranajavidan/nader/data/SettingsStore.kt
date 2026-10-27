package ir.iranajavidan.nader.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("vpn_settings", Context.MODE_PRIVATE)

    var dnsServers by mutableStateOf(prefs.getString("dns_servers", "1.1.1.1") ?: "1.1.1.1")
    var domainStrategy by mutableStateOf(prefs.getString("domain_strategy", "IPIfNonMatch") ?: "IPIfNonMatch")
    
    // سوییچ‌های مسیریابی
    var bypassLan by mutableStateOf(prefs.getBoolean("bypass_lan", true))
    var bypassIran by mutableStateOf(prefs.getBoolean("bypass_iran", true))
    var bypassAds by mutableStateOf(prefs.getBoolean("bypass_ads", false))

    // تنظیمات Sniffing و Mux
    var enableSniffing by mutableStateOf(prefs.getBoolean("enable_sniffing", true))
    var enableMux by mutableStateOf(prefs.getBoolean("enable_mux", false))
    var muxConcurrency by mutableStateOf(prefs.getInt("mux_concurrency", 8))
    var enableFragment by mutableStateOf(prefs.getBoolean("enable_fragment", false))
    var fragmentLength by mutableStateOf(prefs.getString("fragment_length", "100-200") ?: "100-200")

    fun save() {
        prefs.edit().apply {
            putString("dns_servers", dnsServers)
            putString("domain_strategy", domainStrategy)
            putBoolean("bypass_lan", bypassLan)
            putBoolean("bypass_iran", bypassIran)
            putBoolean("bypass_ads", bypassAds)
            putBoolean("enable_sniffing", enableSniffing)
            putBoolean("enable_mux", enableMux)
            putInt("mux_concurrency", muxConcurrency)
            putBoolean("enable_fragment", enableFragment)
            putString("fragment_length", fragmentLength)
            apply()
        }
    }
}
