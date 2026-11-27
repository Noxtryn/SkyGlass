package dev.skyglass.mixin;

import dev.skyglass.overlay.OverlayManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips the vanilla chest background (drawn separately from the contents) while a glass overlay is active. */
@Mixin(ContainerScreen.class)
public abstract class ContainerScreenMixin {
	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void skyglass$hideBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (OverlayManager.hidesVanilla((Screen) (Object) this)) {
			ci.cancel();
		}
	}
}
