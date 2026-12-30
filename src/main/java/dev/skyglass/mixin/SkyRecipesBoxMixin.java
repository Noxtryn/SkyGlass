package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.RecipeGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The box SkyRecipes's calculator opens at the search field (its result and its help): glass instead of a grey frame ({@link RecipeGlass}). By name: without SkyRecipes nothing happens here. */
@Pseudo
@Mixin(targets = "com.github.kdgaming0.skyrecipes.client.gui.CalculatorPanelRenderer", remap = false)
public abstract class SkyRecipesBoxMixin {
	@WrapOperation(method = "renderPanel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), require = 0, remap = false)
	private static void skyglass$ground(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb, Operation<Void> original) {
		if (!RecipeGlass.box(g, x0, y0, x1, y1)) original.call(g, x0, y0, x1, y1, argb);
	}

	@WrapOperation(method = "renderPanel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;outline(IIIII)V"), require = 0, remap = false)
	private static void skyglass$frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int argb, Operation<Void> original) {
		if (!RecipeGlass.on()) original.call(g, x, y, w, h, argb);
	}
}
