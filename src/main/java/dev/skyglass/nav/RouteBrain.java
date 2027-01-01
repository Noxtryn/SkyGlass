package dev.skyglass.nav;

import dev.skyglass.ai.RouteText.Point;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.world.phys.Vec3;

/**
 * How a route is followed (docs/ROUTES-DASHBOARD.md, R4) - the decisions, without the game, so they can be tested:
 * <ul>
 * <li><b>What kind of route it is.</b> A <i>loop</i> comes back to its start, a <i>line</i> ends at its last waypoint, and a
 * <i>set</i> is a handful of places in no order (relics, bee hives): there the next waypoint is simply the nearest one you have
 * not been to. A route says which it is, or it is found: a route that is far longer in its own order than a simple walk from
 * place to place was never meant to be walked in that order.</li>
 * <li><b>Which way round.</b> You join at the waypoint next to you and go on the way you are facing - walk a loop backwards and
 * it turns round. Reach the waypoints behind you instead of the ones ahead, and it turns round as well.</li>
 * <li><b>What counts as reached.</b> Standing in reach of a waypoint - but not through a wall: a waypoint that is not right
 * beside you has to lie open to your eye.</li>
 * <li><b>Coming back.</b> After a warp or a death you go on at the waypoint you are next to, not at the one you left.</li>
 * <li><b>A shorter order.</b> The same waypoints, visited in an order with less way between them (2-opt).</li>
 * </ul>
 */
final class RouteBrain {
	private RouteBrain() {
	}

	enum Order {
		LOOP, LINE, SET
	}

