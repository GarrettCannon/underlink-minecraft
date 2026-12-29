package io.underlink.mixin;

import com.mojang.brigadier.CommandDispatcher;
import io.underlink.AddressCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.HelpCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the mod's command along with /help, which every kind of server registers. How the game
 * collects its commands has changed between versions; this one method has not.
 */
@Mixin(HelpCommand.class)
public class HelpCommandMixin {
	@Inject(method = "register", at = @At("RETURN"))
	private static void underlink$register(CommandDispatcher<CommandSourceStack> dispatcher, CallbackInfo ci) {
		AddressCommand.register(dispatcher);
	}
}
