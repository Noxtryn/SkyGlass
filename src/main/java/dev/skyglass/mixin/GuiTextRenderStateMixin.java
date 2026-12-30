package dev.skyglass.mixin;

import dev.skyglass.gui.Tone;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light mode's words (gui/Tone): every text of a screen comes through here, whoever writes it. Ink on a light ground has no shadow. */
@Mixin(GuiTextRenderState.class)
public abstract class GuiTextRenderStateMixin {
	@Shadow @Final @Mutable private FormattedCharSequence text;
	@Shadow @Final @Mutable private int color;
	@Shadow @Final @Mutable private boolean dropShadow;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void skyglass$ink(CallbackInfo ci) {
		if (dev.skyglass.gui.RecipeGlass.here()) { // 26.12.2026: RRV's window is dark now
			text = dev.skyglass.gui.RecipeGlass.words(text);
			color = dev.skyglass.gui.RecipeGlass.words(color);
			return;
		}
		if (!Tone.light()) return;
		text = Tone.words(text);
		color = Tone.words(color);
		dropShadow = false;
	}
}
