package dev.skyglass.mixin;
import dev.skyglass.Addons;
import dev.skyglass.combat.WhipBeam;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.desert.GlowingMushrooms;
import dev.skyglass.events.DianaScan;
import dev.skyglass.events.DianaSolver;
import dev.skyglass.events.RiftFinds;
import dev.skyglass.fishing.Geysers;
import dev.skyglass.mining.EnderNodes;
import dev.skyglass.mining.HollowsSolvers;
import dev.skyglass.mining.PowderChests;
import dev.skyglass.mining.PrecisionSpot;
import dev.skyglass.teleport.SmoothTeleport;
import dev.skyglass.util.Pk;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundDebugSamplePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.util.debugchart.RemoteDebugSampleType;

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

	/**
	 * Particles left out, on the game's thread before they are made: geyser smoke (its square shows where it is) and your whip's lash (a
	 * beam takes its place, combat/WhipBeam).
	 */
	@Inject(method = "handleParticleEvent", at = @At("HEAD"), cancellable = true)
	private void skyglass$particleHide(net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
		if (Minecraft.getInstance().isSameThread() && (dev.skyglass.fishing.Geysers.onParticle(packet) || dev.skyglass.combat.WhipBeam.onParticle(packet))) ci.cancel();
	}

	@Inject(method = "handleParticleEvent", at = @At("TAIL"))
	private void skyglass$particle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
		if (DebugLog.on) {
			DebugLog.particle(Pk.particle(packet), Pk.count(packet));
		}

		PowderChests.onParticle(packet);
		DianaSolver.onParticle(packet);
		DianaScan.onParticle(packet);
		HollowsSolvers.onParticle(packet);
		PrecisionSpot.onParticle(packet);
		EnderNodes.onParticle(packet);
		RiftFinds.onParticle(packet);
		GlowingMushrooms.onParticle(packet);
	}

	/** 3.2: sounds as the server sends them - for Diana's recorder (the spade's tone tells how far the burrow is). */
	@Inject(method = "handleSoundEvent", at = @At("TAIL"))
	private void skyglass$sound(net.minecraft.network.protocol.game.ClientboundSoundPacket packet, CallbackInfo ci) {
		dev.skyglass.events.DianaScan.onSound(packet);
	}

	/** 1.56.11: the answer to SkyGlass's own ping request (network thread, at arrival) - the real round trip to the server. */
	@Inject(method = "handlePongResponse", at = @At("HEAD"))
	private void skyglass$pong(net.minecraft.network.protocol.ping.ClientboundPongResponsePacket packet, CallbackInfo ci) {
		StatsHud.onPong(packet.time());
	}

	/** 1.56.11: the server's own tick times (only sent to operators) - its real TPS. */
	@Inject(method = "handleDebugSample", at = @At("HEAD"))
	private void skyglass$tickSample(net.minecraft.network.protocol.game.ClientboundDebugSamplePacket packet, CallbackInfo ci) {
		if (packet.debugSampleType() == net.minecraft.util.debugchart.RemoteDebugSampleType.TICK_TIME) StatsHud.onTickSample(packet.sample());
	}

	/** 1.57.1: a block's crack from the server (on the game's thread - the first call on the network thread hands over before TAIL). */
	@Inject(method = "handleBlockDestruction", at = @At("TAIL"))
	private void skyglass$crack(net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket packet, CallbackInfo ci) {
		dev.skyglass.mining.BreakTimer.crack(packet.getPos(), packet.getProgress());
		dev.skyglass.Addons.crack(packet.getPos(), packet.getProgress());
	}

	/** 26.12.2026: what a dungeon boss says, at the moment it arrives (only read). */
	@Inject(method = "handleSystemChat", at = @At("HEAD"))
	private void skyglass$said(net.minecraft.network.protocol.game.ClientboundSystemChatPacket packet, CallbackInfo ci) {
		dev.skyglass.dungeon.BossFights.said(packet, Minecraft.getInstance().isSameThread());
	}

	@Inject(method = "handleSetTime", at = @At("HEAD"))
	private void skyglass$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
		StatsHud.onTimePacket(Minecraft.getInstance().isSameThread());
		dev.skyglass.dungeon.BossFights.timed(Minecraft.getInstance().isSameThread());
	}
}
