package io.underlink.selftest.mixin;

import io.underlink.selftest.SelfTest;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the self-test a turn on every client tick. */
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void underlink$selftest(CallbackInfo ci) {
		SelfTest.tick((Minecraft) (Object) this);
	}
}
