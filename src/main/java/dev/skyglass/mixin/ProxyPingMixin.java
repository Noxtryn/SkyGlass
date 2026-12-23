package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.net.Proxies;
import io.netty.bootstrap.AbstractBootstrap;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelHandler;
import java.net.InetSocketAddress;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The question very old servers understand has a way of its own: it takes the proxy, too, or it would show them the player's address. */
@Mixin(ServerStatusPinger.class)
public abstract class ProxyPingMixin {
	@WrapOperation(method = "pingLegacyServer", at = @At(value = "INVOKE", target = "Lio/netty/bootstrap/Bootstrap;handler(Lio/netty/channel/ChannelHandler;)Lio/netty/bootstrap/AbstractBootstrap;"))
	private AbstractBootstrap<?, ?> skyglass$proxy(Bootstrap boot, ChannelHandler game, Operation<AbstractBootstrap<?, ?>> original, InetSocketAddress server) {
		return original.call(boot, Proxies.wrap(game, server.getAddress()));
	}
}
