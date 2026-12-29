package io.underlink.selftest

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.level.GameType
import net.minecraft.world.level.LevelSettings
import net.minecraft.world.level.WorldDataConfiguration
import net.minecraft.world.level.levelgen.WorldOptions
import net.minecraft.world.level.levelgen.presets.WorldPresets

// The parts of the self-test that Minecraft has reshaped between versions. One file like this
// for each shape, picked by `selftest_compat` in versions/<version>.properties.

/** The screen in front, if any. */
internal fun Minecraft.frontScreen(): Screen? = gui.screen()

/** Whether the game is still behind its loading overlay. */
internal fun Minecraft.isLoading(): Boolean = gui.overlay() != null

/** Creates a creative world called [name] and enters it. */
internal fun Minecraft.createWorld(name: String, parent: Screen) {
    val settings = LevelSettings(
        name,
        GameType.CREATIVE,
        LevelSettings.DifficultySettings.DEFAULT,
        true,
        WorldDataConfiguration.DEFAULT,
    )
    createWorldOpenFlows().createFreshLevel(
        name,
        settings,
        WorldOptions(0, false, false),
        { WorldPresets.createNormalWorldDimensions(it) },
        parent,
    )
}
