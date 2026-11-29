package dev.skyglass.mixin;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.SimpleGizmoCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Streamer mode (2.0, world/Soft): while the ESP features add their boxes, lines and texts of a frame, "always on top" is not taken -
 * they are drawn like everything else in the world, so a wall hides them. Every ESP sets it through this one method, so no feature has
 * to know about the mode.
 */
@Mixin(SimpleGizmoCollector.GizmoInstance.class)
public abstract class GizmoInstanceMixin {
	@Inject(method = "setAlwaysOnTop", at = @At("HEAD"), cancellable = true)
	private void skyglass$inSight(CallbackInfoReturnable<GizmoProperties> cir) {
		if (dev.skyglass.world.Soft.inSightScope) cir.setReturnValue((GizmoProperties) (Object) this);
	}
}
