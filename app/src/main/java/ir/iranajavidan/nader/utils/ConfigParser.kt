package ir.iranajavidan.nader.utils

import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

object ConfigParser {
    fun parseLinkToJson(link: String): String? {
        return try {
            val t = link.replace("\uFEFF", "").replace("\u200B", "").trim()
            when {
                t.startsWith("vless://") -> parseVless(t)
                t.startsWith("vmess://") -> parseVmess(t)
                t.startsWith("{") -> JSONObject(t).toString()
                else -> null
            }
        } catch (e: Exception) { null }
    }

    private fun parseVless(link: String): String {
        val uri = Uri.parse(link)
        val q = uri.queryParameterNames.associateWith { uri.getQueryParameter(it) }
        
        // *** استفاده از رمزنگاری اصلی لینک ***
        val encryption = q["encryption"] ?: "none"
        
        val user = JSONObject().put("id", uri.userInfo ?: "").put("encryption", encryption)
        if (q["flow"] != null && q["flow"]!!.isNotEmpty()) user.put("flow", q["flow"])
        
        val vnext = JSONObject()
            .put("address", uri.host ?: "")
            .put("port", if (uri.port != -1) uri.port else 443)
            .put("users", JSONArray().put(user))
            
        val stream = JSONObject()
            .put("network", q["type"] ?: "tcp")
            .put("security", q["security"] ?: "none")
        
        if (q["security"] == "reality") {
            stream.put("realitySettings", JSONObject()
                .put("serverName", q["sni"] ?: "")
                .put("fingerprint", q["fp"] ?: "chrome")
                .put("publicKey", q["pbk"] ?: "")
                .put("shortId", q["sid"] ?: ""))
        } else if (q["security"] == "tls") {
            stream.put("tlsSettings", JSONObject().put("serverName", q["sni"] ?: ""))
        }
        
        if (q["type"] == "ws") {
            stream.put("wsSettings", JSONObject().put("path", q["path"] ?: "/").put("headers", JSONObject().put("Host", q["host"] ?: "")))
        }

        return JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", "vless")
                .put("settings", JSONObject().put("vnext", JSONArray().put(vnext)))
                .put("streamSettings", stream)))
            .toString()
    }

    private fun parseVmess(link: String): String {
        var b = link.substringAfter("vmess://").substringBefore("#")
        while (b.length % 4 != 0) b += "="
        val j = JSONObject(String(Base64.decode(b, Base64.DEFAULT)))

        val user = JSONObject().put("id", j.optString("id")).put("alterId", 0).put("security", "auto")
        val vnext = JSONObject().put("address", j.optString("add")).put("port", j.optInt("port", 443)).put("users", JSONArray().put(user))
        val stream = JSONObject().put("network", j.optString("net", "tcp")).put("security", if (j.optString("tls") == "tls") "tls" else "none")
        
        if (j.optString("net") == "ws") {
            stream.put("wsSettings", JSONObject().put("path", j.optString("path", "/")).put("headers", JSONObject().put("Host", j.optString("host", ""))))
        }

        return JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", "vmess")
                .put("settings", JSONObject().put("vnext", JSONArray().put(vnext)))
                .put("streamSettings", stream)))
            .toString()
    }
}
