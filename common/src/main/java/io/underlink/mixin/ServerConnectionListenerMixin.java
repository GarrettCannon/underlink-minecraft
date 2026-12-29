package io.underlink.mixin;

import java.net.InetAddress;

import io.underlink.Hosting;
import net.minecraft.server.network.ServerConnectionListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes a server reachable for exactly as long as it listens for players on the network: a
 * dedicated server from the moment it is up, a singleplayer world while it is open to LAN.
 * Opening the port is the one step both go through, and it has kept its shape across
 * Minecraft versions where the methods around it have not.
 */
@Mixin(ServerConnectionListener.class)
public class ServerConnectionListenerMixin {
	@Inject(method = "startTcpServerListener", at = @At("RETURN"))
	private void underlink$listening(InetAddress address, int port, CallbackInfo ci) {
		Hosting.publish(((ServerConnectionListener) (Object) this).getServer(), address, port);
	}

	/** Closing a world to LAN again. Versions without that have no such method to hook. */
	@Inject(method = "stopTcpServerListener", at = @At("HEAD"), require = 0)
	private void underlink$closed(CallbackInfo ci) {
		Hosting.unpublish();
	}
}
