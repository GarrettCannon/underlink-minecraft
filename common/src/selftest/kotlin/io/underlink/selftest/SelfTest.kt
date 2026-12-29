package io.underlink.selftest

import io.underlink.AddressCommand
import io.underlink.Hosting
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.client.multiplayer.resolver.ServerNameResolver
import net.minecraft.commands.CommandSource
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import org.slf4j.LoggerFactory
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

private val log = LoggerFactory.getLogger("underlink-selftest")

/** The file in the game folder that says how the run went: its first word is PASSED or FAILED. */
private const val RESULT_FILE = "selftest.result"

/** How long the whole run may take. Coming up on the public network is most of it. */
private val TIMEOUT = TimeUnit.MINUTES.toNanos(3)

/**
 * Plays through one session with no hands: creates a singleplayer world, opens it to LAN, and
 * asks it for its status the way a friend's server list would, by the address the mod
 * announces. While that connection is open it checks who the server takes it to be from. The request leaves through the public relays, so this needs a network. The
 * result goes to [RESULT_FILE] and the game closes.
 *
 * It touches only vanilla Minecraft, so the same test runs on every loader.
 */
object SelfTest {
    private sealed interface Step {
        data object AwaitingTitle : Step
        data object CreatingWorld : Step
        data object AwaitingAddress : Step
        data class Pinging(val address: String, val status: CompletableFuture<Status>) : Step
        data object Finished : Step
    }

    private var step: Step = Step.AwaitingTitle
    private val started = System.nanoTime()

    @JvmStatic
    fun tick(minecraft: Minecraft) {
        if (step == Step.Finished) return
        step = try {
            check(System.nanoTime() - started < TIMEOUT) {
                "timed out at $step, showing ${minecraft.frontScreen()?.javaClass?.name}"
            }
            advance(minecraft, step)
        } catch (e: Exception) {
            finish(minecraft, "FAILED: $e")
        }
    }

    private fun advance(minecraft: Minecraft, step: Step): Step = when (step) {
        Step.AwaitingTitle -> {
            // Whatever the game opens on once it has loaded: the title, a first-run prompt, or a
            // loader's list of warnings.
            val screen = minecraft.frontScreen()
            if (screen != null && !minecraft.isLoading()) {
                minecraft.createWorld("selftest-${System.currentTimeMillis()}", screen)
                Step.CreatingWorld
            } else {
                step
            }
        }

        Step.CreatingWorld -> {
            val server = minecraft.singleplayerServer
            if (minecraft.player != null && server != null) {
                // The command behind the "Open to LAN" button, which has kept its form across
                // versions where the method it calls has not.
                server.execute {
                    server.commands.performPrefixedCommand(checkNotNull(server.createCommandSourceStack()), "publish")
                }
                Step.AwaitingAddress
            } else {
                step
            }
        }

        Step.AwaitingAddress ->
            Hosting.address()
                ?.let { address ->
                    val server = checkNotNull(minecraft.singleplayerServer)
                    checkAddressCommand(server, address)
                    Step.Pinging(address, inBackground { statusOf(address, server) })
                }
                ?: step

        is Step.Pinging ->
            if (step.status.isDone) {
                val (status, seenAs) = step.status.join()
                check("\"version\"" in status) { "not a server status: $status" }
                finish(minecraft, "PASSED: status through ${step.address}, seen as $seenAs: $status")
            } else {
                step
            }

        Step.Finished -> step
    }

    private fun finish(minecraft: Minecraft, result: String): Step {
        log.info("underlink self-test {}", result)
        Files.writeString(minecraft.gameDirectory.toPath().resolve(RESULT_FILE), result + "\n")
        minecraft.stop()
        return Step.Finished
    }
}

/** Runs `/underlink` on the server and checks that what it says back is [address]. */
private fun checkAddressCommand(server: MinecraftServer, address: String) {
    val said = CopyOnWriteArrayList<String>()
    val listener = object : CommandSource {
        override fun sendSystemMessage(message: Component) {
            said += message.string
        }

        override fun acceptsSuccess() = true
        override fun acceptsFailure() = true
        override fun shouldInformAdmins() = false
    }
    CompletableFuture.runAsync(
        {
            val source = checkNotNull(server.createCommandSourceStack()).withSource(listener)
            server.commands.performPrefixedCommand(source, AddressCommand.NAME)
        },
        server,
    ).get(10, TimeUnit.SECONDS)
    check(said.any { address in it }) { "/${AddressCommand.NAME} said $said" }
}

