package dev.skyglass.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyglass.world.HubMap;
import dev.skyglass.world.HubMapPiece;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.MapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Your own picture on the Hub's map (see {@link HubMap}) - drawn where every map is drawn, so it does not matter which mod draws the frames. Before other
 * mods' changes here (they may keep maps in one big texture, which our picture is not part of). Optional: without it the map stays Hypixel's.
 */
@Mixin(value = MapRenderer.class, priority = 1500)
public abstract class MapRendererMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0) // #mc<26.4
	//#mc26.4 @Inject(method = "submit", at = @At("HEAD"), cancellable = true, require = 0)
	private void skyglass$hubMap(MapRenderState state, PoseStack pose, SubmitNodeCollector out, boolean inFrame, int light, CallbackInfo ci) {
		if (inFrame && HubMap.draw(((HubMapPiece) state).skyglass$piece(), pose, out, light)) ci.cancel();
	}
}
