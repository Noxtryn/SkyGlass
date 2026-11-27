package dev.skyglass.mixin;

import dev.skyglass.gui.MenuBackdrop;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Panorama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The picture behind the menus outside a world: SkyGlass's own backdrop (see {@link MenuBackdrop}) instead of the turning panorama. */
@Mixin(Panorama.class)
public abstract class PanoramaMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyglass$backdrop(GuiGraphicsExtractor graphics, int width, int height, CallbackInfo ci) {
		if (!MenuBackdrop.on()) return;
		MenuBackdrop.draw(graphics, width, height);
		ci.cancel();
	}
}
