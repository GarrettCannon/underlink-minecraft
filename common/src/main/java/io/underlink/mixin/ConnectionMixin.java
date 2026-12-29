package io.underlink.mixin;

import java.net.SocketAddress;

import io.netty.channel.ChannelHandlerContext;
import io.underlink.tunnel.Players;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives a player who joined by {@code .iroh} address an address of their own. Their connection
 * reaches the server from a socket on the server's own machine, so without this every such
 * player would be 127.0.0.1 to the log, to IP bans and to anything else that goes by address.
 */
@Mixin(Connection.class)
public class ConnectionMixin {
	@Shadow
	private SocketAddress address;

	@Inject(method = "channelActive", at = @At("RETURN"))
	private void underlink$player(ChannelHandlerContext context, CallbackInfo ci) {
		SocketAddress player = Players.addressOf(address);
		if (player != null) {
			address = player;
		}
	}
}
