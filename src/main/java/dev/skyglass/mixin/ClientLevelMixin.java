package dev.skyglass.mixin;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.desert.GlowingMushrooms;
import dev.skyglass.events.RiftFinds;
import dev.skyglass.foraging.Foraging;
import dev.skyglass.mining.BlockEsp;
import dev.skyglass.mining.BreakTimer;
import dev.skyglass.mining.CommissionPace;
import dev.skyglass.mining.EnderNodes;
import dev.skyglass.mining.Flowstate;
import dev.skyglass.mining.OreEsp;
import dev.skyglass.mining.PickaxeAbility;
import dev.skyglass.mining.PowderChests;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block the client changes (your own mining at once, and what the server sends): block highlights drop it in the same frame. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	/** Your own change, before the server confirms it (a block you mined). */
	@Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("RETURN"))
	private void skyglass$blockChanged(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) changed(pos, state);
	}

	/** A log that only turns while you break a tree (Foraging > Plain tree breaking): the turn is left out, the log simply breaks. */
	@Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"), cancellable = true, require = 0)
	private void skyglass$plainLog(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
		try {
			if (dev.skyglass.foraging.Foraging.keepLog(((ClientLevel) (Object) this).getBlockState(pos), state)) ci.cancel();
		} catch (RuntimeException dbgEx) {
			dev.skyglass.debug.DebugLog.error("mixin.ClientLevelMixin:26", dbgEx);
			// a block update must never fail because of this
		}
	}

	/** What the server says a block is now (its block updates do not go through the method above). */
	@Inject(method = "setServerVerifiedBlockState", at = @At("TAIL"))
	private void skyglass$serverBlock(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
		changed(pos, state);
	}

	/** The crumbs a broken block throws (yours and everyone else's): left out when chosen - fewer particles, more frames. */
	@Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
	private void skyglass$noBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
		if (dev.skyglass.config.GlassConfig.get().hideBreakParticles) ci.cancel();
		try {
			dev.skyglass.sound.Tones.gemstone(pos, state);
		} catch (RuntimeException e) {
			DebugLog.error("mixin.ClientLevelMixin:gemstone", e);
		}
	}

	/** The sky's flicker when lightning strikes (Moonglade's storms): left out when chosen. */
	@Inject(method = "setSkyFlashTime", at = @At("HEAD"), cancellable = true)
	private void skyglass$noSkyFlash(int time, CallbackInfo ci) {
		if (dev.skyglass.config.GlassConfig.get().hideLightning) ci.cancel();
	}

	private static void changed(BlockPos pos, BlockState state) {
		try {
			dev.skyglass.sound.Tones.replaced(pos, state);
		} catch (RuntimeException e) {
			DebugLog.error("mixin.ClientLevelMixin:gemstoneUpdate", e);
		}
		try {
			BlockEsp.changed(pos, state);
			OreEsp.changed(pos, state);
			BreakTimer.changed(pos, state);
			dev.skyglass.mining.GemFocus.changed(pos, state);
			Flowstate.changed(pos, state);
			PickaxeAbility.changed(pos);
			CommissionPace.changed(pos, state);
			PowderChests.changed(pos, state);
			EnderNodes.changed(pos, state);
			RiftFinds.changed(pos);
			// #full
			if (dev.skyglass.world.Soft.on()) dev.skyglass.rift.RiftMarks.changed(pos, state);
			dev.skyglass.map.MiniMap.changed(pos);
			// #end
			GlowingMushrooms.changed(pos, state);
		} catch (RuntimeException var3) {
			DebugLog.error("mixin.ClientLevelMixin:54", var3);
		}
	}
}
