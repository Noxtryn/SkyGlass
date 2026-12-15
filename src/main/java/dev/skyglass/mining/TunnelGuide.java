package dev.skyglass.mining;

import static dev.skyglass.mining.CommissionGuide.*;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Sight;
import dev.skyglass.nav.Trail;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The commission guide in the Glacite Tunnels (15.12.2026, asked for: "preciser, realistischer, schneller"). Before, the vein nearest as the
 * crow flies was taken - often one behind a wall, a long way round - and the whole way was searched block by block. Now:
 * <ul>
 * <li>the vein is the one that is the shortest <b>walk</b> away along the tunnels' paths ({@link IslandGraph.Ways}); a tiny one counts as a
 * little farther;</li>
 * <li>the way is there in the same tick: it runs along those paths, and only the next twenty blocks are searched in the world;</li>
 * <li>where no vein is loaded yet, it leads to the nearest known place of the ore (SkyHanni-REPO, MIT) and on to the vein once that is
 * seen;</li>
 * <li>a vein no way was found to is passed over for a minute.</li>
 * </ul>
 * What was asked for before stays: at the vein the path goes away until the area is mined out ({@link CommissionGuide#AREA_MIN}).
 */
final class TunnelGuide {
	private TunnelGuide() {
	}

	/** Where the path leads: a block of a vein, or (block null) a known place of the ore. */
	record Goal(BlockPos block, Vec3 pos, double cost) {
		boolean vein() {
			return block != null;
		}
	}

	/** Mined ore is back after three minutes: so long an area that was left and a place that was empty are not gone to again. */
	private static final long BACK_MS = 180_000, SKIP_MS = 60_000;
	/** A known place not seen yet may be mined out: it counts as a little farther than a vein that is seen. */
	private static final double UNSEEN = 8;

	private static Goal goal;
	private static Trail trail;
	private static long trailAt, lookAt;
	/** Since when the last stretch is without a way (0: it is not); the navigator tries again after three seconds. */
	private static long failedSince;
	/** The area you are at had enough in it: it is left once it has not any more. One that never had is yours until its vein is gone. */
	private static boolean rich;
	/** The area that was mined out, and until when it is kept out of. */
	private static BlockPos left;
	private static long leftUntil;
	private static final Map<BlockPos, Long> SKIP = new HashMap<>();
	private static final Map<Vec3, Long> EMPTY = new HashMap<>();
	private static ClientLevel world;
	private static boolean here;
	private static int hereTicks;

	/** Another commission, or the Commissions menu: chosen anew. */
	static void reset() {
		goal = null;
		trail = null;
		lookAt = 0;
		left = null;
		hereTicks = 0;
	}

	/** Whether the tunnels' paths are the ones where you are (asked twice a second). */
	static boolean here(Minecraft mc) {
		if (hereTicks-- <= 0) {
			hereTicks = 10;
			here = BoardReader.island() == Island.DWARVEN && IslandGraph.inTunnels(mc.player.position());
		}
		return here;
	}

	static void aim(Minecraft mc, String label) {
		ClientLevel level = mc.level;
		Vec3 me = mc.player.position();
		long now = System.currentTimeMillis();
		if (world != level) { // another lobby: nothing is mined there yet
			world = level;
			SKIP.clear();
			EMPTY.clear();
			reset();
			arrived = false;
			anchor = null;
		}
		if (arrived) {
			// the area the path led you to is yours while it has enough left
			boolean known = SCAN.areaFresh(arrivedPass, null);
			if (known && SCAN.area() >= AREA_MIN) rich = true;
			if (!known || SCAN.area() >= AREA_MIN || !rich && anchorBlock(mc) != null) {
				release();
				return;
			}
			arrived = false;
			anchor = null;
			left = mc.player.blockPosition();
			leftUntil = now + BACK_MS;
			drop();
			note("Commission guide: fewer than " + AREA_MIN + " " + task.what() + " left within " + AREA_R + " blocks - on to a new area.");
		}
		if (goal != null && goal.vein() && !task.blocks().test(level.getBlockState(goal.block()))) { // mined: the next block of the same vein
			BlockPos b = beside(level, goal.block());
			if (b == null) drop();
			else {
				goal = new Goal(b, foot(b), goal.cost());
				trail = null;
			}
		}
		if (goal != null && !goal.vein() && SCAN.passes > 0 && me.distanceTo(goal.pos()) <= 6) { // you are at the place and no vein of it was seen
			EMPTY.put(goal.pos(), now + BACK_MS);
			drop();
		}
		if (now >= lookAt) {
			lookAt = now + (SCAN.passes == 0 ? 150 : 500); // while the first look around runs, more often
			look(mc, level, me, now);
		}
		if (goal == null) {
			release();
			note("Commission guide: " + name + " - no " + task.what() + " found, walk on.");
			return;
		}
		block = goal.block(); // its vein is the one outlined
		if (goal.vein() && me.distanceTo(Vec3.atCenterOf(goal.block())) <= 6.5 && (aimedAtMaterial(mc)
				|| Sight.sees(Sight.of(level), me.x, mc.player.getEyeY(), me.z, goal.block()))) {
			BlockPos b = goal.block();
			drop();
			rich = false;
			arriveAt(b);
			return;
		}
		if (trail == null || trail.locate(me) > 10 && now - trailAt > 400) plan(IslandGraph.tunnelWays(me, Sight.of(level)), me, now);
		head(label, now);
	}

	private static void drop() {
		goal = null;
		trail = null;
		lookAt = 0;
		failedSince = 0;
	}

	/** The way to the goal, from where you are. */
	private static void plan(IslandGraph.Ways ways, Vec3 me, long now) {
		List<Vec3> way = ways == null ? null : ways.to(goal.pos(), goal.block());
		trail = new Trail(me, way == null ? List.of(goal.pos()) : way);
		trail.locate(me);
		trailAt = now;
	}

	/** Hands the navigator the next point of the way with the rest of it - or, on the last stretch, the vein itself. */
	private static void head(String label, long now) {
		boolean ours = mine != null && Navigator.target() == mine;
		int i = trail.ahead();
		if (!ours || !Navigator.failed(mine)) failedSince = 0;
		else {
			if (mine.pos().equals(goal.pos())) {
				if (failedSince == 0) failedSince = now;
				if (now - failedSince < 4000) return; // once more from where you are then: you may just have been in the air
				if (goal.vein()) SKIP.put(goal.block(), now + SKIP_MS); // no way there: another vein
				else EMPTY.put(goal.pos(), now + SKIP_MS);
				drop();
				return;
			}
			if (mine.pos().equals(trail.point(i)) && !trail.last(i)) {
				trail.skip();
				i = trail.ahead();
			}
		}
		Vec3 to = trail.point(i);
		boolean last = trail.last(i);
		if (ours && mine.pos().equals(to) && mine.name().equals(label)) return;
		Navigator.Target t = new Navigator.Target(label, to, task.color(), !last ? 2.5 : goal.vein() ? 4.5 : 3, true);
		if (!last) Navigator.via(t, trail.after(i));
		Navigator.plain(t); // the vein has its own outline: no box
		if (last && goal.vein()) Navigator.sight(t, goal.block()); // it ends where the block lies open
		mine = t;
		Navigator.follow(t); // the old line stays until the new one is there
	}

	/** Looks for a better goal; the one you are on the way to only gives way to one that is clearly nearer. */
	private static void look(Minecraft mc, ClientLevel level, Vec3 me, long now) {
		IslandGraph.Ways ways = IslandGraph.tunnelWays(me, Sight.of(level));
		if (ways == null) return;
		SKIP.values().removeIf(t -> t < now);
		EMPTY.values().removeIf(t -> t < now);
		if (now > leftUntil) left = null;
		if (goal != null && !goal.vein() && lookedAt(level, mc, goal.pos())) drop(); // its vein would be known by now: mined out
		lookAt = Math.max(lookAt, now + 150);
		Goal b = best(mc, level, ways, me);
		if (b == null) return;
		if (goal != null) {
			if (b.pos().equals(goal.pos()) && b.vein() == goal.vein()) return;
			double cur = ways.blocks(goal.pos(), goal.block());
			// from a place to a vein that is seen: at once; from vein to vein only when it saves a good part of the way
			if (!goal.vein() && b.vein() ? b.cost() > cur + UNSEEN : b.cost() >= cur * 0.7 - 5) return;
		}
		goal = b;
		plan(ways, me, now);
	}

	/** The vein or known place that is the shortest walk away, or null. */
	private static Goal best(Minecraft mc, ClientLevel level, IslandGraph.Ways ways, Vec3 me) {
		Long2ObjectOpenHashMap<BlockPos> first = new Long2ObjectOpenHashMap<>(); // per 8-block cell: its block nearest to you, and how many it has
		Long2IntOpenHashMap count = new Long2IntOpenHashMap();
		for (BlockPos p : SCAN.current()) {
			if (leaving(p.getX(), p.getY(), p.getZ()) || skipped(p)) continue;
			long k = cell8(p);
			count.addTo(k, 1);
			BlockPos q = first.get(k);
			if ((q == null || p.distToCenterSqr(me) < q.distToCenterSqr(me)) && task.blocks().test(level.getBlockState(p))) first.put(k, p);
		}
		List<Goal> rough = new ArrayList<>();
		for (Map.Entry<Long, BlockPos> e : first.long2ObjectEntrySet()) {
			Vec3 at = foot(e.getValue());
			double d = ways.blocks(at);
			if (d < Double.MAX_VALUE) rough.add(new Goal(e.getValue(), at, d + small(count.get(cell8(e.getValue())))));
		}
		rough.sort((a, b) -> Double.compare(a.cost(), b.cost()));
		Goal best = null;
		for (int i = 0; i < Math.min(6, rough.size()); i++) { // the nearest few exactly: from where can the block be seen
			Goal r = rough.get(i);
			double d = ways.blocks(r.pos(), r.block()) + small(count.get(cell8(r.block())));
			if (best == null || d < best.cost()) best = new Goal(r.block(), r.pos(), d);
		}
		for (int[] p : IslandGraph.tunnelPoints(task.what().toLowerCase(Locale.ROOT))) {
			if (p[2] < TUNNELS_MIN_Z || leaving(p[0], p[1], p[2])) continue;
			Vec3 at = new Vec3(p[0] + 0.5, p[1], p[2] + 0.5);
			if (EMPTY.containsKey(at)) continue;
			if (lookedAt(level, mc, at)) continue; // what is there now is among the veins above
			double d = ways.blocks(at);
			if (d < Double.MAX_VALUE && (best == null || d + UNSEEN < best.cost())) best = new Goal(null, at, d + UNSEEN);
		}
		return best;
	}

	/** Whether the last full look around covered this spot (where it was made, not where you are by now). */
	private static boolean lookedAt(ClientLevel level, Minecraft mc, Vec3 p) {
		BlockPos c = SCAN.centre;
		if (c == null) return false;
		int r = (Math.min(6, mc.options.getEffectiveRenderDistance()) - 1) * 16;
		return Math.abs(p.x - c.getX()) <= r && Math.abs(p.z - c.getZ()) <= r && Math.abs(p.y - c.getY()) <= 20 && level.isLoaded(BlockPos.containing(p));
	}

	private static long cell8(BlockPos p) {
		return BlockPos.asLong(p.getX() >> 3, p.getY() >> 3, p.getZ() >> 3);
	}

	/** A vein of fewer than six blocks counts as up to a dozen blocks farther. */
	private static double small(int blocks) {
		return blocks >= 6 ? 0 : (6 - blocks) * 2.5;
	}

	private static boolean leaving(int x, int y, int z) {
		if (left == null) return false;
		double dx = left.getX() - x, dy = left.getY() - y, dz = left.getZ() - z;
		return dx * dx + dy * dy + dz * dz <= AREA_R * AREA_R;
	}

	private static boolean skipped(BlockPos p) {
		if (SKIP.isEmpty()) return false;
		for (BlockPos s : SKIP.keySet()) if (s.distSqr(p) <= 25) return true;
		return false;
	}

	/** The nearest block of the same vein that is still there, within five blocks. */
	private static BlockPos beside(ClientLevel level, BlockPos at) {
		BlockPos best = null;
		double bd = 26;
		for (BlockPos p : SCAN.current()) {
			double d = p.distSqr(at);
			if (d < bd && task.blocks().test(level.getBlockState(p))) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	private static Vec3 foot(BlockPos b) {
		return new Vec3(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
	}
}
