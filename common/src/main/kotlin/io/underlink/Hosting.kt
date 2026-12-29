package io.underlink

import io.underlink.tunnel.Host
import io.underlink.tunnel.Network
import io.underlink.tunnel.addressOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.storage.LevelResource
import org.slf4j.LoggerFactory
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.HexFormat
import java.util.concurrent.atomic.AtomicReference

private val log = LoggerFactory.getLogger("underlink")

/** The name of the file in a world's folder that holds its identity, so its address never changes. */
private const val KEY_FILE = "underlink.key"

/** The one server this game is making reachable, if any. */
object Hosting {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val current = AtomicReference<Deferred<Host>?>(null)

    /**
     * Makes [server], which has just started listening on [port], reachable, and tells its
     * players the address. [bound] is the address it listens on, or null for all of them.
     */
    @JvmStatic
    fun publish(server: MinecraftServer, bound: InetAddress?, port: Int) {
        val keyFile = server.getWorldPath(LevelResource.ROOT).resolve(KEY_FILE)
        val reachableAt = bound?.takeUnless { it.isAnyLocalAddress } ?: InetAddress.getLoopbackAddress()
        val target = InetSocketAddress(reachableAt, port)
        val starting = scope.async { Host.start(target, loadOrCreateKey(keyFile), Network.Public) }
        current.getAndSet(starting)?.let(::close)
        scope.launch {
            runCatching { starting.await() }
                .onSuccess { announce(server, addressOf(it.id)) }
                .onFailure { log.error("underlink: could not make this server reachable", it) }
        }
    }

    /** The address friends join at, once the server is reachable. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun address(): String? =
        current.get()
            ?.takeIf { it.isCompleted && it.getCompletionExceptionOrNull() == null }
            ?.let { addressOf(it.getCompleted().id) }

    @JvmStatic
    fun unpublish() {
        current.getAndSet(null)?.let(::close)
    }

    private fun close(host: Deferred<Host>) {
        scope.launch { runCatching { host.await() }.getOrNull()?.close() }
    }
}

private fun announce(server: MinecraftServer, address: String) {
    log.info("underlink: friends can join at {}", address)
    server.execute { server.playerList.broadcastSystemMessage(joinMessage(address), false) }
}

/** The key saved in [file], or a new one saved there. A file that cannot be read is replaced. */
private fun loadOrCreateKey(file: Path): ByteArray =
    runCatching { HexFormat.of().parseHex(Files.readString(file).trim()) }
        .getOrNull()
        ?.takeIf { it.size == 32 }
        ?: Host.newSecretKey().also { key ->
            Files.writeString(file, HexFormat.of().formatHex(key))
            // Whoever holds the key can pose as this server; keep it to the owner where the OS can.
            try {
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"))
            } catch (_: UnsupportedOperationException) {
            }
        }
