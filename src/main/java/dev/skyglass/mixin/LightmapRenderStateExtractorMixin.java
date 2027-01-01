package dev.skyglass.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fullbright (General > See more, or its key): the lightmap is worked out as with Night Vision at full strength and without the
 * Darkness effect - night, caves and the Safari's dark corners are bright. Only on your screen; nothing is sent. Not required: should a
 * Minecraft update move this, the game still starts (it is just not bright).
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin {
	/** Under SkyGlass's own sky it is noon at every hour; what the sky does not reach stays as dark as it is. */
	@Inject(method = "extract", at = @At("TAIL"), require = 0)
	private void skyglass$clearSky(LightmapRenderState state, float partialTick, CallbackInfo ci) {
		if (dev.skyglass.world.ClearSky.on()) {
			state.skyFactor = 1f;
			state.skyLightColor = LightmapRenderStateExtractor.WHITE;
		}
		dev.skyglass.world.Mood.light(state);
	}

	@Inject(method = "extract", at = @At("TAIL"), require = 0)
	private void skyglass$fullbright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
		if (!dev.skyglass.config.GlassConfig.get().fullbright) return;
		// 5.2: as strong as asked for (100: Night Vision at full strength)
		state.nightVisionEffectIntensity = Math.max(0.1f, Math.min(1f, dev.skyglass.config.GlassConfig.get().fullbrightStrength / 100f));
		state.nightVisionColor = LightmapRenderStateExtractor.WHITE;
		state.darknessEffectScale = 0f;
	}
}
