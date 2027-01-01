package dev.skyglass.mixin;

import dev.skyglass.world.ClearSky;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** With SkyGlass's own sky the far land melts into its foot (see {@link ClearSky}). Not required: without it only the colour differs. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"), require = 0)
	private void skyglass$clearSky(CallbackInfoReturnable<FogData> cir) {
		FogData fog = cir.getReturnValue();
		if (fog != null && fog.color != null) ClearSky.fog(fog.color);
	}
}
