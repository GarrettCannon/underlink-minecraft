package io.underlink.mixin;

import java.net.InetSocketAddress;
import java.util.Optional;

import io.underlink.tunnel.Joining;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resolves a {@code <endpoint id>.iroh} address to a loopback port that leads to that host. */
@Mixin(ServerNameResolver.class)
public class ServerNameResolverMixin {
	@Inject(method = "resolveAddress", at = @At("HEAD"), cancellable = true)
	private void underlink$resolve(ServerAddress address, CallbackInfoReturnable<Optional<ResolvedServerAddress>> cir) {
		InetSocketAddress local = Joining.resolve(address.getHost());
		if (local != null) {
			cir.setReturnValue(Optional.of(ResolvedServerAddress.from(local)));
		}
	}
}
