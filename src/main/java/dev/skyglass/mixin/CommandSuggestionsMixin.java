package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tab suggestions keep their order otherwise, but friends come first (/p, /msg ...). On the chat screen with the glass chat on, the usage
 * lines are one glass panel (the list itself: {@link CommandSuggestionsListMixin}).
 */
@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {
	@Shadow
	@Final
	private Screen screen;
	@Shadow
	@Final
	private boolean anchorToBottom;
	@Shadow
	@Final
	private List<FormattedCharSequence> commandUsage;
	@Shadow
	private int commandUsagePosition;
	@Shadow
	private int commandUsageWidth;

	@Inject(method = "sortSuggestions", at = @At("RETURN"), cancellable = true)
	private void skyglass$friendsFirst(Suggestions suggestions, CallbackInfoReturnable<List<Suggestion>> cir) {
		if (dev.skyglass.chat.ChatSuggest.FIRST.isEmpty()) return;
		List<Suggestion> in = cir.getReturnValue();
		List<Suggestion> first = new ArrayList<>(), rest = new ArrayList<>();
		for (Suggestion s : in) (dev.skyglass.chat.ChatSuggest.FIRST.contains(s.getText()) ? first : rest).add(s);
		if (first.isEmpty()) return;
		first.addAll(rest);
		cir.setReturnValue(first);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void skyglass$styleOn(CallbackInfo ci) {
		dev.skyglass.chat.SuggestStyle.on = screen instanceof ChatScreen && dev.skyglass.chat.GlassChat.enabled();
	}

	@Inject(method = "extractUsage", at = @At("HEAD"))
	private void skyglass$usagePanel(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!dev.skyglass.chat.SuggestStyle.on || commandUsage.isEmpty()) return;
		int n = commandUsage.size();
		int top = anchorToBottom ? screen.height - 27 - 12 * (n - 1) : 72;
		int bottom = anchorToBottom ? screen.height - 27 + 12 : 72 + 12 * n;
		int x0 = commandUsagePosition - 1;
		int[] d = anchorToBottom ? dev.skyglass.chat.SuggestStyle.usageShift(x0, bottom) : new int[] {0, 0};
		// the lines move with their glass to the chat's margins; popped again at the end of extractUsage
		g.pose().pushMatrix();
		g.pose().translate(d[0], d[1]);
		dev.skyglass.chat.SuggestStyle.usage(g, x0, top, commandUsagePosition + commandUsageWidth + 1, bottom);
		usagePushed = true;
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean usagePushed;

	@Inject(method = "extractUsage", at = @At("RETURN"))
	private void skyglass$usageDone(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (usagePushed) g.pose().popMatrix();
		usagePushed = false;
	}

	@WrapOperation(method = "extractUsage", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void skyglass$usageFill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!dev.skyglass.chat.SuggestStyle.on) original.call(g, x0, y0, x1, y1, color);
	}
}
