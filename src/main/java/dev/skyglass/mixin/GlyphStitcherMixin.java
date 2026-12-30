package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import dev.skyglass.gui.SmoothLetters;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The letters of SkyGlass' own font are remembered by their texture: those are drawn with soft edges ({@link SmoothLetters#soft}). */
@Mixin(GlyphStitcher.class)
public abstract class GlyphStitcherMixin {
	@Shadow @Final private Identifier texturePrefix;

	@WrapMethod(method = "stitch")
	private BakedSheetGlyph skyglass$own(GlyphInfo info, GlyphBitmap bitmap, Operation<BakedSheetGlyph> original) {
		if (!texturePrefix.getNamespace().equals("skyglass")) return original.call(info, bitmap);
		SmoothLetters.own = true;
		try {
			BakedSheetGlyph glyph = original.call(info, bitmap);
			SmoothLetters.remember(glyph);
			return glyph;
		} finally {
			SmoothLetters.own = false;
		}
	}
}
