package dev.skyglass.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyglass.combat.GhostLook;
import dev.skyglass.combat.GhostState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A ghost of the Mist is a charged creeper that Hypixel keeps invisible: all you see is the charge around it - a shell a little bigger
 * than the creeper. With a look chosen (see {@link GhostLook}) that shell is drawn solid in the look's colour and fully lit instead of
 * the swirl, so a ghost is one wide figure of one colour (1.56.19, asked for). Optional: should a game update rename it, ghosts simply
 * look as Hypixel shows them.
 */
@Mixin(EnergySwirlLayer.class)
public abstract class EnergySwirlLayerMixin {
	@Shadow
	protected abstract EntityModel<?> model();

	@Inject(method = "submit", at = @At("HEAD"), cancellable = true, require = 0)
	private void skyglass$ghostShell(PoseStack pose, SubmitNodeCollector collector, int light, EntityRenderState state, float yRot, float xRot,
			CallbackInfo ci) {
		if (!(state instanceof GhostState ghost) || ghost.skyglass$ghost() == 0) return;
		Identifier tex = GhostLook.shell(ghost.skyglass$ghost());
		if (tex == null) return;
		ci.cancel();
		@SuppressWarnings("unchecked")
		EntityModel<EntityRenderState> model = (EntityModel<EntityRenderState>) model();
		collector.order(1).submitModel(model, state, pose, RenderTypes.entityCutout(tex), 0xF000F0, OverlayTexture.NO_OVERLAY,
				GhostLook.tint(ghost.skyglass$ghost()), null, state.outlineColor, null); // #mc26.2
				//#mc26.3 GhostLook.tint(ghost.skyglass$ghost()), null, state.outlineColor);
	}
}
