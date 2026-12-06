package dev.skyglass.mixin;

import dev.skyglass.gui.Letters;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** While SkyGlass draws in its Glassy theme, the game's default font is SkyGlass's own ({@link Letters}) - for measuring and for drawing. */
@Mixin(Font.class)
public abstract class FontMixin {
	@ModifyVariable(method = "getGlyphSource", at = @At("HEAD"), argsOnly = true)
	private FontDescription skyglass$letters(FontDescription asked) {
		return Letters.of(asked);
	}
}
