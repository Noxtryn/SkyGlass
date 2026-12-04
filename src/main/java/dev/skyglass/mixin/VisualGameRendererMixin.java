package dev.skyglass.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import dev.skyglass.gui.VisualShader;
import net.minecraft.client.DeltaTracker; // #mc26.2
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
//#mc26.3 import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class VisualGameRendererMixin {
	@Shadow @Final private CrossFrameResourcePool resourcePool;
	//#mc26.3 @Shadow @Final private GameRenderState gameRenderState;

	@Inject(method = "render", at = @At("HEAD"))
	private void skyglass$prepareVisuals(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) { // #mc26.2
		VisualShader.beginFrame(Minecraft.getInstance(), renderLevel); // #mc26.2
	//#mc26.3 private void skyglass$prepareVisuals(CallbackInfo ci) {
		//#mc26.3 VisualShader.beginFrame(Minecraft.getInstance(), gameRenderState.shouldRenderLevel);
	}

	// GameRenderer composites the outline buffer and extracts the GUI after renderLevel returns.
	@Inject(method = "renderLevel", at = @At("TAIL"))
	private void skyglass$worldVisuals(DeltaTracker delta, CallbackInfo ci) { // #mc26.2
	//#mc26.3 private void skyglass$worldVisuals(CallbackInfo ci) {
		VisualShader.render((GameRenderer) (Object) this, resourcePool);
	}
}
