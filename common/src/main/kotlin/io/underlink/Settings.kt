package io.underlink

import io.underlink.tunnel.Network
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.util.Properties

private val log = LoggerFactory.getLogger("underlink")

/** The name of the settings file in the game's config folder. */
private const val SETTINGS_FILE = "underlink.properties"

private const val RELAYS = "relays"

/** What a new settings file says: every setting, explained, at its default. */
private val DEFAULTS = """
    # underlink settings. Changes apply the next time the game or server starts.

    # The relay servers that carry a connection when two machines cannot reach each other
    # directly. Empty means iroh's public relays, run by n0.
    #
    # To use relays of your own (https://github.com/n0-computer/iroh, the iroh-relay program),
    # list their addresses, separated by commas:
    #   relays=https://relay.example.com
    #
    # This is for whoever hosts: players are told the host's relay when they look up its
    # address, and need no setting to use it. Set it on a joining player's game as well only
    # if that player should not use the public relays at all.
    $RELAYS=
""".trimIndent() + "\n"

/** The settings in [SETTINGS_FILE], which is written with its defaults when there is none. */
internal object Settings {
    /** The network to host and join on, as the file says now. */
    fun network(): Network.Public =
        Network.Public(relays(read())).also {
            if (it.relays.isNotEmpty()) log.info("underlink: using the relays {}", it.relays)
        }

    private fun read(): Properties {
        val file = configDirectory().resolve(SETTINGS_FILE)
        val settings = Properties()
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.parent)
                Files.writeString(file, DEFAULTS)
            }
            Files.newBufferedReader(file).use(settings::load)
        } catch (e: Exception) {
            log.warn("underlink: could not read {}, so its settings are at their defaults: {}", file, e.toString())
        }
        return settings
    }
}

/** The relay URLs in [settings]: none for the public relays. */
internal fun relays(settings: Properties): List<String> =
    settings.getProperty(RELAYS, "").split(',').map(String::trim).filter(String::isNotEmpty)
