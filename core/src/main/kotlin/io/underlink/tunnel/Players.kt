package io.underlink.tunnel

import computer.iroh.EndpointId
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * The address a player with the identity [id] is known by on a server: the same one every
 * time, and a different one for each identity as near as 28 bits allow.
 *
 * A player's bytes reach the server from a socket on the server's own machine, and their real
 * address is not always known (a relay may be in between), so this stands in for it wherever
 * the server tells players apart by address: its log, IP bans, per-address limits. It is taken
 * from 240.0.0.0/4, which is reserved and never routed, so it cannot be a real player's and
 * is not mistaken for a local one. It is IPv4 because that is all Minecraft's IP bans handle.
 */
fun playerAddress(id: EndpointId): InetAddress {
    val hash = MessageDigest.getInstance("SHA-256").digest(id.toBytes())
    val address = byteArrayOf((hash[0].toInt() or 0xF0).toByte(), hash[1], hash[2], hash[3])
    // All ones is the broadcast address.
    if (address.all { it == 0xFF.toByte() }) address[3] = 0xFE.toByte()
    return InetAddress.getByAddress(address)
}

/**
 * Whose connection each socket a host has open to its server is. The server sees such a socket
 * as a connection from its own machine, and asks here who is really behind it.
 */
object Players {
    private val behind = ConcurrentHashMap<InetSocketAddress, InetSocketAddress>()

    /**
     * The address to know the player by whose connection arrived from [seen], or null if
     * [seen] is not one of a host's sockets.
     */
    @JvmStatic
    fun addressOf(seen: SocketAddress?): InetSocketAddress? = behind[seen]

    /** Records, for as long as [block] runs, that the socket bound to [local] carries [player]. */
    internal suspend fun <T> carrying(local: InetSocketAddress, player: EndpointId, block: suspend () -> T): T {
        behind[local] = InetSocketAddress(playerAddress(player), local.port)
        try {
            return block()
        } finally {
            behind.remove(local)
        }
    }
}