/**
 * Runs [work] on a thread of its own. A new thread takes the game's class loader from the one
 * that starts it, which the shared pool's threads do not have.
 */
private fun <T> inBackground(work: () -> T): CompletableFuture<T> =
    CompletableFuture<T>().also { result ->
        thread(isDaemon = true, name = "underlink-selftest") {
            try {
                result.complete(work())
            } catch (e: Throwable) {
                result.completeExceptionally(e)
            }
        }
    }

/** A server's status as JSON, and the address the server knew the asker by. */
data class Status(val json: String, val seenAs: InetAddress)

/**
 * The status of [server], asked for at [address] through the game's own address resolver, and
 * who the server took the question to be from.
 */
private fun statusOf(address: String, server: MinecraftServer): Status {
    // The resolver a server-list entry or Direct Connection goes through.
    val local = ServerNameResolver.DEFAULT.resolveAddress(ServerAddress.parseString(address))
        .orElseThrow { IllegalStateException("$address did not resolve") }
        .asInetSocketAddress()
    check(local.address.isLoopbackAddress) { "$address resolved to $local" }
    return Socket(local.address, local.port).use { socket ->
        socket.soTimeout = 30_000
        val out = socket.getOutputStream()
        sendHandshake(out, address)
        // The server now holds the connection open, waiting to be asked something.
        val seenAs = awaitPlayerSeenBy(server)
        requestStatus(out)
        Status(readStatus(socket.getInputStream()), seenAs)
    }
}

/** Where [server] takes each of its connections to be from. */
private fun addressesSeenBy(server: MinecraftServer): List<SocketAddress> {
    val connections = checkNotNull(server.connection).connections
    return synchronized(connections) { connections.map { it.remoteAddress } }
}

/**
 * The address [server] knows a player who joined by `.iroh` address by, one from 240.0.0.0/4,
 * once it has such a connection.
 */
private fun awaitPlayerSeenBy(server: MinecraftServer): InetAddress {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
    while (true) {
        val seen = addressesSeenBy(server)
        seen.filterIsInstance<InetSocketAddress>()
            .map { it.address }
            .firstOrNull { (it.address[0].toInt() and 0xF0) == 0xF0 }
            ?.let { return it }
        check(System.nanoTime() < deadline) { "the server saw nobody but $seen" }
        Thread.sleep(50)
    }
}

/** The handshake that says a status request is coming. */
private fun sendHandshake(out: OutputStream, host: String) {
    val handshake = ByteArrayOutputStream().also { body ->
        body.writeVarInt(0) // packet id
        body.writeVarInt(0) // protocol version; a status request may send any
        host.toByteArray().let { body.writeVarInt(it.size); body.write(it) }
        DataOutputStream(body).writeShort(25565)
        body.writeVarInt(1) // next state: status
    }.toByteArray()
    out.writeVarInt(handshake.size)
    out.write(handshake)
    out.flush()
}

private fun requestStatus(out: OutputStream) {
    out.writeVarInt(1) // length
    out.writeVarInt(0) // packet id: status request
    out.flush()
}

/** The JSON in the status response. */
private fun readStatus(input: InputStream): String {
    input.readVarInt() // length
    check(input.readVarInt() == 0) { "not a status response" }
    val json = ByteArray(input.readVarInt())
    DataInputStream(input).readFully(json)
    return String(json)
}

private fun OutputStream.writeVarInt(value: Int) {
    var rest = value
    while (rest and 0x7F.inv() != 0) {
        write(rest and 0x7F or 0x80)
        rest = rest ushr 7
    }
    write(rest)
}

private fun InputStream.readVarInt(): Int {
    var value = 0
    var shift = 0
    while (true) {
        val byte = read()
        check(byte >= 0) { "connection closed" }
        value = value or ((byte and 0x7F) shl shift)
        if (byte and 0x80 == 0) return value
        shift += 7
    }
}
