package dev.skyglass.mixin;

import dev.skyglass.world.HubMap;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your own picture on the Hub's map (see {@link HubMap}): a frame's render state is told which piece of it it shows. Optional: without it the map stays Hypixel's. */
@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
			at = @At("TAIL"), require = 0)
	private void skyglass$hubMap(ItemFrame frame, ItemFrameRenderState state, float partialTick, CallbackInfo ci) {
		HubMap.mark(frame, state);
	}
}
