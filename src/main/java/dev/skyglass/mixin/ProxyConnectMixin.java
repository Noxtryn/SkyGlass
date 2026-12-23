package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.net.Proxies;
import io.netty.bootstrap.AbstractBootstrap;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import java.net.InetSocketAddress;
import net.minecraft.network.Connection;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Joining a server and asking it for its status: through the player's proxy when one is on (net/Proxies). */
@Mixin(Connection.class)
public abstract class ProxyConnectMixin {
	@WrapOperation(method = "connect", at = @At(value = "INVOKE", target = "Lio/netty/bootstrap/Bootstrap;handler(Lio/netty/channel/ChannelHandler;)Lio/netty/bootstrap/AbstractBootstrap;"))
	private static AbstractBootstrap<?, ?> skyglass$proxy(Bootstrap boot, ChannelHandler game, Operation<AbstractBootstrap<?, ?>> original, InetSocketAddress server, EventLoopGroupHolder net, Connection connection) {
		return original.call(boot, Proxies.wrap(game, server.getAddress()));
	}
}
