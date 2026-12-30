package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.RecipeGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** How far one has turned the pages of RRV's item list: a slim line in the accent ({@link RecipeGlass}) instead of a white bar. */
@Pseudo
@Mixin(targets = "cc.cassian.rrv.common.overlay.itemlist.AbstractRrvItemListOverlay", remap = false)
public abstract class RrvPagesMixin {
	@WrapOperation(method = "drawProgressBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), require = 0, remap = false)
	private void skyglass$pages(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb, Operation<Void> original) {
		if (!RecipeGlass.progress(g, x0, y0, x1, y1, argb >>> 24 < 128)) original.call(g, x0, y0, x1, y1, argb);
	}
}
