package ir.iranajavidan.nader.domain

/**
 * Selects an available adapter and optionally performs bounded failover.
 * The manager intentionally does not contain protocol-specific tunneling code.
 */
class ProtocolManager(
    private val adapters: List<ProtocolAdapter>,
    private val maxAttempts: Int = 3
) {
    suspend fun connect(config: ServerConfig): Result<Unit> {
        val candidates = adapters.filter {
            config.protocol == ProtocolType.AUTO || supports(it, config.protocol)
        }.take(maxAttempts)

        if (candidates.isEmpty()) {
            return Result.failure(IllegalStateException("No compatible protocol adapter"))
        }

        var last: Throwable? = null
        for (adapter in candidates) {
            val result = runCatching { adapter.connect(config) }.fold(
                onSuccess = { it },
                onFailure = { Result.failure(it) }
            )
            if (result.isSuccess) return result
            last = result.exceptionOrNull()
        }
        return Result.failure(last ?: IllegalStateException("Connection failed"))
    }

    suspend fun disconnectAll() {
        adapters.forEach { runCatching { it.disconnect() } }
    }

    private fun supports(adapter: ProtocolAdapter, protocol: ProtocolType): Boolean =
        when (protocol) {
            ProtocolType.VMESS -> adapter.id == "vmess"
            ProtocolType.PSIPHON -> adapter.id == "psiphon"
            ProtocolType.CDN_SNI -> adapter.id == "cdn_sni"
            ProtocolType.AUTO -> true
        }
}
