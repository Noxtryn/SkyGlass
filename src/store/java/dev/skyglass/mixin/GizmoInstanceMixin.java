package dev.skyglass.mixin;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.SimpleGizmoCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Store edition: "always on top" is never taken - every box, line, text and marker in the world, of SkyGlass and of the tools inside
 * it, is hidden by walls like everything else. This one place makes sure nothing can be seen through blocks.
 */
@Mixin(SimpleGizmoCollector.GizmoInstance.class)
public abstract class GizmoInstanceMixin {
	private static final String STUB = "skyglass-store-stub";

	@Inject(method = "setAlwaysOnTop", at = @At("HEAD"), cancellable = true)
	private void skyglass$inSight(CallbackInfoReturnable<GizmoProperties> cir) {
		cir.setReturnValue((GizmoProperties) (Object) this);
	}
}
