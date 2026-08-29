package ir.iranajavidan.nader.storage

import android.content.Context
import ir.iranajavidan.nader.domain.ProtocolType
import ir.iranajavidan.nader.domain.ServerConfig
import org.json.JSONArray
import org.json.JSONObject

class ServerStore(context: Context) {
    private val prefs = context.getSharedPreferences("nader_servers", Context.MODE_PRIVATE)

    fun save(server: ServerConfig) {
        val all = load().associateBy { it.id }.toMutableMap()
        all[server.id] = server
        prefs.edit().putString("items", JSONArray(all.values.map {
            JSONObject().apply {
                put("id", it.id); put("name", it.name); put("endpoint", it.endpoint)
                put("port", it.port); put("protocol", it.protocol.name)
            }
        }.toString()).toString()).apply()
    }

    fun load(): List<ServerConfig> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        val a = JSONArray(raw)
        return buildList {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                add(ServerConfig(
                    o.getString("id"), o.getString("name"), o.getString("endpoint"),
                    o.getInt("port"), ProtocolType.valueOf(o.getString("protocol"))
                ))
            }
        }
    }
}
