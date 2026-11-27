package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What is not drawn while fishing: Hypixel's small countdown tag over your bobber, and - if chosen - other players' hooks. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	private static final java.util.regex.Pattern DAMAGE = java.util.regex.Pattern.compile("^[\u2727\u272f\u2694+\u2741\u2742]*[\\d,.]+[kKmMbB]?[\u2727\u272f\u2694\u2764\u265e\u2604\u2737\u2741\u2742\ufb17\u262c]*$");
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void skyglass$hideHooks(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		// Hypixel's own small countdown over the bobber ("1.2", "!!!"): SkyGlass shows it as a title, so the tag is left out
		if (entity instanceof net.minecraft.world.entity.decoration.ArmorStand stand && stand.hasCustomName() && GlassConfig.get().fishingAlerts && GlassConfig.get().fishingHideTag) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && mc.player.fishing != null && stand.distanceToSqr(mc.player.fishing) < 16) {
				String tag = dev.skyglass.world.NameCache.plain(stand).trim();
				if (tag.equals("!!!") || tag.matches("\\d+(\\.\\d+)?")) {
					cir.setReturnValue(false);
					return;
				}
			}
		}
		// damage numbers: the small tags that pop up over a mob you hit
		if ((GlassConfig.get().hideDamageSplash || GlassConfig.get().damageNumbers) && dev.skyglass.combat.DamageNumbers.isDamageTag(entity)) {
			cir.setReturnValue(false);
			return;
		}
		if (GlassConfig.get().fishingHideChum && entity instanceof net.minecraft.world.entity.decoration.ArmorStand cs && cs.hasCustomName()) {
			String n = dev.skyglass.world.NameCache.plain(cs);
			Minecraft mc = Minecraft.getInstance();
			String me = mc.player == null ? "" : mc.player.getGameProfile().name();
			if ((n.contains("'s Chum Bucket") || n.contains("'s Chumcap Bucket")) && !n.startsWith(me + "'s")) {
				cir.setReturnValue(false);
				return;
			}
		}
		// other players (Hypixel's NPCs are players too, but their ids are version 2 - real players have version 4): not drawn when chosen
		if (GlassConfig.get().hidePlayers && entity instanceof net.minecraft.world.entity.player.Player p && p != Minecraft.getInstance().player && p.getUUID().version() == 4) {
			cir.setReturnValue(false);
			return;
		}
		if (GlassConfig.get().hideXpOrbs && entity instanceof net.minecraft.world.entity.ExperienceOrb) {
			cir.setReturnValue(false);
			return;
		}
		// a mob that is dying (it lies on its side for a second): gone at once when chosen, players stay
		if (GlassConfig.get().hideDeadMobs && entity instanceof net.minecraft.world.entity.LivingEntity le && !(entity instanceof net.minecraft.world.entity.player.Player) && le.isDeadOrDying()) {
			cir.setReturnValue(false);
			return;
		}
		if (dev.skyglass.foraging.LassoHud.hides(entity)) { // Hypixel's lasso bar over the mob: the HUD shows it under the crosshair
			cir.setReturnValue(false);
			return;
		}
		if (dev.skyglass.foraging.Foraging.hideTreeAnimation(entity)) { // Hypixel's turning / falling log while you break a tree
			cir.setReturnValue(false);
			return;
		}
		if (dev.skyglass.mining.BlockGlow.owns(entity) && dev.skyglass.mining.BlockGlow.stale(entity)) { // its block was just mined: gone this frame
			cir.setReturnValue(false);
			return;
		}
		if (dev.skyglass.combat.SlayerHelper.hidden(entity)) {
			cir.setReturnValue(false);
			return;
		}
		if (dev.skyglass.fishing.FishingExtras.hideNearBobber(entity)) {
			cir.setReturnValue(false);
			return;
		}
		if (entity instanceof FishingHook hook && GlassConfig.get().fishingHideHooks) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && hook.getPlayerOwner() != mc.player) cir.setReturnValue(false);
		}
	}
}
