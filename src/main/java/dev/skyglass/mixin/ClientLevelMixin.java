package dev.skyglass.mixin;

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

	/** What the server says a block is now (its block updates do not go through the method above). */
	@Inject(method = "setServerVerifiedBlockState", at = @At("TAIL"))
	private void skyglass$serverBlock(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
		changed(pos, state);
	}

	/** The crumbs a broken block throws (yours and everyone else's): left out when chosen - fewer particles, more frames. */
	@Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
	private void skyglass$noBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
		if (dev.skyglass.config.GlassConfig.get().hideBreakParticles) ci.cancel();
	}

	private static void changed(BlockPos pos, BlockState state) {
		try {
			dev.skyglass.mining.BlockEsp.changed(pos, state);
		} catch (RuntimeException ignored) {
			// a highlight must never break a block update
		}
	}
}
