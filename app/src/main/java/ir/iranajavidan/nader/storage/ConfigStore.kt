package ir.iranajavidan.nader.storage

import android.content.Context

class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("nader_config", Context.MODE_PRIVATE)

    fun save(name: String, config: String) {
        prefs.edit().putString("name", name).putString("config", config).apply()
    }

    fun name(): String = prefs.getString("name", "بدون نام") ?: "بدون نام"
    fun config(): String? = prefs.getString("config", null)

    fun clear() = prefs.edit().clear().apply()
}
