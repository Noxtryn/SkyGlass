package dev.skyglass.map;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** The way you are led as the maps draw it (24.12.2026): seen from above, its points not closer together than one sees. Pure, tested. */
final class MapWay {
	/** The colour of the line. */
	static final int LINE = 0x62C4FF;

	/** x and z of its points, two numbers each, from the first one before you to the last; empty while no way is known. */
	final double[] at;
	/** Where you are going. */
	final MapData.Mark goal;
	/** How far it is, in blocks: along the way, or, without one, straight. */
	final double blocks;

	private MapWay(double[] at, MapData.Mark goal, double blocks) {
		this.at = at;
		this.goal = goal;
		this.blocks = blocks;
	}

	static MapWay of(Vec3 me, List<Vec3> points, Vec3 goal, String name, double step) {
		double[] at = new double[2 * points.size()];
		int n = 0;
		double blocks = 0;
		Vec3 before = me;
		for (int i = 0; i < points.size(); i++) {
			Vec3 p = points.get(i);
			blocks += p.distanceTo(before);
			before = p;
			if (i < points.size() - 1 && n > 0 && Math.hypot(p.x - at[n - 2], p.z - at[n - 1]) < step) continue;
			at[n++] = p.x;
			at[n++] = p.z;
		}
		return new MapWay(java.util.Arrays.copyOf(at, n), new MapData.Mark(MapData.GOAL, name, goal.x, goal.y, goal.z), blocks + before.distanceTo(goal));
	}

	/**
	 * Cuts a line {ax, ay, bx, by} off where a map around (0, 0) ends, {@code r} to every side: a round one or a square one. False: nothing of it is on it.
	 */
	static boolean cut(float[] l, float r, boolean round) {
		float ax = l[0], ay = l[1], dx = l[2] - ax, dy = l[3] - ay, from = 0, to = 1;
		if (round) {
			float a = dx * dx + dy * dy, b = ax * dx + ay * dy, c = ax * ax + ay * ay - r * r;
			if (a < 1e-6f) return c <= 0;
			float in = b * b - a * c;
			if (in <= 0) return false;
			float root = (float) Math.sqrt(in);
			from = Math.max(from, (-b - root) / a);
			to = Math.min(to, (-b + root) / a);
		} else for (int i = 0; i < 2; i++) {
			float p = i == 0 ? ax : ay, d = i == 0 ? dx : dy;
			if (Math.abs(d) < 1e-6f) {
				if (Math.abs(p) > r) return false;
				continue;
			}
			float s = (-r - p) / d, t = (r - p) / d;
			from = Math.max(from, Math.min(s, t));
			to = Math.min(to, Math.max(s, t));
		}
		if (from >= to) return false;
		l[0] = ax + dx * from;
		l[1] = ay + dy * from;
		l[2] = ax + dx * to;
		l[3] = ay + dy * to;
		return true;
	}
}
