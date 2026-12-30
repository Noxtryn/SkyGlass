package dev.skyglass.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.12.2026: Hypixel sends a ping packet in each of its ticks - counted for the bosses' timers (dungeon/ServerClock) and the beach ball (seal/BeachBall). Only read: the game answers it as always. */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class PingPacketMixin {
	@Inject(method = "handlePing", at = @At("HEAD"))
	private void skyglass$tick(ClientboundPingPacket packet, CallbackInfo ci) {
		boolean game = Minecraft.getInstance().isSameThread();
		dev.skyglass.dungeon.BossFights.pinged(game);
		if (game) dev.skyglass.seal.BeachBall.pinged(); // 27.12.2026: in order with the packets that move the ball
	}
}
