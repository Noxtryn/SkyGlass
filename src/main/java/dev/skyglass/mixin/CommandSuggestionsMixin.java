package dev.skyglass.mixin;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tab suggestions keep their order otherwise, but friends come first (/p, /msg ...). */
@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {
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
}
