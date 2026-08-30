package ir.iranajavidan.nader.protocol

data class ProtocolConfig(
    val type: ProtocolType,
    val rawConfig: String,
    val name: String = "کانفیگ نادر"
)
