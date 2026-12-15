package dev.skyglass.nav;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * A known way as a row of points, and where you are on it (15.12.2026, the commission guide in the Glacite Tunnels). The point to head for
 * is chosen by how far it is to walk, not by the straight line: a point round the corner, close behind the wall, is not "near".
 */
public final class Trail {
	/** The next point is looked for once the last one is nearer than this along the way, and lies at most so far ahead. */
	private static final double NEAR = 8, FAR = 22;

	private final List<Vec3> points;
	private final double[] along;
	private int stretch, next;
	private double at;

	/** From where you are over {@code way}'s points; the last one is the goal. */
	public Trail(Vec3 from, List<Vec3> way) {
		points = new ArrayList<>(way.size() + 1);
		points.add(from);
		points.addAll(way);
		along = RoutePath.lengths(points);
	}

	/** Finds where you are on the way; how far off it you are. Looked for around the last spot, and everywhere when that is not near. */
	public double locate(Vec3 me) {
		double off = locate(me, Math.max(0, stretch - 1), Math.min(points.size() - 1, stretch + 8));
		return off <= 6 ? off : locate(me, 0, points.size() - 1);
	}

	private double locate(Vec3 me, int from, int to) {
		double best = Double.MAX_VALUE;
		for (int i = from; i < to; i++) {
			Vec3 a = points.get(i), ab = points.get(i + 1).subtract(a);
			double len = ab.lengthSqr(), t = len == 0 ? 0 : Math.max(0, Math.min(1, me.subtract(a).dot(ab) / len));
			double d = me.distanceTo(a.add(ab.scale(t)));
			if (d < best) {
				best = d;
				stretch = i;
				at = along[i] + Math.sqrt(len) * t;
			}
		}
		return best;
	}

	/** The point to head for now: it stays until you are close to it, then the farthest one that is not too far to walk. */
	public int ahead() {
		int last = points.size() - 1;
		if (next > stretch && next <= last && along[next] - at >= NEAR && along[next] - at <= FAR * 2) return next;
		int i = Math.min(last, stretch + 1);
		while (i < last && (along[i] - at < 3 || along[i + 1] - at <= FAR)) i++;
		next = i;
		return i;
	}

	/** No way was found to the point you head for: the one after it. */
	public void skip() {
		next = Math.min(points.size() - 1, next + 1);
	}

	public boolean last(int i) {
		return i >= points.size() - 1;
	}

	public Vec3 point(int i) {
		return points.get(i);
	}

	/** The points after point {@code i}. */
	public List<Vec3> after(int i) {
		return List.copyOf(points.subList(i + 1, points.size()));
	}
}
