package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.suggestion.Suggestion;
import dev.skyglass.chat.SuggestStyle;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Tab suggestion list of the chat as glass (see {@link SuggestStyle}): the panel first, Minecraft's fills dropped, its rows restyled. */
@Mixin(targets = "net.minecraft.client.gui.components.CommandSuggestions$SuggestionsList")
public abstract class CommandSuggestionsListMixin {
	@Shadow
	@Final
	private Rect2i rect;
	@Shadow
	@Final
	private String originalContents;
	@Shadow
	@Final
	private List<Suggestion> suggestionList;
	@Shadow
	private int offset;
	@Shadow
	private int current;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void skyglass$panel(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) { // #mc<26.4
	//#mc26.4 private void skyglass$panel(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!SuggestStyle.on || suggestionList.isEmpty()) return;
		SuggestStyle.place(rect);
		int visible = Math.max(1, rect.getHeight() / SuggestStyle.ROW);
		int start = Math.min(suggestionList.get(0).getRange().getStart(), originalContents.length());
		SuggestStyle.list(g, this, rect.getX(), rect.getY(), rect.getWidth() + 3, rect.getHeight(), offset, current, suggestionList.size(), visible,
				originalContents.substring(start));
	}

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void skyglass$noFill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!SuggestStyle.on) original.call(g, x0, y0, x1, y1, color);
	}

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
	private void skyglass$row(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, Operation<Void> original) {
		if (SuggestStyle.on) SuggestStyle.row(g, font, text, x, y, color);
		else original.call(g, font, text, x, y, color);
	}
}
