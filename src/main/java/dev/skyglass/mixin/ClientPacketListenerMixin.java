package dev.skyglass.mixin;

import dev.skyglass.gui.StatsHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server sends the world time once per 20 ticks: how far apart these packets arrive is the server's TPS (see {@link StatsHud}). */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handleMovePlayer", at = @At("HEAD"))
	private void skyglass$moveBefore(net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		dev.skyglass.teleport.SmoothTeleport.beforeMove();
	}

	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void skyglass$moveAfter(net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		dev.skyglass.teleport.SmoothTeleport.afterMove();
	}

	/** Geyser smoke is hidden (its square shows where it is): on the game's thread, before the particles are made. */
	@Inject(method = "handleParticleEvent", at = @At("HEAD"), cancellable = true)
	private void skyglass$particleHide(net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
		if (Minecraft.getInstance().isSameThread() && dev.skyglass.fishing.Geysers.onParticle(packet)) ci.cancel();
	}

	@Inject(method = "handleParticleEvent", at = @At("TAIL"))
	private void skyglass$particle(net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
		dev.skyglass.mining.PowderChests.onParticle(packet);
		dev.skyglass.mining.HollowsSolvers.onParticle(packet);
	}

	@Inject(method = "handleSetTime", at = @At("HEAD"))
	private void skyglass$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
		StatsHud.onTimePacket(Minecraft.getInstance().isSameThread());
	}
}
