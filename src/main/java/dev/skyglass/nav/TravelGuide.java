package dev.skyglass.nav;

import dev.skyglass.teleport.TeleportItems;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Which way is fastest for you right now (13.12.2026, asked for: "intelligent, with Etherwarp, Aspect of the End / Void"): what you carry
 * in the hotbar decides what is planned. With an Etherwarp item (Aspect of the End / Void with the Merger, the Conduit) a chain of warps is
 * searched ({@link EtherSearch}) and shown when it is clearly quicker than the way on foot or through the air: a band to each landing
 * block, the block framed and numbered. With Instant Transmission (Aspect of the End / Void) the way through the air counts at its speed.
 * One guide per user (the navigator, the routes); everything here runs on the game's thread.
 */
final class TravelGuide {
	/** The warps must save at least this much of the other way's time to be shown. */
	private static final double BETTER = 0.85;
	private static final int LANDING = 0x55FF7A;

	/** What the hotbar can do: the reach of the Etherwarp and of Instant Transmission (0: none). */
	record Tools(int ether, int instant) {
		static final Tools NONE = new Tools(0, 0);
	}

	static Tools tools(LocalPlayer p) {
		int ether = 0, instant = 0;
		for (int i = 0; i < 9; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) continue;
			TeleportItems.Mode sneak = TeleportItems.modeOf(s, true), stand = TeleportItems.modeOf(s, false);
			if (sneak.kind() == TeleportItems.Kind.ETHER) ether = Math.max(ether, sneak.range());
			if (stand.kind() == TeleportItems.Kind.INSTANT) instant = Math.max(instant, stand.range());
		}
		return ether == 0 && instant == 0 ? Tools.NONE : new Tools(ether, instant);
	}

	/** Blocks per second on foot, as measured ({@link TravelStats}). */
	static double walkSpeed(LocalPlayer p) {
		return TravelStats.runSpeed(p);
	}

	/** Blocks per second through the air with Instant Transmission (your measured pace), never slower than on foot. */
	static double flySpeed(LocalPlayer p, Tools t) {
		return t.instant() > 0 ? Math.max(walkSpeed(p), TravelStats.instantSpeed(t.instant())) : walkSpeed(p);
	}

	private EtherSearch search;
	private List<BlockPos> hops = List.of();
	private int idx;
	private double walkAfter;
	private BlockPos goal;
	private Vec3 plannedFrom;
	private long plannedAt;
	private Tools tools = Tools.NONE;

	void clear() {
		showing = false;
		search = null;
		hops = List.of();
		idx = 0;
		goal = null;
	}

	Tools tools() {
		return tools;
	}

	/** Once a tick: looks what you carry and plans warps to {@code goal} (the feet), if allowed and worth it. */
	void tick(Minecraft mc, Vec3 goalFeet, double reach, boolean allowed) {
		LocalPlayer p = mc.player;
		ClientLevel level = mc.level;
		if (p == null || level == null) return;
		tools = tools(p);
		BlockPos g = BlockPos.containing(goalFeet);
		Vec3 me = p.position();
		if (!allowed || tools.ether() <= 0 || me.distanceTo(goalFeet) < 12) {
			clear();
			return;
		}
		if (!g.equals(goal)) {
			clear();
			goal = g;
		}
		while (idx < hops.size() && on(me, hops.get(idx))) idx++; // landed: the next warp is the one to show
		if (search != null) {
			if (search.level != level) search = null;
			else {
				// two milliseconds a tick, one while the game runs below 60 FPS: the search never costs frames you notice
				long t0 = System.nanoTime(), budget = mc.getFps() < 60 ? 1_000_000L : 2_000_000L;
				do search.step(12);
				while (!search.done && System.nanoTime() - t0 < budget);
				if (search.done) {
					hops = search.reached ? search.hops : List.of();
					walkAfter = search.walk;
					idx = 0;
					while (idx < hops.size() && on(me, hops.get(idx))) idx++;
					search = null;
				}
				return;
			}
		}
		long ms = System.currentTimeMillis();
		// planned again: after a warp (from the new spot), when you left the spot it was planned from, or now and then
		boolean landed = idx > 0;
		boolean left = plannedFrom != null && me.distanceToSqr(plannedFrom) > 9 && !landed;
		boolean due = ms - plannedAt > (hops.isEmpty() ? 3000 : 10_000);
		if (plannedFrom == null || landed || left || due) {
			plannedAt = ms;
			plannedFrom = me;
			if (landed) { // keep showing the rest while the new plan is made
				hops = List.copyOf(hops.subList(idx, hops.size()));
				idx = 0;
			}
			search = new EtherSearch(level, p.blockPosition(), goalFeet, Math.max(1.2, reach), tools.ether(), walkSpeed(p));
		}
	}

	private static boolean on(Vec3 me, BlockPos feet) {
		return me.distanceToSqr(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5) < 2.6;
	}

	/** Seconds the warps still take from where you are, or infinity. */
	double time(LocalPlayer p) {
		if (idx >= hops.size()) return Double.POSITIVE_INFINITY;
		return (hops.size() - idx) * TravelStats.hopSeconds() + walkAfter / walkSpeed(p);
	}

	/** Whether the warps beat the other way ({@code otherSeconds}), so they are what is shown. */
	boolean better(LocalPlayer p, double otherSeconds) {
		// once shown they stay while they are not slower: the way does not flip back and forth when both are about equal
		showing = time(p) < otherSeconds * (showing ? 1.0 : BETTER);
		return showing;
	}

	private boolean showing;

	/** The warps: a band from you to the next landing block, on from block to block and the last stretch to the goal. */
	void draw(Minecraft mc, Vec3 goalFeet) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		LocalPlayer p = mc.player;
		Vec3 look = p.getViewVector(pt);
		Vec3 from = p.getEyePosition(pt).add(look.scale(1.6)).add(0, -0.32, 0);
		double shift = Band.shift(), walked = 0;
		for (int i = idx; i < hops.size(); i++) {
			BlockPos f = hops.get(i);
			Vec3 top = new Vec3(f.getX() + 0.5, f.getY() + 0.02, f.getZ() + 0.5);
			walked = Band.straight(from, top, walked, shift);
			boolean next = i == idx;
			BlockPos block = f.below();
			int a = next ? 0xFF : 0x90;
			Gizmos.cuboid(new AABB(block).inflate(0.01), GizmoStyle.strokeAndFill(a << 24 | LANDING, next ? 3.5f : 2f, (next ? 0x40 : 0x20) << 24 | LANDING)).setAlwaysOnTop();
			String label = next ? "Etherwarp " + (i - idx + 1) + "/" + (hops.size() - idx) : Integer.toString(i - idx + 1);
			Gizmos.billboardText(label, top.add(0, 0.6, 0), TextGizmo.Style.forColorAndCentered(a << 24 | 0xFFFFFF).withScale(next ? 0.5f : 0.38f)).setAlwaysOnTop();
			from = top;
		}
		Band.straight(from, goalFeet.add(0, 0.12, 0), walked, shift);
	}
}
