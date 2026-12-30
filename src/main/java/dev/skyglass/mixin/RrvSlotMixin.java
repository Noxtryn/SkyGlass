package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.RecipeGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The item under the mouse in RRV's lists: the round light every menu of SkyGlass has ({@link RecipeGlass}) instead of a white square. */
@Pseudo
@Mixin(targets = "cc.cassian.rrv.common.overlay.ItemSlot", remap = false)
public abstract class RrvSlotMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), require = 0, remap = false)
	private void skyglass$light(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb, Operation<Void> original) {
		if (!RecipeGlass.light(g, x0, y0, x1, y1)) original.call(g, x0, y0, x1, y1, argb);
	}
}
