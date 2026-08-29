package ir.iranajavidan.nader.domain

/**
 * Placeholders keep the application buildable without bundling third-party
 * tunneling engines. Replace these with properly licensed, maintained SDKs.
 */
abstract class UnconfiguredAdapter(
    override val id: String,
    override val displayName: String
) : ProtocolAdapter {
    override suspend fun connect(config: ServerConfig): Result<Unit> =
        Result.failure(UnsupportedOperationException("$displayName engine is not configured"))

    override suspend fun disconnect() = Unit
    override fun isConnected(): Boolean = false
}

class VmessAdapter : UnconfiguredAdapter("vmess", "V2Ray / VMess")
class PsiphonAdapter : UnconfiguredAdapter("psiphon", "Psiphon")
class CdnSniAdapter : UnconfiguredAdapter("cdn_sni", "CDN + SNI")
