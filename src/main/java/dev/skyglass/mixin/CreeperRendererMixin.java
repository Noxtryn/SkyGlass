package dev.skyglass.mixin;

import dev.skyglass.combat.GhostLook;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The ghosts of the Mist with a look of their own (see {@link GhostLook}): a ghost's render state is marked (and its charge shell then
 * drawn by mixin/EnergySwirlLayerMixin), and it is drawn a bit bigger. Optional injections - should a game update rename them, ghosts
 * simply look as Hypixel shows them.
 */
@Mixin(CreeperRenderer.class)
public abstract class CreeperRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/Creeper;Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;F)V",
			at = @At("TAIL"), require = 0)
	private void skyglass$ghost(Creeper creeper, CreeperRenderState state, float partialTick, CallbackInfo ci) {
		GhostLook.extract(creeper, state);
	}

	/** A ghost drawn in full is a bit bigger (1.56.18, asked for) - grown from its feet. */
	@Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			at = @At("TAIL"), require = 0)
	private void skyglass$ghostSize(CreeperRenderState state, com.mojang.blaze3d.vertex.PoseStack pose, CallbackInfo ci) {
		float s = GhostLook.size(state);
		if (s != 1f) pose.scale(s, s, s);
	}
}
