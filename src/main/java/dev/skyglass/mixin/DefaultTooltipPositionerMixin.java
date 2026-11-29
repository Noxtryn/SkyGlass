package dev.skyglass.mixin;

import dev.skyglass.gui.TipScroll;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A tooltip taller than the screen starts at its top and follows the mouse wheel (see {@link TipScroll}). */
@Mixin(DefaultTooltipPositioner.class)
public abstract class DefaultTooltipPositionerMixin {
	@Inject(method = "positionTooltip(IIIIII)Lorg/joml/Vector2ic;", at = @At("RETURN"), cancellable = true)
	private void skyglass$scroll(int screenWidth, int screenHeight, int x, int y, int width, int height, CallbackInfoReturnable<Vector2ic> cir) {
		int top = TipScroll.place(screenHeight, height);
		if (top != TipScroll.VANILLA) cir.setReturnValue(new Vector2i(cir.getReturnValue().x(), top));
	}
}
