package io.underlink.tunnel

import computer.iroh.Connection
import computer.iroh.Endpoint
import computer.iroh.EndpointAddr
import computer.iroh.EndpointId
import computer.iroh.SecretKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.net.InetSocketAddress
import java.net.Socket

private val log = LoggerFactory.getLogger("underlink")

/** A server made reachable by endpoint id: every stream a player opens is bridged to [target]. */
class Host private constructor(
    private val endpoint: Endpoint,
    private val scope: CoroutineScope,
) {
    val id: EndpointId get() = endpoint.id()

    /** The id with the socket addresses this host is bound to, for dialling without discovery. */
    val addr: EndpointAddr get() = endpoint.addr()

    suspend fun close() {
        scope.coroutineContext.job.cancelAndJoin()
        endpoint.shutdown()
    }

    companion object {
        /** Binds an endpoint with the identity in [secretKey] and starts accepting players for [target]. */
        suspend fun start(target: InetSocketAddress, secretKey: ByteArray, network: Network): Host {
            val endpoint = Endpoint.bind(network.options(secretKey, listOf(ALPN)))
            if (network is Network.Public) endpoint.online()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            scope.launch {
                while (true) {
                    val incoming = endpoint.acceptNext() ?: break
                    launch {
                        quietly("player connection") { serve(incoming.accept().connect(), target) }
                    }
                }
            }
            return Host(endpoint, scope)
        }

        /** A new identity: 32 bytes to keep and use every time, so the address stays the same. */
        fun newSecretKey(): ByteArray = SecretKey.generate().toBytes()
    }
}

private suspend fun serve(connection: Connection, target: InetSocketAddress) {
    val id = connection.remoteId()
    val player = "${id.fmtShort()} (${playerAddress(id).hostAddress})"
    log.info("underlink: {} connected", player)
    try {
        supervisorScope {
            while (true) {
                // Throws once the player's connection is gone, which is how this loop ends.
                val stream = connection.acceptBi()
                launch {
                    quietly("stream from $player") {
                        // Bound before it connects, so the server can ask whose it is from the
                        // moment it sees the connection.
                        val socket = Socket()
                        socket.use {
                            socket.bind(InetSocketAddress(target.address, 0))
                            socket.tcpNoDelay = true
                            Players.carrying(socket.localSocketAddress as InetSocketAddress, id) {
                                withContext(Dispatchers.IO) { socket.connect(target) }
                                bridge(stream, socket)
                            }
                        }
                    }
                }
            }
        }
    } finally {
        log.info("underlink: {} disconnected", player)
    }
}

/** Runs [block], logging a failure instead of passing it on: one connection ending must not end the others. */
internal suspend fun quietly(what: String, block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.debug("underlink: {} ended: {}", what, e.toString())
    }
}