	static double dist(Point p, Vec3 me) {
		double dx = p.x() + 0.5 - me.x, dy = p.y() + 0.5 - me.y, dz = p.z() + 0.5 - me.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	static double dist(Point a, Point b) {
		double dx = a.x() - b.x(), dy = a.y() - b.y(), dz = a.z() - b.z();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	// ------------------------------------------------------------------------------------------------ the kind of route

	/** The way through the points in this order (closed: back to the first one too). */
	static double tour(List<Point> points, int[] order, boolean closed) {
		double sum = 0;
		for (int i = 1; i < order.length; i++) sum += dist(points.get(order[i - 1]), points.get(order[i]));
		if (closed && order.length > 2) sum += dist(points.get(order[order.length - 1]), points.get(order[0]));
		return sum;
	}

	private static int[] straight(int n) {
		int[] order = new int[n];
		for (int i = 0; i < n; i++) order[i] = i;
		return order;
	}

	/** From the first point always on to the nearest one not yet visited. */
	static int[] greedy(List<Point> points) {
		int n = points.size();
		int[] order = new int[n];
		boolean[] used = new boolean[n];
		if (n == 0) return order;
		used[0] = true;
		for (int k = 1; k < n; k++) {
			int best = -1;
			double bd = Double.MAX_VALUE;
			Point from = points.get(order[k - 1]);
			for (int i = 0; i < n; i++) {
				if (used[i]) continue;
				double d = dist(from, points.get(i));
				if (d < bd) {
					bd = d;
					best = i;
				}
			}
			order[k] = best;
			used[best] = true;
		}
		return order;
	}

	/**
	 * The kind of a route. {@code mode}: what the route says - "any" (no order), "fixed" (its own order), or "" to find out: a route
	 * of four or more waypoints that is no loop and more than 1.6 times as long in its own order as a walk from place to place.
	 */
	static Order order(List<Point> points, boolean loop, String mode) {
		if ("any".equals(mode)) return Order.SET;
		if (loop) return Order.LOOP;
		if ("fixed".equals(mode) || points.size() < 4) return Order.LINE;
		double own = tour(points, straight(points.size()), false), walk = tour(points, greedy(points), false);
		return own > walk * 1.6 ? Order.SET : Order.LINE;
	}

	// ------------------------------------------------------------------------------------------------ which way round

	/**
	 * The way to go on from the waypoint {@code at}: +1 (to the next one) or -1 (to the one before), whichever lies more in the
	 * direction (fx, fz) you face or move in. Forward unless backward is clearly more that way; where only one of them exists, that one.
	 */
	static int direction(List<Point> points, int at, boolean loop, double px, double pz, double fx, double fz) {
		int n = points.size();
		if (n < 2) return 1;
		boolean hasNext = loop || at + 1 < n, hasPrev = loop || at > 0;
		if (!hasPrev) return 1;
		if (!hasNext) return -1;
		double f = Math.hypot(fx, fz);
		if (f < 1e-6) return 1;
		double next = toward(points.get((at + 1) % n), px, pz, fx / f, fz / f), prev = toward(points.get(Math.floorMod(at - 1, n)), px, pz, fx / f, fz / f);
		return prev > next + 0.25 ? -1 : 1;
	}

	/** How much the point lies in the direction (fx, fz) from (px, pz): 1 straight ahead, -1 behind. */
	private static double toward(Point p, double px, double pz, double fx, double fz) {
		double dx = p.x() + 0.5 - px, dz = p.z() + 0.5 - pz, d = Math.hypot(dx, dz);
		return d < 1e-6 ? 0 : (dx * fx + dz * fz) / d;
	}

	/** The waypoint after {@code index} going {@code dir}, or -1 where a line ends. */
	static int after(int index, int dir, int size, boolean loop) {
		int to = index + dir;
		if (loop) return Math.floorMod(to, size);
		return to < 0 || to >= size ? -1 : to;
	}

	/** The same, past the waypoints that are {@code gone} (null: none is); -1 when there is no other left. */
	static int after(int index, int dir, int size, boolean loop, boolean[] gone) {
		int to = index;
		for (int i = 0; i < size; i++) {
			to = after(to, dir, size, loop);
			if (to < 0 || gone == null || !gone[to]) return to;
		}
		return -1;
	}

	// ------------------------------------------------------------------------------------------------ what is reached

	/** Whether a waypoint in reach counts: right beside you always, else only when it is seen (not through a wall). */
	private static boolean counts(List<Point> points, int index, Vec3 me, IntPredicate seen) {
		return dist(points.get(index), me) <= 2.0 || seen.test(index);
	}

	/**
	 * In a route with an order: the waypoint that is reached now, or -1. That is the next one when you stand in its reach - or, with
	 * auto-skip, the closest of the twelve after it (going {@code dir}) that you stand in reach of. {@code last}: the one reached
	 * before (not reached again while you still stand there).
	 */
	static int reached(List<Point> points, int next, int last, int dir, Vec3 me, double radius, boolean autoSkip, boolean loop, IntPredicate seen) {
		if (next != last && dist(points.get(next), me) <= radius && counts(points, next, me, seen)) return next;
		if (!autoSkip) return -1;
		int best = -1, n = points.size();
		double closest = radius;
		for (int step = 1; step <= Math.min(12, n - 1); step++) {
			int index = next + step * dir;
			if ((index >= n || index < 0) && !loop) break;
			index = Math.floorMod(index, n);
			if (index == last) continue;
			double distance = dist(points.get(index), me);
			if (distance < closest && counts(points, index, me, seen)) {
				best = index;
				closest = distance;
			}
		}
		return best;
	}

	/**
	 * Going the other way: one of the three waypoints behind the last one reached (against {@code dir}) is reached now - you are
	 * walking the route backwards. Its index, or -1.
	 */
	static int reachedBehind(List<Point> points, int last, int dir, Vec3 me, double radius, boolean loop, IntPredicate seen) {
		int n = points.size();
		if (last < 0 || n < 3) return -1;
		for (int step = 1; step <= Math.min(3, n - 2); step++) {
			int index = last - step * dir;
			if ((index >= n || index < 0) && !loop) break;
			index = Math.floorMod(index, n);
			if (dist(points.get(index), me) <= radius && counts(points, index, me, seen)) return index;
		}
		return -1;
	}

	/** In a set: the nearest waypoint you have not been to, or -1 when you have been to all. */
	static int nearestOpen(List<Point> points, boolean[] done, Vec3 me) {
		int best = -1;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < points.size(); i++) {
			if (done[i]) continue;
			double d = dist(points.get(i), me);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	/** In a set: a waypoint you have not been to and stand in reach of now, or -1. */
	static int reachedAny(List<Point> points, boolean[] done, Vec3 me, double radius, IntPredicate seen) {
		int best = -1;
		double closest = radius;
		for (int i = 0; i < points.size(); i++) {
			if (done[i]) continue;
			double d = dist(points.get(i), me);
			if (d <= closest && counts(points, i, me, seen)) {
				best = i;
				closest = d;
			}
		}
		return best;
	}

	/**
	 * In a set the target follows you: the nearest open waypoint - but it only changes when another one is clearly nearer (four
	 * blocks), so it does not flip between two that are about as far.
	 */
	static int target(List<Point> points, boolean[] done, int current, Vec3 me) {
		int near = nearestOpen(points, done, me);
		if (current < 0 || current >= points.size() || done[current] || near < 0) return near;
		return dist(points.get(near), me) + 4 < dist(points.get(current), me) ? near : current;
	}

	// ------------------------------------------------------------------------------------------------ coming back

	/** The spot nearest to the waypoint on the straight way from {@code from} to {@code to} (the two places you were at, a tick apart). */
	static Vec3 closest(Point p, Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from);
		double len = way.lengthSqr();
		if (len < 1e-9) return to;
		double t = new Vec3(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5).subtract(from).dot(way) / len;
		return from.add(way.scale(Math.max(0, Math.min(1, t))));
	}

	/** Whether you were moved, not walking: more than thirty blocks in one tick (a warp, a death). */
	static boolean jumped(Vec3 before, Vec3 now) {
		return before != null && before.distanceToSqr(now) > 30 * 30;
	}

	/**
	 * Where to go on in a route with an order after you were moved: the waypoint next to you - when it is clearly nearer than the
	 * one you were heading for (eight blocks); else that one stays.
	 */
	static int rejoin(List<Point> points, int next, Vec3 me) {
		int best = next;
		double bd = dist(points.get(next), me) - 8;
		for (int i = 0; i < points.size(); i++) {
			double d = dist(points.get(i), me);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------------------------------------ a shorter order

	/**
	 * The same waypoints in an order with less way between them: the better of the route's own order and the walk from place to
	 * place, each untangled with 2-opt (two stretches that cross are swapped until none is left). The first waypoint stays first.
	 */
	static int[] shorter(List<Point> points, boolean closed) {
		int n = points.size();
		if (n < 4) return straight(n);
		int[] a = untangle(points, straight(n), closed), b = untangle(points, greedy(points), closed);
		return tour(points, b, closed) < tour(points, a, closed) ? b : a;
	}

	private static int[] untangle(List<Point> points, int[] order, boolean closed) {
		int n = order.length;
		boolean better = true;
		for (int pass = 0; pass < 40 && better; pass++) {
			better = false;
			for (int i = 1; i < n - 1; i++) {
				for (int j = i + 1; j < n; j++) {
					if (!closed && j == n - 1) {
						// the open end: turning the tail round changes one link only
						double before = dist(points.get(order[i - 1]), points.get(order[i])), after = dist(points.get(order[i - 1]), points.get(order[j]));
						if (after + 1e-9 < before) {
							reverse(order, i, j);
							better = true;
						}
						continue;
					}
					int end = (j + 1) % n;
					double before = dist(points.get(order[i - 1]), points.get(order[i])) + dist(points.get(order[j]), points.get(order[end]));
					double after = dist(points.get(order[i - 1]), points.get(order[j])) + dist(points.get(order[i]), points.get(order[end]));
					if (after + 1e-9 < before) {
						reverse(order, i, j);
						better = true;
					}
				}
			}
		}
		return order;
	}

	private static void reverse(int[] order, int from, int to) {
		while (from < to) {
			int t = order[from];
			order[from++] = order[to];
			order[to--] = t;
		}
	}

	// ------------------------------------------------------------------------------------------------ what a route is like

	/** The longest way between two waypoints that follow each other, in blocks (0 for fewer than two). */
	static double longestLeg(List<Point> points) {
		double max = 0;
		for (int i = 1; i < points.size(); i++) max = Math.max(max, dist(points.get(i - 1), points.get(i)));
		return max;
	}

	/** The middle one of the ways between waypoints that follow each other. */
	static double medianLeg(List<Point> points) {
		int n = points.size() - 1;
		if (n < 1) return 0;
		double[] legs = new double[n];
		for (int i = 0; i < n; i++) legs[i] = dist(points.get(i), points.get(i + 1));
		java.util.Arrays.sort(legs);
		return legs[n / 2];
	}
}
