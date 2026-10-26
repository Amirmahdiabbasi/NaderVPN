package ir.iranajavidan.nader.utils

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

object ConfigParser {
    fun parseLinkToJson(link: String): String? {
        return try {
            when {
                link.startsWith("vless://") -> parseVless(link)
                link.startsWith("vmess://") -> parseVmess(link)
                link.startsWith("trojan://") -> parseTrojan(link)
                link.startsWith("{") -> link // از قبل JSON است
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseVless(link: String): String {
        val uri = Uri.parse(link)
        val uuid = uri.userInfo ?: ""
        val host = uri.host ?: ""
        val port = if (uri.port != -1) uri.port else 443
        val params = uri.queryParameterNames.associateWith { uri.getQueryParameter(it) }
        
        val network = params["type"] ?: "tcp"
        val security = params["security"] ?: "none"
        val sni = params["sni"] ?: host
        val fp = params["fp"] ?: "chrome"
        val pbk = params["pbk"] ?: ""
        val sid = params["sid"] ?: ""
        val flow = params["flow"] ?: ""

        val user = JSONObject().put("id", uuid).put("encryption", "none")
        if (flow.isNotEmpty()) user.put("flow", flow)

        val vnext = JSONObject()
            .put("address", host)
            .put("port", port)
            .put("users", JSONArray().put(user))

        val streamSettings = JSONObject()
            .put("network", network)
            .put("security", security)

        if (security == "reality") {
            streamSettings.put("realitySettings", JSONObject()
                .put("serverName", sni)
                .put("fingerprint", fp)
                .put("publicKey", pbk)
                .put("shortId", sid)
            )
        } else if (security == "tls") {
            streamSettings.put("tlsSettings", JSONObject()
                .put("serverName", sni)
                .put("allowInsecure", false)
            )
        }

        return JSONObject()
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", "vless")
                .put("settings", JSONObject().put("vnext", JSONArray().put(vnext)))
                .put("streamSettings", streamSettings)
            )).toString()
    }

    private fun parseVmess(link: String): String {
        val base64Str = link.substringAfter("vmess://").substringBefore("#")
        val decoded = String(Base64.getDecoder().decode(base64Str))
        val json = JSONObject(decoded)
        
        val host = json.optString("add")
        val port = json.optInt("port")
        val uuid = json.optString("id")
        val network = json.optString("net", "tcp")
        val tls = if (json.optString("tls") == "tls") "tls" else "none"

        val user = JSONObject().put("id", uuid).put("alterId", 0).put("security", "auto")
        val vnext = JSONObject().put("address", host).put("port", port).put("users", JSONArray().put(user))

        return JSONObject()
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", "vmess")
                .put("settings", JSONObject().put("vnext", JSONArray().put(vnext)))
                .put("streamSettings", JSONObject().put("network", network).put("security", tls))
            )).toString()
    }

    private fun parseTrojan(link: String): String {
        val uri = Uri.parse(link)
        val password = uri.userInfo ?: ""
        val host = uri.host ?: ""
        val port = if (uri.port != -1) uri.port else 443
        
        val user = JSONObject().put("password", password)
        val server = JSONObject().put("address", host).put("port", port).put("password", password)

        return JSONObject()
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", "trojan")
                .put("settings", JSONObject().put("servers", JSONArray().put(server)))
                .put("streamSettings", JSONObject().put("security", "tls"))
            )).toString()
    }
}
