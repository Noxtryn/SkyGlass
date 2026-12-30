package dev.skyglass.mixin;

import dev.skyglass.gui.SmoothLetters;
import net.minecraft.client.gui.font.FontTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Drawn softly, a letter would take a little of its neighbour in the texture along: ours keep half a point away from it. */
@Mixin(FontTexture.class)
public abstract class FontTextureMixin {
	@ModifyConstant(method = "add", constant = @Constant(floatValue = 0.01f), require = 0)
	private float skyglass$inside(float edge) {
		return SmoothLetters.own ? 0.5f : edge;
	}
}
