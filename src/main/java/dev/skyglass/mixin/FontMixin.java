package dev.skyglass.mixin;

import dev.skyglass.gui.Letters;
import dev.skyglass.roles.DisplayName;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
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

	@ModifyVariable(method = {
			"prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
			"width(Ljava/lang/String;)I"
	}, at = @At("HEAD"), argsOnly = true)
	private String skyglass$nameString(String text) {
		return DisplayName.show(text);
	}

	@ModifyVariable(method = {
			"prepare8xTextOutline(Lnet/minecraft/util/FormattedCharSequence;FFI)Lnet/minecraft/client/gui/Font$PreparedText;",
			"prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
			"width(Lnet/minecraft/util/FormattedCharSequence;)I"
	}, at = @At("HEAD"), argsOnly = true)
	private FormattedCharSequence skyglass$nameFormattedCharSequence(FormattedCharSequence text) {
		return DisplayName.show(text);
	}

	@ModifyVariable(method = {
			"width(Lnet/minecraft/network/chat/FormattedText;)I",
			"substrByWidth(Lnet/minecraft/network/chat/FormattedText;I)Lnet/minecraft/network/chat/FormattedText;",
			"wordWrapHeight(Lnet/minecraft/network/chat/FormattedText;I)I",
			"split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;",
			"splitIgnoringLanguage(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"
	}, at = @At("HEAD"), argsOnly = true)
	private FormattedText skyglass$nameFormattedText(FormattedText text) {
		return DisplayName.show(text);
	}
}
