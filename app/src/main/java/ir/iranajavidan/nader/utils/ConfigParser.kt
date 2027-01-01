package ir.iranajavidan.nader.utils

import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

object ConfigParser {
    fun parseLinkToJson(link: String): String? {
        return try {
            val t = link.replace("\uFEFF", "").replace("\u200B", "").replace("\n", "").replace("\r", "").trim()
            when {
                t.startsWith("vless://") -> parseVless(t)
                t.startsWith("vmess://") -> parseVmess(t)
                t.startsWith("trojan://") -> parseTrojan(t)
                t.startsWith("ss://") -> parseShadowsocks(t)
                t.startsWith("{") -> JSONObject(t).toString()
                else -> null
            }
        } catch (e: Exception) { null }
    }

    private fun parseVless(link: String): String {
        val uri = Uri.parse(link)
        val q = uri.queryParameterNames.associateWith { uri.getQueryParameter(it)?.trim() ?: "" }
        // در VLESS فیلد encryption الزامی است؛ اگر خالی/ناموجود بود باید "none" باشد
        val encryption = q["encryption"]?.trim()?.takeIf { it.isNotEmpty() } ?: "none"
        val user = JSONObject().put("id", uri.userInfo?.trim() ?: "").put("encryption", encryption)
        if (!q["flow"].isNullOrEmpty()) user.put("flow", q["flow"])
        val vnext = JSONObject().put("address", uri.host?.trim() ?: "").put("port", if (uri.port != -1) uri.port else 443).put("users", JSONArray().put(user))
        val stream = JSONObject().put("network", q["type"] ?: "tcp").put("security", q["security"] ?: "none")
        if (q["security"] == "reality") {
            stream.put("realitySettings", JSONObject().put("serverName", q["sni"] ?: "").put("fingerprint", q["fp"] ?: "chrome").put("publicKey", q["pbk"] ?: "").put("shortId", q["sid"] ?: ""))
        } else if (q["security"] == "tls") {
            stream.put("tlsSettings", JSONObject().put("serverName", q["sni"] ?: ""))
        }
        if (q["type"] == "ws") stream.put("wsSettings", JSONObject().put("path", q["path"] ?: "/").put("headers", JSONObject().put("Host", q["host"] ?: "")))
        else if (q["type"] == "httpupgrade") stream.put("httpupgradeSettings", JSONObject().put("path", q["path"] ?: "/").put("host", q["host"] ?: ""))
        return buildConfig("vless", vnext, stream)
    }

    private fun parseVmess(link: String): String {
        var b = link.substringAfter("vmess://").substringBefore("#").trim()
        while (b.length % 4 != 0) b += "="
        val j = JSONObject(String(Base64.decode(b, Base64.DEFAULT)))
        val user = JSONObject().put("id", j.optString("id").trim()).put("alterId", 0).put("security", "auto")
        val vnext = JSONObject().put("address", j.optString("add").trim()).put("port", j.optInt("port", 443)).put("users", JSONArray().put(user))
        val stream = JSONObject().put("network", j.optString("net", "tcp")).put("security", if (j.optString("tls") == "tls") "tls" else "none")
        if (j.optString("net") == "ws") stream.put("wsSettings", JSONObject().put("path", j.optString("path", "/").trim()).put("headers", JSONObject().put("Host", j.optString("host", "").trim())))
        return buildConfig("vmess", vnext, stream)
    }

    private fun parseTrojan(link: String): String {
        val uri = Uri.parse(link)
        val q = uri.queryParameterNames.associateWith { uri.getQueryParameter(it)?.trim() ?: "" }
        val user = JSONObject().put("password", uri.userInfo?.trim() ?: "")
        val vnext = JSONObject().put("address", uri.host?.trim() ?: "").put("port", if (uri.port != -1) uri.port else 443).put("users", JSONArray().put(user))
        val stream = JSONObject().put("network", q["type"] ?: "tcp").put("security", "tls")
        if (q["type"] == "ws") stream.put("wsSettings", JSONObject().put("path", q["path"] ?: "/").put("headers", JSONObject().put("Host", q["host"] ?: "")))
        return buildConfig("trojan", vnext, stream)
    }

    private fun parseShadowsocks(link: String): String {
        var raw = link.substringAfter("ss://").substringBefore("#")
        if (raw.contains("@")) {
            // فرمت جدید: ss://BASE64(method:password)@host:port
            val parts = raw.split("@")
            val userInfo = String(Base64.decode(parts[0], Base64.URL_SAFE or Base64.NO_PADDING))
            val method = userInfo.substringBefore(":")
            val password = userInfo.substringAfter(":")
            val hostPort = parts[1].split(":")
            val server = JSONObject().put("address", hostPort[0]).put("port", hostPort[1].toInt()).put("method", method).put("password", password)
            return buildShadowsocksConfig(server)
        } else {
            // فرمت قدیمی: ss://BASE64(method:password@host:port)
            while (raw.length % 4 != 0) raw += "="
            val decoded = String(Base64.decode(raw, Base64.URL_SAFE or Base64.NO_PADDING))
            val method = decoded.substringBefore(":")
            val rest = decoded.substringAfter(":")
            val password = rest.substringBefore("@")
            val hostPort = rest.substringAfter("@").split(":")
            val server = JSONObject().put("address", hostPort[0]).put("port", hostPort[1].toInt()).put("method", method).put("password", password)
            return buildShadowsocksConfig(server)
        }
    }

    private fun buildShadowsocksConfig(server: JSONObject): String {
        return JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", "shadowsocks")
                .put("settings", JSONObject().put("servers", JSONArray().put(server)))))
            .toString()
    }

    private fun buildConfig(protocol: String, vnext: JSONObject, stream: JSONObject): String {
        return JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("outbounds", JSONArray().put(JSONObject()
                .put("protocol", protocol)
                .put("settings", JSONObject().put("vnext", JSONArray().put(vnext)))
                .put("streamSettings", stream)))
            .toString()
    }
}
