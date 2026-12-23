package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.net.Proxies;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddressResolver;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** With a proxy on, a server's name is looked up by the proxy, not from here (net/Proxies). Minecraft's list of blocked servers is asked as before. */
@Mixin(ServerNameResolver.class)
public abstract class ServerNameResolverMixin {
	@WrapOperation(method = "resolveAddress", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/resolver/ServerAddressResolver;resolve(Lnet/minecraft/client/multiplayer/resolver/ServerAddress;)Ljava/util/Optional;"))
	private Optional<ResolvedServerAddress> skyglass$byProxy(ServerAddressResolver resolver, ServerAddress server, Operation<Optional<ResolvedServerAddress>> original) {
		InetSocketAddress unasked = Proxies.unasked(server.getHost(), server.getPort());
		return unasked != null ? Optional.of(ResolvedServerAddress.from(unasked)) : original.call(resolver, server);
	}
}
