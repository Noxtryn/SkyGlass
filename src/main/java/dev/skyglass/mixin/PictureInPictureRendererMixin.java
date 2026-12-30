package dev.skyglass.mixin;

import dev.skyglass.sets.PlayerFigure;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A figure in a menu has a picture of its own, and the game paints it anew in every frame. One of SkyGlass's figures that is the very same as in the picture there is
 * ({@link PlayerFigure.Kept}, 26.12.2026) does not have to be painted: the game asks for exactly that itself, only for figures it always says no.
 */
@Mixin(PictureInPictureRenderer.class)
abstract class PictureInPictureRendererMixin {
	/** What is on the picture. */
	@Unique
	private PictureInPictureRenderState skyglass$painted;

	@Inject(method = "prepare(Lnet/minecraft/client/renderer/state/gui/pip/PictureInPictureRenderState;Lnet/minecraft/client/renderer/state/gui/GuiRenderState;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;I)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/pip/PictureInPictureRenderer;prepareTexturesAndProjection(ZII)V"))
	private void skyglass$painting(PictureInPictureRenderState state, GuiRenderState gui, FeatureRenderDispatcher features, int scale, CallbackInfo ci) {
		skyglass$painted = state;
	}

	@Inject(method = "textureIsReadyToBlit", at = @At("HEAD"), cancellable = true)
	private void skyglass$still(PictureInPictureRenderState state, CallbackInfoReturnable<Boolean> ci) {
		if (state instanceof GuiEntityRenderState now && skyglass$painted instanceof GuiEntityRenderState was && PlayerFigure.same(was, now)) ci.setReturnValue(true);
	}
}
