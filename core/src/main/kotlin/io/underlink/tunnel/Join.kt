package io.underlink.tunnel

import computer.iroh.Endpoint
import computer.iroh.EndpointAddr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketException

/**
 * A host's server, opened on a loopback port of this machine. Each TCP connection made to
 * [local] gets a connection of its own to the host, so a server-list ping costs nothing once
 * it is over.
 */
class Join private constructor(
    private val listener: ServerSocket,
    private val scope: CoroutineScope,
) {
    val local: InetSocketAddress get() = InetSocketAddress(listener.inetAddress, listener.localPort)

    fun close() {
        scope.cancel()
        listener.close()
    }

    companion object {
        fun open(endpoint: Endpoint, host: EndpointAddr): Join {
            val listener = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            scope.launch(Dispatchers.IO) {
                while (true) {
                    val socket = try {
                        runInterruptible { listener.accept() }
                    } catch (_: SocketException) {
                        break
                    }
                    socket.tcpNoDelay = true
                    launch {
                        quietly("connection to host") {
                            socket.use {
                                val connection = endpoint.connect(host, ALPN)
                                try {
                                    bridge(connection.openBi(), socket)
                                } finally {
                                    connection.close(0, ByteArray(0))
                                }
                            }
                        }
                    }
                }
            }
            return Join(listener, scope)
        }

        /**
         * An endpoint for dialling hosts, with the identity in [secretKey]: hosts know a player
         * by it. One endpoint serves every [open].
         */
        suspend fun endpoint(secretKey: ByteArray, network: Network): Endpoint =
            Endpoint.bind(network.options(secretKey, null))
    }
}
