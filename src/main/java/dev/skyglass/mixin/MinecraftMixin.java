package dev.skyglass.mixin;

import dev.skyglass.data.RarityGlow;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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

	/** What SkyGlass highlights glows (dropped and framed items in their rarity colour, mobs, blocks) - within reach. */
	@Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
	private void skyglass$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValue() && skyglass$nearEnough(entity) && !dev.skyglass.world.EspLive.gone(entity) && (dev.skyglass.mining.BlockGlow.owns(entity) && !dev.skyglass.mining.BlockGlow.stale(entity) || dev.skyglass.combat.Alerts.glowColor(entity) >= 0 || RarityGlow.colorOf(entity) >= 0 || dev.skyglass.mining.MineshaftEsp.glowColor(entity) >= 0 || dev.skyglass.dungeon.DungeonEsp.glowColor(entity) >= 0 || dev.skyglass.foraging.HuntingEsp.glowColor(entity) >= 0 || dev.skyglass.foraging.Foraging.glowColor(entity) >= 0 || dev.skyglass.combat.MobEsp.glowColor(entity) >= 0 || dev.skyglass.nav.GardenPests.glowColor(entity) >= 0 || dev.skyglass.mining.MiningFx.glowColor(entity) >= 0 || dev.skyglass.mining.CommissionMobs.glowColor(entity) >= 0 || dev.skyglass.events.FrozenTreasure.glowColor(entity) >= 0)) cir.setReturnValue(true);
	}
}
