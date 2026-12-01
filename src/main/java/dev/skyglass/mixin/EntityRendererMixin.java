package dev.skyglass.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The name above a player's head (3.4): a SkyGlass user gets the diamond of their role before the name, and the name its look
 * (roles/Badges). Only real players (the lobby's NPCs have made-up accounts); anyone not on the roster costs one lookup.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
	private void skyglass$badge(Entity entity, CallbackInfoReturnable<Component> cir) {
		if (!(entity instanceof Player p) || p.getUUID().version() != 4) return;
		Component out = dev.skyglass.roles.Badges.nameTag(p.getUUID(), cir.getReturnValue());
		if (out != null) cir.setReturnValue(out);
	}
}
