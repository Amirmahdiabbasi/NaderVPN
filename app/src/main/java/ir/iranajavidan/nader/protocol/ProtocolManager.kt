package ir.iranajavidan.nader.protocol

class ProtocolManager {

    fun detect(config: String): ProtocolType? {
        val value = config.trim()

        return when {
            value.startsWith("vless://", ignoreCase = true) ->
                ProtocolType.VLESS

            value.startsWith("vmess://", ignoreCase = true) ->
                ProtocolType.VMESS

            value.startsWith("wireguard://", ignoreCase = true) ->
                ProtocolType.WIREGUARD

            value.contains("[Interface]", ignoreCase = true) &&
                value.contains("[Peer]", ignoreCase = true) ->
                ProtocolType.WIREGUARD

            else -> null
        }
    }

    fun parse(config: String): ProtocolConfig? {
        val type = detect(config) ?: return null

        return ProtocolConfig(
            type = type,
            rawConfig = config.trim()
        )
    }
}
