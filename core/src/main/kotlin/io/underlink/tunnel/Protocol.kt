package io.underlink.tunnel

import computer.iroh.EndpointOptions
import computer.iroh.RelayMode
import computer.iroh.presetMinimal
import computer.iroh.presetN0

/** The protocol a host accepts: one bi stream per Minecraft connection, carrying its bytes as they are. */
val ALPN: ByteArray = "underlink/minecraft/1".toByteArray()

/** How an endpoint finds and reaches the other side. */
sealed interface Network {
    /**
     * n0's discovery, so an endpoint id alone is enough to dial. Traffic that cannot go
     * directly is carried by the relays at the URLs in [relays], or by n0's if there are none.
     */
    data class Public(val relays: List<String> = emptyList()) : Network

    /** No relay and no discovery, for tests: the dialler must know the host's socket addresses. */
    data object Minimal : Network
}

internal fun Network.options(secretKey: ByteArray, alpns: List<ByteArray>?): EndpointOptions =
    when (this) {
        is Network.Public ->
            EndpointOptions(
                preset = presetN0(),
                secretKey = secretKey,
                alpns = alpns,
                relayMode = if (relays.isEmpty()) null else relayMode(relays),
            )

        Network.Minimal ->
            EndpointOptions(
                preset = presetMinimal(),
                bindAddr = "127.0.0.1:0",
                secretKey = secretKey,
                alpns = alpns,
                relayMode = RelayMode.disabled(),
            )
    }

private fun relayMode(relays: List<String>): RelayMode =
    try {
        RelayMode.customFromUrls(relays)
    } catch (e: Exception) {
        throw IllegalArgumentException("these are not all relay addresses (like https://relay.example.com): $relays", e)
    }
