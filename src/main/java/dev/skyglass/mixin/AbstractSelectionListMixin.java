package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lists (options, worlds, servers, key binds, ...) in the glass look: a card around the rows, an accent card for the selected row. */
@Mixin(AbstractSelectionList.class)
public abstract class AbstractSelectionListMixin {
	@Shadow
	public abstract int getRowLeft();

	@Shadow
	public abstract int getRowRight();

	@Shadow
	protected abstract int scrollBarX();

	@Inject(method = "extractListBackground", at = @At("HEAD"), cancellable = true)
	private void skyglass$body(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!GlassUi.on() || !GlassConfig.get().uiGlassLists) return;
		AbstractSelectionList<?> self = (AbstractSelectionList<?>) (Object) this;
		GlassUi.listBody(graphics, self.getX(), self.getY(), self.getWidth(), self.getHeight(), getRowLeft(), getRowRight(), scrollBarX());
		ci.cancel();
	}

	/** The card has its own rim: the lines above and below the list are not needed. */
	@Inject(method = "extractListSeparators", at = @At("HEAD"), cancellable = true)
	private void skyglass$lines(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (GlassUi.on() && GlassConfig.get().uiGlassLists) ci.cancel();
	}

	/**
	 * The selected row: vanilla fills a frame (white when focused, grey otherwise) and then a black box inside it. The first fill becomes
	 * the accent card, the black one is left out.
	 */
	@WrapOperation(method = "extractSelection", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void skyglass$selection(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!GlassUi.on() || !GlassConfig.get().uiGlassLists) {
			original.call(graphics, x0, y0, x1, y1, color);
			return;
		}
		if (color != 0xFF000000) GlassUi.selection(graphics, x0, y0, x1 - x0, y1 - y0, color == -1);
	}
}
