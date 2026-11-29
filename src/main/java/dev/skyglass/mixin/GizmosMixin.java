package dev.skyglass.mixin;

import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.Gizmos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The debug recording ({@code /sg debug start}): every box, line and text of the ESPs is a gizmo and all of them are added through this
 * one method - so the recording knows which feature really drew something in a frame (see LevelRendererMixin). Off: one check.
 */
@Mixin(Gizmos.class)
public abstract class GizmosMixin {
	@Inject(method = "addGizmo", at = @At("HEAD"))
	private static void skyglass$debugGizmo(Gizmo gizmo, CallbackInfoReturnable<GizmoProperties> cir) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.gizmo();
	}
}
