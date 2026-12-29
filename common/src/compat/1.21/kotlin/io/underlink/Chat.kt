package io.underlink

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

// The part of the mod that Minecraft has reshaped between versions. One file like this for
// each shape, picked by `compat` in versions/<version>.properties.

/** [text] as a chat link that copies itself when clicked. */
internal fun copyable(text: String): Component =
    Component.literal(text).withStyle {
        it.withColor(ChatFormatting.GREEN)
            .withClickEvent(ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, text))
            .withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to copy")))
    }
