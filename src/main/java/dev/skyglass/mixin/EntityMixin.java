package dev.skyglass.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	// #full
	/**
	 * The outline colour of a glowing entity is its team colour: for an item it is the rarity colour. The colour comes from the one chain in
	 * world/Glows - none while the soft cheats are locked.
	 */
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void skyglass$rarityColor(CallbackInfoReturnable<Integer> cir) {
		if (!dev.skyglass.world.Soft.on() || dev.skyglass.world.EspLive.gone((Entity) (Object) this)) return; // dying: no colour of ours, the glow goes with it
		int c = dev.skyglass.world.Glows.color((Entity) (Object) this);
		if (c >= 0) {
			if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit(dev.skyglass.debug.DebugLog.GLOW[dev.skyglass.world.Glows.which]);
			cir.setReturnValue(c);
		}
	}
	// #end

	/**
	 * The mouse lock while farming (1.58, your own key): your mouse does not turn you while it is on. Only the mouse calls this, and only
	 * for you; nothing is turned by SkyGlass.
	 */
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void skyglass$mouseLock(double xo, double yo, CallbackInfo ci) {
		if (!((Object) this instanceof net.minecraft.client.player.LocalPlayer)) return;
		if (dev.skyglass.garden.FarmingHud.locked()) {
			ci.cancel();
			return;
		}
		// 5.2: slower with a farming tool on the Garden, when chosen - the same turn, made smaller (once: the smaller one passes here again)
		if (skyglass$slowing) return;
		double f = dev.skyglass.garden.FarmingHud.mouseFactor();
		if (f >= 1) return;
		skyglass$slowing = true;
		try {
			((Entity) (Object) this).turn(xo * f, yo * f);
		} finally {
			skyglass$slowing = false;
		}
		ci.cancel();
	}

	@org.spongepowered.asm.mixin.Unique
	private static boolean skyglass$slowing;
}
