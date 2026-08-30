package ir.iranajavidan.nader.vpn

import libXray.LibXray
import org.json.JSONObject

class XrayEngine {

    fun convertShareLink(link: String): Result<String> {
        return runCatching {
            val request = JSONObject()
                .put("convertShareLinksToXrayJson", JSONObject()
                    .put("text", link)
                )

            val response = LibXray.invoke(request.toString())

            require(response.isNotBlank()) {
                "libXray پاسخ خالی برگرداند"
            }

            response
        }
    }

    fun run(xrayJson: String): Result<String> {
        return runCatching {
            val request = JSONObject()
                .put("runXray", JSONObject()
                    .put("xrayJson", xrayJson)
                )

            val response = LibXray.invoke(request.toString())

            require(response.isNotBlank()) {
                "libXray پاسخ خالی برگرداند"
            }

            response
        }
    }

    fun test(xrayJson: String): Result<String> {
        return runCatching {
            val request = JSONObject()
                .put("testXray", JSONObject()
                    .put("xrayJson", xrayJson)
                )

            val response = LibXray.invoke(request.toString())

            require(response.isNotBlank()) {
                "libXray پاسخ خالی برگرداند"
            }

            response
        }
    }

    fun stop(): Result<String> {
        return runCatching {
            val request = JSONObject()
                .put("stopXray", JSONObject())

            LibXray.invoke(request.toString())
        }
    }
}
