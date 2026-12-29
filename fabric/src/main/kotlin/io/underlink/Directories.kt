package io.underlink

import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Path

// Where the game keeps its files, which each loader has its own way of saying.

/** The folder with `mods/` and `saves/` in it. */
internal fun gameDirectory(): Path = FabricLoader.getInstance().gameDir

/** The folder for mods' settings files. */
internal fun configDirectory(): Path = FabricLoader.getInstance().configDir
