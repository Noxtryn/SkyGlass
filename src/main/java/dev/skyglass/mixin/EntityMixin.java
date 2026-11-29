package dev.skyglass.mixin;

import dev.skyglass.data.RarityGlow;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	/** The outline colour of a glowing entity is its team colour: for an item it is the rarity colour. */
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void skyglass$rarityColor(CallbackInfoReturnable<Integer> cir) {
		if (dev.skyglass.world.EspLive.gone((Entity) (Object) this)) return; // dying: no colour of ours, the glow goes with it
		int which = 0; // for the debug recording: the place in DebugLog.GLOW
		int c = RarityGlow.colorOf((Entity) (Object) this);
		if (c < 0) {
			which = 1;
			c = dev.skyglass.combat.MobEsp.glowColor((Entity) (Object) this); // your own list first (Littlefoot stays black in a mineshaft)
		}
		if (c < 0) {
			which = 2;
			c = dev.skyglass.mining.MineshaftEsp.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 3;
			c = dev.skyglass.combat.Alerts.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 4;
			c = dev.skyglass.dungeon.DungeonEsp.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 5;
			c = dev.skyglass.foraging.Foraging.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 6;
			c = dev.skyglass.foraging.HuntingEsp.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 7;
			c = dev.skyglass.nav.GardenPests.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 8;
			c = dev.skyglass.mining.MiningFx.glowColor((Entity) (Object) this);
		}
		if (c < 0) {
			which = 9;
			c = dev.skyglass.mining.CommissionMobs.glowColor((Entity) (Object) this); // 1.57.1: after the Golden / Diamond Goblins
		}
		if (c < 0) {
			which = 10;
			c = dev.skyglass.events.FrozenTreasure.glowColor((Entity) (Object) this); // 1.59.34: frozen treasures in the Glacial Cave
		}
		if (c < 0) {
			which = 11;
			c = dev.skyglass.desert.PeltGuide.glowColor((Entity) (Object) this); // 1.59.39: your animal of Trevor's hunt
		}
		if (c >= 0) {
			if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit(dev.skyglass.debug.DebugLog.GLOW[which]);
			cir.setReturnValue(c);
		}
	}

	/**
	 * The mouse lock while farming (1.58, your own key): your mouse does not turn you while it is on. Only the mouse calls this, and only
	 * for you; nothing is turned by SkyGlass.
	 */
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void skyglass$mouseLock(double xo, double yo, CallbackInfo ci) {
		if (dev.skyglass.garden.FarmingHud.locked() && (Object) this instanceof net.minecraft.client.player.LocalPlayer) ci.cancel();
	}
}
