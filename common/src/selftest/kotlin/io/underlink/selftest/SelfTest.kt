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
import java.net.Socket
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
 * announces. The request leaves through the public relays, so this needs a network. The
 * result goes to [RESULT_FILE] and the game closes.
 *
 * It touches only vanilla Minecraft, so the same test runs on every loader.
 */
object SelfTest {
    private sealed interface Step {
        data object AwaitingTitle : Step
        data object CreatingWorld : Step
        data object AwaitingAddress : Step
        data class Pinging(val address: String, val status: CompletableFuture<String>) : Step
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
                    checkAddressCommand(checkNotNull(minecraft.singleplayerServer), address)
                    Step.Pinging(address, inBackground { statusOf(address) })
                }
                ?: step

        is Step.Pinging ->
            if (step.status.isDone) {
                val status = step.status.join()
                check("\"version\"" in status) { "not a server status: $status" }
                finish(minecraft, "PASSED: status through ${step.address}: $status")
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

/** The status of the server at [address], asked for through the game's own address resolver. */
private fun statusOf(address: String): String {
    // The resolver a server-list entry or Direct Connection goes through.
    val local = ServerNameResolver.DEFAULT.resolveAddress(ServerAddress.parseString(address))
        .orElseThrow { IllegalStateException("$address did not resolve") }
        .asInetSocketAddress()
    check(local.address.isLoopbackAddress) { "$address resolved to $local" }
    return Socket(local.address, local.port).use { socket ->
        socket.soTimeout = 30_000
        requestStatus(socket.getOutputStream(), address)
        readStatus(socket.getInputStream())
    }
}

/** The handshake asking for status, then the status request. */
private fun requestStatus(out: OutputStream, host: String) {
    val handshake = ByteArrayOutputStream().also { body ->
        body.writeVarInt(0) // packet id
        body.writeVarInt(0) // protocol version; a status request may send any
        host.toByteArray().let { body.writeVarInt(it.size); body.write(it) }
        DataOutputStream(body).writeShort(25565)
        body.writeVarInt(1) // next state: status
    }.toByteArray()
    out.writeVarInt(handshake.size)
    out.write(handshake)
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
