package io.underlink.tunnel

import computer.iroh.EndpointId
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** A TCP server that sends back whatever it reads, until the client stops sending. */
private fun echoServer(): ServerSocket {
    val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    thread(isDaemon = true) {
        while (true) {
            val socket = runCatching { server.accept() }.getOrNull() ?: break
            thread(isDaemon = true) {
                socket.use { it.getInputStream().transferTo(it.getOutputStream()) }
            }
        }
    }
    return server
}

class TunnelTest {
    @Test fun bytesCrossTheTunnelBothWays() = runBlocking {
        withTimeout(30_000) {
            val server = echoServer()
            val host = Host.start(
                InetSocketAddress(server.inetAddress, server.localPort),
                Host.newSecretKey(),
                Network.Minimal,
            )
            val endpoint = Join.endpoint(Network.Minimal)
            val join = Join.open(endpoint, host.addr)

            // Two connections, one of them larger than any single read.
            val payloads = listOf("hello".toByteArray(), ByteArray(1_000_000) { (it % 251).toByte() })
            val echoed = payloads.map { payload ->
                Socket(join.local.address, join.local.port).use { socket ->
                    thread(isDaemon = true) {
                        socket.getOutputStream().write(payload)
                        socket.shutdownOutput()
                    }
                    socket.getInputStream().readAllBytes()
                }
            }
            payloads.zip(echoed).forEach { (sent, got) -> assertContentEquals(sent, got) }

            join.close()
            endpoint.shutdown()
            host.close()
            server.close()
        }
    }

    @Test fun theSameKeyGivesTheSameId() = runBlocking {
        val key = Host.newSecretKey()
        val target = InetSocketAddress(InetAddress.getLoopbackAddress(), 1)
        val first = Host.start(target, key, Network.Minimal)
        val id = first.id.toString()
        first.close()
        val second = Host.start(target, key, Network.Minimal)
        assertEquals(id, second.id.toString())
        assertEquals(second.id, EndpointId.fromString(id))
        println("endpoint id looks like: $id (${id.length} chars)")
        second.close()
    }
}
