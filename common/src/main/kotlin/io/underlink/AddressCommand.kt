package io.underlink

import com.mojang.brigadier.CommandDispatcher
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component

/** `/underlink`: shows the address friends join at, to whoever asks, in chat or the console. */
object AddressCommand {
    const val NAME = "underlink"

    @JvmStatic
    fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
        dispatcher.register(
            Commands.literal(NAME).executes { context ->
                val address = Hosting.address()
                if (address == null) {
                    context.source.sendFailure(Component.literal(NOT_REACHABLE))
                    0
                } else {
                    context.source.sendSuccess({ joinMessage(address) }, false)
                    1
                }
            },
        )
    }
}

private const val NOT_REACHABLE =
    "underlink has no address yet. A world gets one once it is open to LAN; a server, a few seconds after it starts."

/** The line that tells players where friends can join, with the address copyable on click. */
internal fun joinMessage(address: String): Component =
    Component.literal("Friends with underlink can join at ").append(copyable(address))
