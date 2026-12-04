package dev.skyglass.mixin;

/* #mc26.3
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The hand's swing in Minecraft 26.3 (Visuals > Hand; in 26.2 this is in ItemInHandRendererMixin). 26.3 draws the hands from render
// states, so submitArmWithItem has one more argument in front: the swing is its sixth (index 6), not the fifth. The hand's place and
// size are not in 26.3 yet - the item is no longer drawn through one method that could be moved.
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonRendererMixin {
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), index = 6, argsOnly = true)
	private float skyglass$handSwing(float progress) {
		var cfg = GlassConfig.get();
		return cfg.visualHandEnabled ? progress * Math.clamp(cfg.visualHandSwing, 0f, 1f) : progress;
	}
}
#end */
