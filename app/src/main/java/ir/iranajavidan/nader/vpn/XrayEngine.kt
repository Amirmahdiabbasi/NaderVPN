package ir.iranajavidan.nader.vpn

import libXray.LibXray
import org.json.JSONObject

class XrayEngine {

    fun version(): Result<String> = runCatching {
        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "xrayVersion")

        val response = JSONObject(
            LibXray.invoke(request.toString())
        )

        check(response.optBoolean("success")) {
            response.optString("error", "Xray version failed")
        }

        response
            .getJSONObject("data")
            .getString("version")
    }

    fun test(configJson: String): Result<Unit> = runCatching {

        val payload = JSONObject()
            .put("xrayJson", configJson)

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "testXray")
            .put("payload", payload)

        val response = JSONObject(
            LibXray.invoke(request.toString())
        )

        check(response.optBoolean("success")) {
            response.optString("error", "Xray configuration is invalid")
        }
    }

    fun start(configJson: String): Result<Unit> = runCatching {

        val payload = JSONObject()
            .put("xrayJson", configJson)

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "runXray")
            .put("payload", payload)

        val response = JSONObject(
            LibXray.invoke(request.toString())
        )

        check(response.optBoolean("success")) {
            response.optString("error", "Xray start failed")
        }
    }

    fun stop(): Result<Unit> = runCatching {

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "stopXray")

        val response = JSONObject(
            LibXray.invoke(request.toString())
        )

        check(response.optBoolean("success")) {
            response.optString("error", "Xray stop failed")
        }
    }

    fun isRunning(): Result<Boolean> = runCatching {

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "getXrayState")

        val response = JSONObject(
            LibXray.invoke(request.toString())
        )

        check(response.optBoolean("success")) {
            response.optString("error", "Unable to get Xray state")
        }

        response
            .getJSONObject("data")
            .getBoolean("running")
    }

    fun convertShareLinks(text: String): Result<String> = runCatching {

        val payload = JSONObject()
            .put("text", text)

        val request = JSONObject()
            .put("apiVersion", 1)
            .put("method", "convertShareLinksToXrayJson")
            .put("payload", payload)

        val response = JSONObject(
            LibXray.invoke(request.toString())
        )

        check(response.optBoolean("success")) {
            response.optString("error", "Unable to convert share links")
        }

        response.getString("data")
    }
}
