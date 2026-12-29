package io.underlink.tunnel

import computer.iroh.EndpointAddr
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/** The hosts this game has looked up, each open on a loopback port for as long as the game runs. */
object Joining {
    private val endpoint by lazy { runBlocking { Join.endpoint(Network.Public) } }
    private val joins = ConcurrentHashMap<String, Join>()

    /**
     * Where to connect for the server address [host]: a loopback port that leads to the host,
     * or null if [host] is an ordinary name for DNS to resolve.
     */
    @JvmStatic
    fun resolve(host: String): InetSocketAddress? {
        val id = parseAddress(host) ?: return null
        return joins.computeIfAbsent(id.toString()) {
            Join.open(endpoint, EndpointAddr(id, null, emptyList()))
        }.local
    }
}
