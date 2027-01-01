package dev.skyglass.mixin;

import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
/* #mc26.4
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.skyglass.world.ClearSky;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
#end */

/** From 26.4 on the sky has a pass and a target of its own, so {@link dev.skyglass.world.ClearSky} is drawn into that one; before, see {@link ClearSkyMixin}. */
@Mixin(value = SkyRenderer.class, priority = 500)
public abstract class ClearSkyRendererMixin {
	/* #mc26.4
	@Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
	private void skyglass$everywhere(net.minecraft.client.multiplayer.ClientLevel level, float partialTick, net.minecraft.client.Camera camera, SkyRenderState state, CallbackInfo ci) {
		if (ClearSky.on()) state.skybox = DimensionType.Skybox.OVERWORLD;
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
	private void skyglass$clearSky(SkyRenderState state, RenderPass pass, Vector4f fog, CallbackInfo ci) {
		if (!ClearSky.on()) return;
		ci.cancel();
		ClearSky.draw(pass);
	}
	#end */
}
