package io.underlink.tunnel

import computer.iroh.BiStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.net.Socket

private const val CHUNK = 64 * 1024

/**
 * Carries bytes both ways between a stream and a TCP socket until both directions have ended.
 * A direction ending is passed on as a half-close; a failure in either one ends the bridge.
 * The socket is closed on the way out.
 */
internal suspend fun bridge(stream: BiStream, socket: Socket) {
    val send = stream.send()
    val recv = stream.recv()
    coroutineScope {
        // A blocked socket read does not see cancellation, so closing the socket is what ends it.
        val guard = launch {
            try {
                awaitCancellation()
            } finally {
                socket.close()
            }
        }
        val outbound = launch(Dispatchers.IO) {
            val input = socket.getInputStream()
            val buffer = ByteArray(CHUNK)
            generateSequence { input.read(buffer).takeIf { it >= 0 } }
                .forEach { send.writeAll(buffer.copyOf(it)) }
            send.finish()
        }
        val inbound = launch(Dispatchers.IO) {
            val output = socket.getOutputStream()
            while (true) {
                // An empty read is the end of the stream.
                val chunk = recv.read(CHUNK.toUInt())
                if (chunk.isEmpty()) break
                output.write(chunk)
                output.flush()
            }
            socket.shutdownOutput()
        }
        joinAll(outbound, inbound)
        guard.cancel()
    }
}
