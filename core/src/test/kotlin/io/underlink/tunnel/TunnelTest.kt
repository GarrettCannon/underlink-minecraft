package io.underlink.tunnel

import computer.iroh.EndpointAddr
import computer.iroh.EndpointId
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * A TCP server that sends back whatever it reads, until the client stops sending. Who each
 * connection was from, as a Minecraft server would work it out, goes to [players].
 */
private fun echoServer(players: MutableList<InetSocketAddress?> = CopyOnWriteArrayList()): ServerSocket {
    val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    thread(isDaemon = true) {
        while (true) {
            val socket = runCatching { server.accept() }.getOrNull() ?: break
            players += Players.addressOf(socket.remoteSocketAddress)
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
            val players = CopyOnWriteArrayList<InetSocketAddress?>()
            val server = echoServer(players)
            val host = Host.start(
                InetSocketAddress(server.inetAddress, server.localPort),
                Host.newSecretKey(),
                Network.Minimal,
            )
            val endpoint = Join.endpoint(Host.newSecretKey(), Network.Minimal)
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

            // Both connections were the same player's, at an address that is theirs alone.
            val expected = playerAddress(endpoint.id())
            assertEquals(listOf(expected, expected), players.map { it?.address })
            assertEquals(playerAddress(endpoint.id()), expected)
            assertNotEquals(playerAddress(host.id), expected)
            assertTrue((expected.address[0].toInt() and 0xF0) == 0xF0, "$expected is not in 240.0.0.0/4")

            join.close()
            endpoint.shutdown()
            host.close()
            server.close()
        }
    }

    /**
     * A host on a relay of its own is reached by a player who knows only its id and has no
     * relay setting: discovery tells the player where the host's relay is. Needs that relay and
     * a network, so it runs only when given the relay's URL:
     * `./gradlew :core:test -Punderlink_test_relay=http://localhost:3340`
     */
    @Test fun aHostOnItsOwnRelayIsReachedByItsIdAlone() = runBlocking {
        val relay = System.getProperty("underlink.test.relay").orEmpty()
        assumeTrue(relay.isNotEmpty(), "no relay to test with")
        withTimeout(60_000) {
            val server = echoServer()
            val host = Host.start(
                InetSocketAddress(server.inetAddress, server.localPort),
                Host.newSecretKey(),
                Network.Public(listOf(relay)),
            )
            assertEquals(relay.trimEnd('/'), host.addr.relayUrl()?.trimEnd('/'))

            val endpoint = Join.endpoint(Host.newSecretKey(), Network.Public())
            val join = Join.open(endpoint, EndpointAddr(host.id, null, emptyList()))
            val echoed = Socket(join.local.address, join.local.port).use { socket ->
                socket.getOutputStream().write("hello".toByteArray())
                socket.shutdownOutput()
                socket.getInputStream().readAllBytes()
            }
            assertContentEquals("hello".toByteArray(), echoed)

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
