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

	/** The quick buttons and the cards beside a menu: drawn before the tooltip's own layer, so the tooltip covers them (1.55.3). */
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderStateWithTooltipAndSubtitles", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V"))
	private void skyglass$underTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		dev.skyglass.gui.UnderTooltip.fire((Screen) (Object) this, graphics, mouseX, mouseY, partialTick);
	}

	@WrapOperation(method = "extractRenderStateWithTooltipAndSubtitles",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void skyglass$background(Screen self, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
		if (!GlassContainers.enabled(self)) {
			original.call(self, graphics, mouseX, mouseY, partialTick);
			return;
		}
		GlassContainers.skipBlits = true;
		try {
			original.call(self, graphics, mouseX, mouseY, partialTick);
		} finally {
			GlassContainers.skipBlits = false;
		}
		GlassContainers.draw(self, graphics);
	}
}
