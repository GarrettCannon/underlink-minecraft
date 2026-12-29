package io.underlink.tunnel

import computer.iroh.EndpointId

/** What marks a server address as an endpoint id rather than a DNS name. */
const val SUFFIX = ".iroh"

private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz234567"
private const val ID_BYTES = 32

/** An id's 256 bits in 5-bit letters. */
private const val ID_LETTERS = 52

/**
 * The address players type into the server address box to reach the host with this id.
 *
 * The id is written in base32 rather than iroh's usual hex: Minecraft treats the host as a DNS
 * name and blanks one with a label over 63 letters, which 64 hex digits would be.
 */
fun addressOf(id: EndpointId): String =
    id.toBytes()
        .joinToString("") { (it.toInt() and 0xFF).toString(2).padStart(8, '0') }
        .chunked(5)
        .joinToString("") { ALPHABET[it.padEnd(5, '0').toInt(2)].toString() } + SUFFIX

/** The endpoint id in a server address's host name, or null if it is an ordinary host name. */
fun parseAddress(host: String): EndpointId? {
    val letters = host.lowercase().takeIf { it.endsWith(SUFFIX) }?.removeSuffix(SUFFIX) ?: return null
    if (letters.length != ID_LETTERS || letters.any { it !in ALPHABET }) return null
    val bytes = letters
        .map { ALPHABET.indexOf(it).toString(2).padStart(5, '0') }
        .joinToString("")
        .chunked(8)
        .take(ID_BYTES)
        .map { it.toInt(2).toByte() }
        .toByteArray()
    // Not every 32 bytes are a valid key.
    return runCatching { EndpointId.fromBytes(bytes) }.getOrNull()
}
