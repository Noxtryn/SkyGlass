package dev.skyglass.mixin;

import dev.skyglass.fishing.HookFix;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The bobber stays a bobber (see {@link HookFix}): when the server says it is hooked into a companion entity that came with the cast,
 * the client does not glue it there - it keeps flying with its own physics. Client side only; optional, like every SkyGlass mixin.
 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
	@Shadow
	private Entity hookedIn;

	@Inject(method = "onSyncedDataUpdated", at = @At("TAIL"), require = 0)
	private void skyglass$smoothBobber(EntityDataAccessor<?> key, CallbackInfo ci) {
		FishingHook self = (FishingHook) (Object) this;
		if (hookedIn == null || !self.level().isClientSide()) return;
		try {
			if (HookFix.ignore(self, hookedIn)) hookedIn = null;
		} catch (RuntimeException dbgEx) {
			dev.skyglass.debug.DebugLog.error("mixin.FishingHookMixin:28", dbgEx);
			// the bobber must never break because of this
		}
	}
}
