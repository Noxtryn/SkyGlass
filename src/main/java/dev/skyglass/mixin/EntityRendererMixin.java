package dev.skyglass.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Style player names once, leaving subsequent custom name renderers alone. */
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
}
