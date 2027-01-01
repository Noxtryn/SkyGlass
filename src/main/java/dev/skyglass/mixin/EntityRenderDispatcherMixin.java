package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * What is not drawn while fishing: Hypixel's small countdown tag over your bobber, and - if chosen - other players' hooks. And your own figure
 * in third person, which glides with the camera when you teleport ({@link dev.skyglass.teleport.SmoothTeleport}).
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	private static final java.util.regex.Pattern DAMAGE = java.util.regex.Pattern.compile("^[✧✯⚔+❁❂]*[\\d,.]+[kKmMbB]?[✧✯⚔❤♞☄✷❁❂ﬗ☬]*$");
	private static final java.util.regex.Pattern TIMER = java.util.regex.Pattern.compile("\\d{1,2}\\.\\d"); // Hypixel's countdown, always "1.5"

	@Inject(method = "extractEntity", at = @At("RETURN"))
	private <E extends Entity> void skyglass$glide(E entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
		dev.skyglass.teleport.SmoothTeleport.carry(entity, cir.getReturnValue());
		dev.skyglass.world.ThirdPersonHand.still(entity, cir.getReturnValue());
	}

	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void skyglass$hideHooks(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) { // #mc26.2
	//#mc26.3 private <E extends Entity> void skyglass$hideHooks(E entity, Frustum frustum, double x, double y, double z, float partial, CallbackInfoReturnable<Boolean> cir) {
		if (dev.skyglass.world.ThirdPersonHand.gone(entity)) { // you look up from behind you: no view of yourself from below
			cir.setReturnValue(false);
			return;
		}
		if (dev.skyglass.teleport.SmoothTeleport.carries(entity)) { // it is where the camera looks, not yet where the teleport put it
			cir.setReturnValue(true);
			return;
		}
		// the cleaner screen: far entities, armor stands that show nothing, pet name tags, lightning (each off unless chosen)
		if (dev.skyglass.world.Clean.hides(entity) || dev.skyglass.rift.RiftQuests.hides(entity)) {
			cir.setReturnValue(false);
			return;
		}
		// Hypixel's own small countdown over the bobber ("1.2", "!!!"): SkyGlass shows it as a title, so the tag is left out
		if (entity instanceof net.minecraft.world.entity.decoration.ArmorStand stand && stand.hasCustomName() && GlassConfig.get().fishingAlerts && GlassConfig.get().fishingBiteTitle
				&& GlassConfig.get().fishingHideTag) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && mc.player.fishing != null && stand.distanceToSqr(mc.player.fishing) < 16) {
				String tag = dev.skyglass.world.NameCache.plain(stand).trim();
				if (tag.equals("!!!") || TIMER.matcher(tag).matches()) {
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
			// only a hook that surely is someone else's: right after your cast your own hook may not know its owner yet (1.56.24 - it was
			// hidden for a moment then, the cast looked strange)
			net.minecraft.world.entity.player.Player owner = hook.getPlayerOwner();
			if (mc.player != null && owner != null && owner != mc.player && hook != mc.player.fishing) cir.setReturnValue(false);
		}
	}
}
