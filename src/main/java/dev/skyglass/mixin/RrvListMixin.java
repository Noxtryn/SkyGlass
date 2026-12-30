package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.RecipeGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** RRV's item list and its bookmarks lie on a plain dark rectangle: on a glass card instead ({@link RecipeGlass}). By name: without RRV nothing happens here. */
@Pseudo
@Mixin(targets = {"cc.cassian.rrv.common.overlay.itemlist.view.ItemViewOverlay", "cc.cassian.rrv.common.overlay.itemlist.panel.SidePanelOverlay"}, remap = false)
public abstract class RrvListMixin {
	@WrapOperation(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), require = 0, remap = false)
	private void skyglass$ground(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb, Operation<Void> original) {
		if (!RecipeGlass.ground(g, x0, y0, x1, y1)) original.call(g, x0, y0, x1, y1, argb);
	}
}
