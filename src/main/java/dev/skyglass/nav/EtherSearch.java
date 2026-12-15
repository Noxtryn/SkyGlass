package dev.skyglass.nav;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The fastest chain of Etherwarps to a goal (13.12.2026), found the way the item itself works: from where you stand you look along a ray,
 * the first block it hits within reach is where you land - on top of it, when the two blocks above are free. Each spot sends out a fan of
 * rays (straight at the goal, and around the direction to it, up and down), every landing spot is a new spot; A* on the time it takes: a
 * warp costs {@link #HOP} seconds, the last stretch is walked. Runs a little each tick on the game's thread, like {@link Pathfinder}.
 */
final class EtherSearch {
	/** Seconds per warp (sneak, aim, click) and the eye height it is aimed from: both measured ({@link TravelStats}), fixed per search. */
	private final double HOP = TravelStats.hopSeconds(), EYE = TravelStats.eye();
	private static final int MAX_SPOTS = 260;
	private static final int[] YAWS = {0, 15, -15, 30, -30, 50, -50, 80, -80, 120, -120, 180};
	private static final int[] PITCHES = {-50, -28, -12, 0, 12, 28, 55};

	private record Spot(BlockPos feet, Spot parent, int hops, double cost, double f, boolean end, double walk) {
	}

	final ClientLevel level;
	private final Vec3 goal;
	private final double reach, range, speed;
	private final PriorityQueue<Spot> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
	private final LongOpenHashSet seen = new LongOpenHashSet();
	private int expanded;

	boolean done, reached;
	/** The feet on each landing spot, in order. */
	List<BlockPos> hops = List.of();
	/** Seconds for all of it, and how far is walked after the last warp. */
	double time, walk;

	/** {@code goal}: where the feet should end; {@code speed}: blocks per second on foot. */
	EtherSearch(ClientLevel level, BlockPos start, Vec3 goal, double reach, double range, double speed) {
		this.level = level;
		this.goal = goal;
		this.reach = reach;
		this.range = range;
		this.speed = speed;
		Spot s = new Spot(start, null, 0, 0, h(start), false, 0);
		seen.add(key(start));
		open.add(s);
	}

	private static long key(BlockPos p) { // spots a block or two apart are the same spot
		return BlockPos.asLong(p.getX() >> 1, p.getY(), p.getZ() >> 1);
	}

	private double dist(BlockPos feet) {
		return Math.sqrt(goal.distanceToSqr(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5));
	}

	private double h(BlockPos feet) {
		return Math.max(0, dist(feet) - reach) / range * HOP;
	}

	private boolean free(BlockPos p) {
		return level.isLoaded(p) && level.getBlockState(p).getCollisionShape(level, p).isEmpty();
	}

	/** Runs at most {@code budget} rays. */
	void step(int budget) {
		int rays = 0;
		while (!done && rays < budget) {
			Spot s = open.poll();
			if (s == null || expanded > MAX_SPOTS) {
				finish(null);
				return;
			}
			if (s.end) {
				finish(s);
				return;
			}
			expanded++;
			double d = dist(s.feet);
			if (s.hops > 0) {
				// from here the rest on foot: at once when there, else when the goal lies open and close
				if (d <= reach + 0.5) open.add(new Spot(s.feet, s, s.hops, s.cost, s.cost, true, 0));
				else if (d <= 14 && Sight.sees(Sight.of(level), s.feet.getX() + 0.5, s.feet.getY() + 1.62, s.feet.getZ() + 0.5, BlockPos.containing(goal))) {
					double c = s.cost + d / speed;
					open.add(new Spot(s.feet, s, s.hops, c, c, true, d));
				}
			}
			Vec3 eye = new Vec3(s.feet.getX() + 0.5, s.feet.getY() + EYE, s.feet.getZ() + 0.5);
			// straight at the block under the goal, and at the goal itself
			ray(s, eye, new Vec3(goal.x, Math.floor(goal.y) - 0.5, goal.z).subtract(eye));
			ray(s, eye, goal.subtract(eye));
			rays += 2;
			double base = Math.atan2(goal.z - eye.z, goal.x - eye.x);
			for (int yaw : YAWS) {
				double a = base + Math.toRadians(yaw);
				for (int pitch : PITCHES) {
					double p = Math.toRadians(pitch);
					ray(s, eye, new Vec3(Math.cos(a) * Math.cos(p), Math.sin(p), Math.sin(a) * Math.cos(p)));
					rays++;
				}
			}
		}
	}

	private void ray(Spot from, Vec3 eye, Vec3 dir) {
		if (dir.lengthSqr() < 1e-6) return;
		Vec3 end = eye.add(dir.normalize().scale(range));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		if (hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos feet = hit.getBlockPos().above();
		if (!free(feet) || !free(feet.above())) return; // no room on top: the warp fails
		if (!seen.add(key(feet))) return;
		double c = from.cost + HOP;
		open.add(new Spot(feet, from, from.hops + 1, c, c + h(feet), false, 0));
	}

	private void finish(Spot end) {
		done = true;
		reached = end != null;
		if (end == null) return;
		List<BlockPos> out = new ArrayList<>();
		for (Spot s = end.end ? end.parent : end; s != null && s.parent != null; s = s.parent) out.add(s.feet);
		Collections.reverse(out);
		hops = out;
		time = end.cost;
		walk = end.walk;
	}
}
