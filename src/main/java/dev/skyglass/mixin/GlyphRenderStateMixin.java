package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.textures.FilterMode; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.textures.FilterMode;
import dev.skyglass.gui.SmoothLetters;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The letters of SkyGlass' own font with soft edges instead of steps ({@link SmoothLetters#soft}); every other font as the game draws it. */
@Mixin(GlyphRenderState.class)
public abstract class GlyphRenderStateMixin {
	@Shadow @Final private TextRenderable renderable;

	@ModifyExpressionValue(method = "textureSetup", require = 0, at = @At(value = "FIELD",
			target = "Lcom/mojang/blaze3d/textures/FilterMode;NEAREST:Lcom/mojang/blaze3d/textures/FilterMode;")) // #mc26.2
			//#mc26.3 target = "Lcom/mojang/renderpearl/api/textures/FilterMode;NEAREST:Lcom/mojang/renderpearl/api/textures/FilterMode;"))
	private FilterMode skyglass$soft(FilterMode sharp) {
		return SmoothLetters.soft(renderable.textureView()) ? FilterMode.LINEAR : sharp;
	}
}
