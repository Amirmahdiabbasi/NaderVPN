package ir.iranajavidan.nader.domain

/**
 * Common contract for protocol engines.
 * Concrete engines should be added as separate, auditable modules.
 */
interface ProtocolAdapter {
    val id: String
    val displayName: String

    suspend fun connect(config: ServerConfig): Result<Unit>
    suspend fun disconnect()
    fun isConnected(): Boolean
}

data class ServerConfig(
    val id: String,
    val name: String,
    val endpoint: String,
    val port: Int,
    val protocol: ProtocolType
)

enum class ProtocolType {
    AUTO, VMESS, PSIPHON, CDN_SNI
}
