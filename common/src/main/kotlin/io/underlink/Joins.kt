package io.underlink

import io.underlink.tunnel.Joining
import java.net.InetSocketAddress

/**
 * The name of the file in the game folder that holds this player's identity. Servers know a
 * player who joins by `.iroh` address by it, so it is kept between sessions. It is in the game
 * folder, not the config folder, because config folders get copied into modpacks.
 */
private const val KEY_FILE = "underlink-player.key"

/** The servers this game has looked up by `.iroh` address. */
object Joins {
    private val joining = Joining(
        secretKey = { loadOrCreateKey(gameDirectory().resolve(KEY_FILE)) },
        network = { Settings.network() },
    )

    /**
     * Where to connect for the server address [host]: a loopback port that leads to the host,
     * or null if [host] is an ordinary name for DNS to resolve.
     */
    @JvmStatic
    fun resolve(host: String): InetSocketAddress? = joining.resolve(host)
}
