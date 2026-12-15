package dev.skyglass.nav;

import dev.skyglass.teleport.TeleportItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * What the way planner would otherwise only guess, measured while you play (13.12.2026, asked for: "everything unsure adjusted"):
 * <ul>
 * <li>how long one Etherwarp takes you - the time between two warps in a row;</li>
 * <li>how fast you go with Instant Transmission - the time between two teleports in a row;</li>
 * <li>how fast you run - on the ground, sprinting;</li>
 * <li>which eye height the Etherwarp is aimed from (1.54 as on Hypixel's old server, or 1.27 as in today's game) - after each warp both are
 * tried from where you stood and how you looked, and the one that hits the block you landed on gets a vote.</li>
 * </ul>
 * Until enough is measured, the planner's starting values hold. Nothing is saved: a few warps are enough to learn it again.
 */
final class TravelStats {
	private TravelStats() {
	}

	static final double EYE_OLD = 1.54, EYE_NEW = 1.27;

	private static double hop = 0.9, instantGap = 0.38, run = -1;
	private static int hopN, instantN, runN, votesOld, votesNew;
	/** The last ticks' feet and look (the click comes before the warp arrives), newest at {@code ring[at]}. */
	private static final Vec3[] FEET = new Vec3[8], LOOK = new Vec3[8];
	private static int at, filled;
	private static long lastEther, lastInstant;

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				tick(mc);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("nav.TravelStats", e);
			}
		});
	}

	/** Seconds one Etherwarp takes you (starts at 0.9). */
	static double hopSeconds() {
		return hopN >= 3 ? hop : 0.9;
	}

	/** Blocks per second with Instant Transmission of this reach. */
	static double instantSpeed(int range) {
		return range / (instantN >= 3 ? instantGap : 0.38);
	}

	/** Blocks per second on foot: measured when there is enough, else from your speed (Hypixel sets the game's walking speed from it). */
	static double runSpeed(LocalPlayer p) {
		if (runN >= 60) return run;
		double v = p.getAttributeValue(Attributes.MOVEMENT_SPEED) * 43.17 * 1.3;
		return Math.max(4.0, Math.min(20.0, v));
	}

	/** The eye height the Etherwarp is aimed from: the one that hit more often, 1.54 until one has two votes more. */
	static double eye() {
		return votesNew >= votesOld + 2 ? EYE_NEW : EYE_OLD;
	}

	private static double ema(double old, double now, int n) {
		return n == 0 ? now : old + (now - old) * 0.25;
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		ClientLevel level = mc.level;
		if (p == null || level == null) {
			filled = 0;
			return;
		}
		Vec3 now = p.position();
		Vec3 before = filled > 0 ? FEET[at] : null;
		if (before != null) {
			double moved = now.distanceTo(before);
			TeleportItems.Mode sneak = TeleportItems.modeOf(p.getMainHandItem(), true), stand = TeleportItems.modeOf(p.getMainHandItem(), false);
			long ms = System.currentTimeMillis();
			if (moved > 3.5 && p.isShiftKeyDown() && sneak.kind() == TeleportItems.Kind.ETHER) {
				double gap = (ms - lastEther) / 1000.0;
				if (gap > 0.15 && gap < 3) hop = ema(hop, Math.max(0.3, gap), hopN++);
				lastEther = ms;
				vote(level, p, sneak.range());
			} else if (moved > 3.5 && moved < stand.range() + 3 && !p.isShiftKeyDown() && stand.kind() == TeleportItems.Kind.INSTANT) {
				double gap = (ms - lastInstant) / 1000.0;
				if (gap > 0.05 && gap < 1.5) instantGap = ema(instantGap, Math.max(0.1, gap), instantN++);
				lastInstant = ms;
			} else if (moved < 1.5 && p.onGround() && p.isSprinting()) {
				double v = Math.hypot(now.x - before.x, now.z - before.z) * 20;
				if (v > 3) run = runN == 0 ? v : run + (v - run) * 0.02;
				runN++;
			}
		}
		at = (at + 1) % FEET.length;
		FEET[at] = now;
		LOOK[at] = p.getViewVector(1f);
		filled = Math.min(FEET.length, filled + 1);
	}

	/** After a warp: from the ticks before it, which eye height's ray lands on the block you stand on now. */
	private static void vote(ClientLevel level, LocalPlayer p, int range) {
		BlockPos landed = p.blockPosition().below();
		boolean old = false, young = false;
		for (int k = 0; k < filled && !(old && young); k++) {
			int i = Math.floorMod(at - k, FEET.length);
			if (FEET[i] == null) continue;
			old |= hits(level, FEET[i].add(0, EYE_OLD, 0), LOOK[i], range, landed);
			young |= hits(level, FEET[i].add(0, EYE_NEW, 0), LOOK[i], range, landed);
		}
		if (old != young) { // only a warp that tells them apart counts
			if (old) votesOld++;
			else votesNew++;
		}
	}

	private static boolean hits(ClientLevel level, Vec3 eye, Vec3 look, int range, BlockPos block) {
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(block);
	}
}
