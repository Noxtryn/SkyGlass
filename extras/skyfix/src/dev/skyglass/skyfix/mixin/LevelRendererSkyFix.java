package dev.skyglass.skyfix.mixin;

import dev.skyglass.skyfix.SkyFix;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererSkyFix {
	@Shadow @Final private LevelRenderState levelRenderState;

	/**
	 * 1.0.1: also right before the sky is drawn - the lambda of the sky pass, where Skyboxify reads its data.
	 * 1.0.0 only filled it in while the pass was built, which did not stop the crash (22.12.2026 10:03).
	 * No arguments taken: the sky pass's buffer type moved package between 26.2 and 26.3.
	 */
	@Inject(method = {"addSkyPass", "lambda$addSkyPass$0"}, at = @At("HEAD"), require = 0)
	private void skyglassSkyFix$ensureSkyboxData(CallbackInfo ci) {
		SkyFix.ensure(levelRenderState.skyRenderState);
	}
}
