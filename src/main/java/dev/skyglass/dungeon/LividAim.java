package dev.skyglass.dungeon;

import dev.skyglass.dungeon.LividFight.Trait;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where things will be in Livid's fight (26.12.2026): arrows take their time, shadows run, skulls fly straight on. Only numbers, no game; directions come out as
 * the four arrows of the signs, seen from where you look.
 */
final class LividAim {
	private LividAim() {
	}

	/** An arrow of a drawn bow: blocks per tick, what it keeps of that each tick, how it is pulled down. */
	static final double ARROW = 3, DRAG = 0.99, GRAVITY = 0.05;
	static final String LEFT = "◄", RIGHT = "►", AHEAD = "▲", BACK = "▼";
	private static final int FLIGHT = 24;
	/** What an arrow hits beside a body, and how near a skull may come. */
	private static final double MARGIN = 0.3, BLAST = 3.2;

	/** One of the nine where the server has it, and how it moves in a tick. */
	record Body(Trait who, AABB box, Vec3 step) {
		AABB in(double ticks) {
			return box.move(step.scale(ticks));
		}
	}

	/** What helps when a shadow is in the way: a few steps to that side, or - without steps - to look there. */
	record Way(String arrow, boolean step) {
	}

	/** A word with the arrow on the side it points to. */
	static String with(String word, String arrow) {
		return arrow.equals(LEFT) ? LEFT + " " + word : word + " " + arrow;
	}

	/**
	 * Whom an arrow meets first.
	 *
	 * @param look where it is shot, one block long
	 * @param delay ticks until the server has your click - they run on meanwhile
	 * @param free whether no block stands between two points
	 * @return null when it meets nobody
	 */
	static Body arrow(Vec3 from, Vec3 look, List<Body> bodies, double delay, BiPredicate<Vec3, Vec3> free) {
		Vec3 p = from, v = look.scale(ARROW);
		for (int i = 0; i < FLIGHT; i++) {
			Vec3 next = p.add(v);
			Body b = first(p, next, bodies, delay + i + 0.5, MARGIN);
			boolean open = free.test(p, next);
			if (b != null && (open || free.test(p, b.in(delay + i + 0.5).getCenter()))) return b;
			if (!open) return null;
			p = next;
			v = v.scale(DRAG).add(0, -GRAVITY, 0);
		}
		return null;
	}

	/** Who stands first between two points, {@code ticks} from now; null: nobody. */
	static Body first(Vec3 a, Vec3 b, List<Body> bodies, double ticks, double margin) {
		Body best = null;
		double near = Double.MAX_VALUE;
		for (Body x : bodies) {
			AABB box = x.in(ticks).inflate(margin);
			double d = box.contains(a) ? 0 : box.clip(a, b).map(a::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d >= near) continue;
			near = d;
			best = x;
		}
		return best;
	}

	/** What helps when a shadow is in the way: where he is, if nobody stands between you and him, else which way a few steps make it so. Null: neither. */
	static Way way(Vec3 eye, float yaw, Body real, List<Body> bodies, double delay) {
		Vec3 him = real.in(delay).getCenter(), right = right(yaw);
		if (first(eye, him, bodies, delay, 0.1) == real) {
			Vec3 to = him.subtract(eye);
			double side = to.dot(right), ahead = to.dot(ahead(yaw));
			return Math.abs(side) < 0.6 && ahead > 0 ? null : new Way(side < 0 ? LEFT : RIGHT, false);
		}
		for (double d = 0.5; d <= 4; d += 0.5) for (int s = -1; s <= 1; s += 2) if (first(eye.add(right.scale(s * d)), him, bodies, delay, 0.1) == real) return new Way(s < 0 ? LEFT : RIGHT, true);
		return null;
	}

	/**
	 * Which way out of a skull's line.
	 *
	 * @param me the middle of your body
	 * @param hits where it meets a block
	 * @return null when it passes you by
	 */
	static String dodge(Vec3 me, float yaw, Vec3 skull, Vec3 hits) {
		Vec3 path = hits.subtract(skull);
		double long2 = path.lengthSqr();
		if (long2 < 1e-6) return null;
		double t = me.subtract(skull).dot(path) / long2;
		if (t <= 0) return null; // it is past you
		Vec3 near = skull.add(path.scale(Math.min(1, t)));
		if (near.distanceTo(me) > BLAST) return null;
		Vec3 out = new Vec3(me.x - near.x, 0, me.z - near.z);
		if (out.lengthSqr() < 0.09) { // right at you: across its line, to the side that is your right
			out = new Vec3(-path.z, 0, path.x);
			if (out.dot(right(yaw)) < 0) out = out.scale(-1);
		}
		return arrow(out, yaw);
	}

	/** A direction as one of the four arrows, seen from where you look. */
	static String arrow(Vec3 to, float yaw) {
		double side = to.dot(right(yaw)), ahead = to.dot(ahead(yaw));
		return Math.abs(side) >= Math.abs(ahead) ? side < 0 ? LEFT : RIGHT : ahead > 0 ? AHEAD : BACK;
	}

	/** Its bearing in degrees: 0 ahead of you, 90 to the right, 180 behind. */
	static float bearing(Vec3 to, float yaw) {
		return (float) Math.toDegrees(Math.atan2(to.dot(right(yaw)), to.dot(ahead(yaw))));
	}

	private static Vec3 ahead(float yaw) {
		double a = Math.toRadians(yaw);
		return new Vec3(-Math.sin(a), 0, Math.cos(a));
	}

	private static Vec3 right(float yaw) {
		double a = Math.toRadians(yaw);
		return new Vec3(-Math.cos(a), 0, -Math.sin(a));
	}
}
