package io.underlink

import net.neoforged.fml.loading.FMLPaths
import java.nio.file.Path

// Where the game keeps its files, which each loader has its own way of saying.

/** The folder with `mods/` and `saves/` in it. */
internal fun gameDirectory(): Path = FMLPaths.GAMEDIR.get()

/** The folder for mods' settings files. */
internal fun configDirectory(): Path = FMLPaths.CONFIGDIR.get()
