package io.underlink.tunnel

import computer.iroh.EndpointOptions
import computer.iroh.RelayMode
import computer.iroh.presetMinimal
import computer.iroh.presetN0

/** The protocol a host accepts: one bi stream per Minecraft connection, carrying its bytes as they are. */
val ALPN: ByteArray = "underlink/minecraft/1".toByteArray()

/** How an endpoint finds and reaches the other side. */
enum class Network {
    /** n0's relays and discovery: an endpoint id alone is enough to dial. */
    Public,

    /** No relay and no discovery, for tests: the dialler must know the host's socket addresses. */
    Minimal,
}

internal fun Network.options(secretKey: ByteArray?, alpns: List<ByteArray>?): EndpointOptions =
    when (this) {
        Network.Public -> EndpointOptions(preset = presetN0(), secretKey = secretKey, alpns = alpns)
        Network.Minimal ->
            EndpointOptions(
                preset = presetMinimal(),
                bindAddr = "127.0.0.1:0",
                secretKey = secretKey,
                alpns = alpns,
                relayMode = RelayMode.disabled(),
            )
    }
