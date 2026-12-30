package dev.skyglass.mixin;

import dev.skyglass.gui.ItemPictures;
import dev.skyglass.gui.QuadBatch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin implements QuadBatch.Frame {
	@Unique private final List<QuadBatch> skyglass$batches = new ArrayList<>();

	@Override
	public void skyglass$retain(QuadBatch batch) {
		skyglass$batches.add(batch);
	}

	@Inject(method = "reset", at = @At("RETURN"))
	private void skyglass$releaseBatches(CallbackInfo ci) {
		for (int i = 0; i < skyglass$batches.size(); i++) skyglass$batches.get(i).recycle();
		skyglass$batches.clear();
	}

	/** What the game makes of an item, and whether anything else is drawn along with it (gui/ItemPictures). */
	@Inject(method = "addItem", at = @At("HEAD"))
	private void skyglass$item(GuiItemRenderState item, CallbackInfo ci) {
		ItemPictures.added(item);
	}

	@Inject(method = {"addText", "addGuiElement", "addPicturesInPictureState", "addBlitToCurrentLayer", "addGlyphToCurrentLayer", "nextStratum"}, at = @At("HEAD"))
	private void skyglass$other(CallbackInfo ci) {
		ItemPictures.other();
	}
}
