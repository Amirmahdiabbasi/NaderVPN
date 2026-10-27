package ir.iranajavidan.nader.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("vpn_settings", Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(prefs.getString("theme_mode", "DARK") ?: "DARK")
    var dnsServers by mutableStateOf(prefs.getString("dns_servers", "1.1.1.1") ?: "1.1.1.1")
    var domainStrategy by mutableStateOf(prefs.getString("domain_strategy", "IPIfNonMatch") ?: "IPIfNonMatch")
    
    // Routing & Sniffing
    var bypassLan by mutableStateOf(prefs.getBoolean("bypass_lan", true))
    var bypassIran by mutableStateOf(prefs.getBoolean("bypass_iran", true))
    var bypassAds by mutableStateOf(prefs.getBoolean("bypass_ads", false))
    var enableSniffing by mutableStateOf(prefs.getBoolean("enable_sniffing", true))
    
    // Per-App
    var enablePerApp by mutableStateOf(prefs.getBoolean("enable_per_app", false))
    var bypassAppsList by mutableStateOf(prefs.getStringSet("bypass_apps_list", emptySet()) ?: emptySet())

    // Mux
    var enableMux by mutableStateOf(prefs.getBoolean("enable_mux", false))
    var muxConcurrency by mutableStateOf(prefs.getInt("mux_concurrency", 8))

    // Fragment
    var enableFragment by mutableStateOf(prefs.getBoolean("enable_fragment", false))
    var fragmentLength by mutableStateOf(prefs.getString("fragment_length", "100-200") ?: "100-200")
    var fragmentInterval by mutableStateOf(prefs.getString("fragment_interval", "10") ?: "10")

    // Advanced
    var preferIpv6 by mutableStateOf(prefs.getBoolean("prefer_ipv6", false))
    var logLevel by mutableStateOf(prefs.getString("log_level", "warning") ?: "warning")

    fun save() {
        prefs.edit().apply {
            putString("theme_mode", themeMode)
            putString("dns_servers", dnsServers)
            putString("domain_strategy", domainStrategy)
            putBoolean("bypass_lan", bypassLan)
            putBoolean("bypass_iran", bypassIran)
            putBoolean("bypass_ads", bypassAds)
            putBoolean("enable_sniffing", enableSniffing)
            putBoolean("enable_per_app", enablePerApp)
            putStringSet("bypass_apps_list", bypassAppsList)
            putBoolean("enable_mux", enableMux)
            putInt("mux_concurrency", muxConcurrency)
            putBoolean("enable_fragment", enableFragment)
            putString("fragment_length", fragmentLength)
            putString("fragment_interval", fragmentInterval)
            putBoolean("prefer_ipv6", preferIpv6)
            putString("log_level", logLevel)
            apply()
        }
    }
}
