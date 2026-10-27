package ir.iranajavidan.nader.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class VpnConfig(
    val id: String, val name: String, val protocol: String, val address: String,
    var ping: Long = -1L, val jsonConfig: String
)

class ConfigManager(context: Context) {
    private val file = File(context.filesDir, "configs.json")

    fun getAllConfigs(): List<VpnConfig> {
        if (!file.exists()) return emptyList()
        return try {
            val list = mutableListOf<VpnConfig>()
            val array = JSONArray(file.readText())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(VpnConfig(obj.getString("id"), obj.getString("name"), obj.getString("protocol"), obj.getString("address"), obj.optLong("ping", -1L), obj.getString("jsonConfig")))
            }
            list
        } catch (e: Exception) { emptyList() }
    }

    fun saveConfig(config: VpnConfig) {
        val configs = getAllConfigs().toMutableList()
        configs.removeAll { it.id == config.id }
        configs.add(0, config)
        saveAll(configs)
    }

    fun saveMultipleConfigs(newConfigs: List<VpnConfig>) {
        val configs = getAllConfigs().toMutableList()
        newConfigs.forEach { newConfig ->
            configs.removeAll { it.id == newConfig.id || it.jsonConfig == newConfig.jsonConfig }
            configs.add(0, newConfig)
        }
        saveAll(configs)
    }

    fun deleteConfig(id: String) {
        val configs = getAllConfigs().toMutableList()
        configs.removeAll { it.id == id }
        saveAll(configs)
    }

    fun updatePing(id: String, ping: Long) {
        val configs = getAllConfigs().toMutableList()
        val index = configs.indexOfFirst { it.id == id }
        if (index != -1) { configs[index] = configs[index].copy(ping = ping); saveAll(configs) }
    }

    fun exportAllConfigsToJson(): String {
        val array = JSONArray()
        getAllConfigs().forEach {
            array.put(JSONObject().apply {
                put("id", it.id); put("name", it.name); put("protocol", it.protocol)
                put("address", it.address); put("ping", it.ping); put("jsonConfig", it.jsonConfig)
            })
        }
        return array.toString()
    }

    fun importConfigsFromJson(jsonString: String): Boolean {
        return try {
            val array = JSONArray(jsonString)
            val imported = mutableListOf<VpnConfig>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                imported.add(VpnConfig(obj.getString("id"), obj.getString("name"), obj.getString("protocol"), obj.getString("address"), obj.optLong("ping", -1L), obj.getString("jsonConfig")))
            }
            saveMultipleConfigs(imported)
            true
        } catch (e: Exception) { false }
    }

    private fun saveAll(configs: List<VpnConfig>) {
        val array = JSONArray()
        configs.forEach {
            array.put(JSONObject().apply {
                put("id", it.id); put("name", it.name); put("protocol", it.protocol)
                put("address", it.address); put("ping", it.ping); put("jsonConfig", it.jsonConfig)
            })
        }
        file.writeText(array.toString())
    }
}
