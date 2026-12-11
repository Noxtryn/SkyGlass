package dev.skyglass.mixin;

import dev.skyglass.gui.GlassUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The selected tab of a menu: vanilla repaints the menu background inside it; the glass tab (see {@link GlassUi}) is its own shape. */
@Mixin(targets = "net.minecraft.client.gui.components.tabs.MenuTabBar$MenuTabButton")
public abstract class MenuTabButtonMixin {
	@Inject(method = "renderMenuBackground", at = @At("HEAD"), cancellable = true) // #mc<26.4
	//#mc26.4 @Inject(method = "extractMenuBackground", at = @At("HEAD"), cancellable = true)
	private void skyglass$noPatch(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, CallbackInfo ci) {
		if (GlassUi.on()) ci.cancel();
	}
}
