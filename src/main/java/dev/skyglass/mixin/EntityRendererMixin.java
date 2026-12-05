package dev.skyglass.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The name above a player's head (3.4): a SkyGlass user gets the diamond of their role before the name, and the name its look
 * (roles/Badges). Only real players (the lobby's NPCs have made-up accounts); anyone not on the roster costs one lookup.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
	private void skyglass$badge(Entity entity, CallbackInfoReturnable<Component> cir) {
		// 5.2: a mob's "100/100❤" out of its name when its health bar says it
		if (entity instanceof net.minecraft.world.entity.decoration.ArmorStand) {
			Component tag = cir.getReturnValue(), out = dev.skyglass.combat.MobBars.name(entity, tag);
			if (out != tag) cir.setReturnValue(out);
			return;
		}
		if (!(entity instanceof Player p) || p.getUUID().version() != 4) return;
		Component out = dev.skyglass.roles.Badges.nameTag(p.getUUID(), cir.getReturnValue());
		if (out != null) cir.setReturnValue(out);
	}

	/**
	 * Right before a player's tag is drawn (3.9): another mod may have put its own tag in place of the one made above - the owner's
	 * Chroma mod does, for his own name - and then the diamond was gone. Here it is put back, whatever the tag is by now.
	 */
	@Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
			at = @At("HEAD"))
	private void skyglass$badgeLate(EntityRenderState state, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector nodes,
			net.minecraft.client.renderer.state.level.CameraRenderState camera, int offset, CallbackInfo ci) {
		if (!(state instanceof AvatarRenderState avatar) || state.nameTag == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !(mc.level.getEntity(avatar.id) instanceof Player p) || p.getUUID().version() != 4) return;
		Component out = dev.skyglass.roles.Badges.nameTagLate(p.getUUID(), state.nameTag);
		if (out != null) state.nameTag = out;
	}
}
