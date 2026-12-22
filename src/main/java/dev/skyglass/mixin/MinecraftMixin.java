package dev.skyglass.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.Slice;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	/** 1.56.11: every left click in the game (a hit or a click into the air) counts for the CPS in the FPS / Ping / TPS bar. */
	@Inject(method = "startAttack", at = @At("HEAD"))
	private void skyglass$click(CallbackInfoReturnable<Boolean> cir) {
		dev.skyglass.gui.StatsHud.onClick();
		dev.skyglass.Addons.click();
		if (((Minecraft) (Object) this).hitResult instanceof net.minecraft.world.phys.EntityHitResult eh) dev.skyglass.combat.MiniTag.onAttack(eh.getEntity()); // 1.57.12
	}

	/** 5.5: tabbing out never opens the pause menu - the vanilla "pause on lost focus" (F3+P) stays off, every tick. */
	@Inject(method = "tick", at = @At("HEAD"))
	private void skyglass$noFocusPause(CallbackInfo ci) {
		net.minecraft.client.Options o = ((Minecraft) (Object) this).options;
		if (o != null && o.pauseOnLostFocus) o.pauseOnLostFocus = false;
	}

	// #full
	@Inject(method = "tick", at = @At("HEAD"))
	private void skyglass$pollHoldAttack(CallbackInfo ci) {
		dev.skyglass.mining.HoldAttack.tick((Minecraft) (Object) this);
	}

	// Only the final isDown check for continueAttack. Leave consumeClick and vanilla's other gates intact.
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "handleKeybinds",
			slice = @Slice(from = @At(value = "FIELD", ordinal = 2,
					target = "Lnet/minecraft/client/Options;keyAttack:Lnet/minecraft/client/KeyMapping;")),
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"), require = 1, allow = 1)
	private boolean skyglass$holdAttack(boolean pressed) {
		return pressed || dev.skyglass.mining.HoldAttack.active();
	}
	// #end

	/** Release automated attack input after hotbar handling and before the game reads the attack key. */
	@Inject(method = "handleKeybinds", at = @At(value = "FIELD",
			target = "Lnet/minecraft/client/Options;keyAttack:Lnet/minecraft/client/KeyMapping;", ordinal = 1))
	private void skyglass$refreshAttackKey(CallbackInfo ci) {
		dev.skyglass.Addons.ownsAttackKey((Minecraft) (Object) this);
	}

	// #full
	/**
	 * Outlines only up to the ESP range (Look > ESP range), dropped items only close by: every glowing model is drawn once more for the
	 * outline, so far-away ones cost frames for little use.
	 */
	@org.spongepowered.asm.mixin.Unique
	private static boolean skyglass$nearEnough(Entity entity) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.player == null) return true;
		double d = mc.player.distanceToSqr(entity);
		if (entity instanceof net.minecraft.world.entity.item.ItemEntity || entity instanceof net.minecraft.world.entity.decoration.ItemFrame) return d <= 24 * 24;
		int r = dev.skyglass.config.GlassConfig.get().espRange;
		return d <= (double) r * r;
	}

	/**
	 * What SkyGlass highlights glows (dropped and framed items in their rarity colour, mobs, blocks) - within reach. 2.0: only while the
	 * soft cheats are unlocked, and in streamer mode only with a free line of sight (world/Soft); which entities, says world/Glows.
	 */
	@Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
	private void skyglass$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue() || !dev.skyglass.world.Soft.on() || !skyglass$nearEnough(entity) || dev.skyglass.world.EspLive.gone(entity)) return;
		boolean ours = dev.skyglass.mining.BlockGlow.owns(entity) ? !dev.skyglass.mining.BlockGlow.stale(entity) : dev.skyglass.world.Glows.color(entity) >= 0;
		if (ours && (!dev.skyglass.world.Soft.sightOnly() || dev.skyglass.world.Soft.sees(entity))) cir.setReturnValue(true);
	}
	// #end
}
