package dev.skyglass.mixin;

import dev.skyglass.gui.QuadBatch;
import java.util.ArrayList;
import java.util.List;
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
}
