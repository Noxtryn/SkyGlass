package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.gui.SmoothLetters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** With Iris in the game a letter of a smooth font is a coloured picture ({@link SmoothLetters}): what it says about itself, and what it puts into the texture. */
@Mixin(targets = "com.mojang.blaze3d.font.TrueTypeGlyphProvider$Glyph$1")
public abstract class SmoothGlyphMixin {
	@ModifyReturnValue(method = "isColored", at = @At("RETURN"))
	private boolean skyglass$kind(boolean coloured) {
		return coloured || SmoothLetters.COLOURED;
	}

	@ModifyExpressionValue(method = "upload", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/NativeImage;copyFromFont(Lorg/lwjgl/util/freetype/FT_Face;I)Z"))
	private boolean skyglass$picture(boolean drawn, @Local LocalRef<NativeImage> image) {
		if (drawn && SmoothLetters.COLOURED) image.set(SmoothLetters.coloured(image.get()));
		return drawn;
	}
}
