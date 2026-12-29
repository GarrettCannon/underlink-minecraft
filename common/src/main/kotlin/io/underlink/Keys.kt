package io.underlink

import io.underlink.tunnel.Host
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.HexFormat

/** The key saved in [file], or a new one saved there. A file that cannot be read is replaced. */
internal fun loadOrCreateKey(file: Path): ByteArray =
    runCatching { HexFormat.of().parseHex(Files.readString(file).trim()) }
        .getOrNull()
        ?.takeIf { it.size == 32 }
        ?: Host.newSecretKey().also { key ->
            Files.writeString(file, HexFormat.of().formatHex(key))
            // Whoever holds the key can pose as its owner; keep it to them where the OS can.
            try {
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"))
            } catch (_: UnsupportedOperationException) {
            }
        }
