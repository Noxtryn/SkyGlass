package dev.skyglass.mixin;

import dev.skyglass.data.RarityGlow;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	/** The outline colour of a glowing entity is its team colour: for an item it is the rarity colour. */
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void skyglass$rarityColor(CallbackInfoReturnable<Integer> cir) {
		if (dev.skyglass.world.EspLive.gone((Entity) (Object) this)) return; // dying: no colour of ours, the glow goes with it
		int c = RarityGlow.colorOf((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.combat.MobEsp.glowColor((Entity) (Object) this); // your own list first (Littlefoot stays black in a mineshaft)
		if (c < 0) c = dev.skyglass.mining.MineshaftEsp.glowColor((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.combat.Alerts.glowColor((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.dungeon.DungeonEsp.glowColor((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.foraging.Foraging.glowColor((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.foraging.HuntingEsp.glowColor((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.nav.GardenPests.glowColor((Entity) (Object) this);
		if (c < 0) c = dev.skyglass.mining.MiningFx.glowColor((Entity) (Object) this);
		if (c >= 0) cir.setReturnValue(c);
	}
}
