package dev.skyglass.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The flames in front of you while you burn: left out when chosen (SkyBlock sets you on fire often, and they hide half the screen). */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	@Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
	private static void skyglass$noFire(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		if (GlassConfig.get().hideFire) ci.cancel();
	}

	@Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
	private static void skyglass$noSuffocate(TextureAtlasSprite sprite, PoseStack pose, SubmitNodeCollector collector, int color, CallbackInfo ci) {
		if (GlassConfig.get().noSuffocate) {
			ci.cancel();
		}
	}
}
