package dev.skyglass.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import dev.skyglass.world.ClearSky;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The sky step with {@link ClearSky}: it takes the whole step, before anybody else can add a sky to it - also where the game draws none
 * (the Nether's and the End's islands). Early on purpose (priority): mods for pack skies hook the same step.
 */
@Mixin(value = LevelRenderer.class, priority = 500)
public abstract class ClearSkyMixin {
	// #mc<26.4
	@Shadow @Final private LevelTargetBundle targets;

	@Inject(method = "addSkyPass", at = @At("HEAD"), cancellable = true, require = 0)
	private void skyglass$clearSky(FrameGraphBuilder graph, CameraRenderState camera, GpuBufferSlice fog, CallbackInfo ci) {
		if (!ClearSky.on()) return;
		ci.cancel();
		if (camera.fogType == FogType.POWDER_SNOW || camera.fogType == FogType.LAVA || camera.entityRenderState.doesMobEffectBlockSky) return;
		var pass = graph.addPass("sky");
		targets.main = pass.readsAndWrites(targets.main);
		pass.executes(ClearSky::draw);
	}
	// #end
}
