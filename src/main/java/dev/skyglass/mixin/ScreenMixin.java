package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.GlassContainers;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draws the glass card of the inventory and the menus in place of vanilla's panel texture (see {@link GlassContainers}). */
@Mixin(Screen.class)
public abstract class ScreenMixin {
	/** No blur behind the menus while you are in a world (the pause menu, options ...): the game stays sharp behind the glass. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractBlurredBackground", at = @At("HEAD"), cancellable = true)
	private void skyglass$noBlur(GuiGraphicsExtractor graphics, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.level != null && dev.skyglass.config.GlassConfig.get().noMenuBlurInGame) ci.cancel();
	}

	/** The light mode holds while a screen draws itself, not for the tooltip over it (gui/Tone). */
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
	private void skyglass$tone(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		dev.skyglass.gui.Tone.begin((Screen) (Object) this);
		dev.skyglass.gui.RecipeGlass.begin((Screen) (Object) this);
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderStateWithTooltipAndSubtitles",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V")) // #mc<26.4
			//#mc26.4 at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
	private void skyglass$toneOver(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		dev.skyglass.gui.Tone.end();
		dev.skyglass.gui.RecipeGlass.end();
	}

	/** The quick buttons and the cards beside a menu: drawn before the tooltip's own layer, so the tooltip covers them (1.55.3). */
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderStateWithTooltipAndSubtitles", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V")) // #mc<26.4
			//#mc26.4 at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
	private void skyglass$underTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, // #mc<26.4
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) { // #mc<26.4
		dev.skyglass.gui.UnderTooltip.fire((Screen) (Object) this, graphics, mouseX, mouseY, partialTick); // #mc<26.4
	//#mc26.4 private void skyglass$underTooltip(GuiGraphicsExtractor graphics, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		//#mc26.4 dev.skyglass.gui.UnderTooltip.fire((Screen) (Object) this, graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
	}

	/** A window of SkyGlass grows into its place when it opens; what is behind it stands still (ui/Flow). */
	@WrapOperation(method = "extractRenderStateWithTooltipAndSubtitles",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V")) // #mc<26.4
	private void skyglass$rise(Screen self, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) { // #mc<26.4
			//#mc26.4 at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	//#mc26.4 private void skyglass$rise(Screen self, GuiGraphicsExtractor graphics, Operation<Void> original) {
		boolean begun = dev.skyglass.ui.Flow.begin(graphics, self);
		original.call(self, graphics, mouseX, mouseY, partialTick); // #mc<26.4
		//#mc26.4 original.call(self, graphics);
		dev.skyglass.ui.Flow.end(graphics, begun);
	}

	@WrapOperation(method = "extractRenderStateWithTooltipAndSubtitles",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V")) // #mc<26.4
	private void skyglass$background(Screen self, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) { // #mc<26.4
			//#mc26.4 at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	//#mc26.4 private void skyglass$background(Screen self, GuiGraphicsExtractor graphics, Operation<Void> original) {
		if (!GlassContainers.enabled(self)) {
			original.call(self, graphics, mouseX, mouseY, partialTick); // #mc<26.4
			//#mc26.4 original.call(self, graphics);
			return;
		}
		GlassContainers.skipBlits = true;
		try {
			original.call(self, graphics, mouseX, mouseY, partialTick); // #mc<26.4
			//#mc26.4 original.call(self, graphics);
		} finally {
			GlassContainers.skipBlits = false;
		}
		GlassContainers.draw(self, graphics);
	}
}
