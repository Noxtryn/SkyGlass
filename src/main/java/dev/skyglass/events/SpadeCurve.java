package dev.skyglass.events;

import java.util.List;

/**
 * Where the spade's trail ends (3.2, docs/DIANA-PLAN.md phase D2b). The trail of dripping-lava particles the spade's Echo sends is a
 * cubic Bézier curve from you to the burrow: it starts one block in front of your eyes (P0), leaves along your look (P1 = P0 + 4 looks
 * + 3 up), comes down on the burrow from above (P2 = P3 + 3 up) and ends on top of the burrow's block (P3). A particle comes every
 * tenth of a second, each a fixed length of the curve further (1.8875 blocks, the curve measured in 19 straight pieces). So with the
 * start and the look known, the burrow's block is the only unknown - and two or three particles already pin it down.
 * <p>
 * The shape of the curve and its numbers were measured in the game by the makers of SBO (SkyblockOverhaul, Apache License 2.0,
 * github.com/SkyblockOverhaul/SBO) and are used here with thanks - see assets/skyglass/data/diana.NOTICE.txt. The solver below is
 * SkyGlass's own: for every possible number of steps it takes the end that fits the particles best (a least-squares line, since the
 * curve is linear in its end), keeps the ends whose own length agrees with that number, and then tries the blocks around them. Pure
 * maths, no Minecraft (tested).
 */
public final class SpadeCurve {
	/** The block a trail points at, and how far its worst particle is off the curve to that block. */
	public record Result(int x, int y, int z, double error) {
		public boolean exact() {
			return error <= EXACT;
		}
	}

	/** Whether a burrow can be on a block (grass with air above); unknown blocks say yes. */
	public interface CanHold {
		boolean test(int x, int y, int z);
	}

	static final double STEP = 1.8875, EXACT = 0.002;
	private static final int PIECES = 19;
	private static final double PIECE_T = 0.05, MAX_STEPS = 400;

	private final double p0x, p0y, p0z, p1x, p1y, p1z;

	/** @param p0 the first particle; @param look where you looked when you used the spade (length 1) */
	public SpadeCurve(double[] p0, double[] look) {
		p0x = p0[0];
		p0y = p0[1];
		p0z = p0[2];
		p1x = p0x + 4 * look[0];
		p1y = p0y + 4 * look[1] + 3;
		p1z = p0z + 4 * look[2];
	}

	/** The look for a rotation as the server works it out (exact sines, not the game's table). */
	public static double[] look(float yaw, float pitch) {
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
		return new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
	}

	/** The curve's point at {@code t} for the end (ex, ey, ez), into {@code out}. */
	void point(double t, double ex, double ey, double ez, double[] out) {
		double u = 1 - t, a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, w = c + t * t * t;
		out[0] = a * p0x + b * p1x + w * ex;
		out[1] = a * p0y + b * p1y + 3 * c + w * ey;
		out[2] = a * p0z + b * p1z + w * ez;
	}

	/** How many particle steps the curve to an end has: its length in 19 straight pieces, in steps of 1.8875 blocks. */
	double steps(double ex, double ey, double ez) {
		double[] a = new double[3], b = new double[3];
		point(0, ex, ey, ez, a);
		double len = 0;
		for (int i = 1; i <= PIECES; i++) {
			point(i * PIECE_T, ex, ey, ez, b);
			double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
			len += Math.sqrt(dx * dx + dy * dy + dz * dz);
			double[] t = a;
			a = b;
			b = t;
		}
		return len / STEP;
	}

	/** The end that fits the particles best if the curve had {@code n} steps (particle i at t = i / n). */
	private double[] endFor(List<double[]> pts, double n) {
		double sx = 0, sy = 0, sz = 0, sw = 0;
		for (int i = 1; i < pts.size(); i++) {
			double t = i / n, u = 1 - t, a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, w = c + t * t * t;
			double[] p = pts.get(i);
			sx += w * (p[0] - a * p0x - b * p1x);
			sy += w * (p[1] - a * p0y - b * p1y - 3 * c);
			sz += w * (p[2] - a * p0z - b * p1z);
			sw += w * w;
		}
		return sw < 1e-12 ? null : new double[] {sx / sw, sy / sw, sz / sw};
	}

	/** steps(end for n) - n: zero where the number of steps agrees with itself. */
	private double gap(List<double[]> pts, double n) {
		double[] e = endFor(pts, n);
		return e == null ? Double.NaN : steps(e[0], e[1], e[2]) - n;
	}

	/** How far the particle farthest off the curve is from it, with the burrow on the block. */
	double error(List<double[]> pts, int bx, int by, int bz) {
		double ex = bx + 0.5, ey = by + 1, ez = bz + 0.5;
		double n = steps(ex, ey, ez);
		if (n < pts.size() - 1) return Double.MAX_VALUE;
		double worst = 0;
		double[] q = new double[3];
		for (int i = 1; i < pts.size(); i++) {
			point(i / n, ex, ey, ez, q);
			double[] p = pts.get(i);
			double dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2];
			worst = Math.max(worst, dx * dx + dy * dy + dz * dz);
		}
		return Math.sqrt(worst);
	}

	/**
	 * The block the trail points at: the best-fitting one a burrow can be on, or - when only another block fits exactly - that one.
	 * Null with fewer than two particles or when nothing fits at all.
	 */
	public Result solve(List<double[]> pts, CanHold canHold) {
		if (pts.size() < 2) return null;
		Result best = null, bestAny = null;
		double from = Math.max(1, pts.size() - 1), stepN = 0.05;
		double prevN = from, prev = gap(pts, from);
		for (double n = from + stepN; n <= MAX_STEPS; n += stepN) {
			double g = gap(pts, n);
			if (!Double.isNaN(prev) && !Double.isNaN(g) && (prev == 0 || prev > 0 != g > 0)) { // the gap changes its sign: an end lies between
				double lo = prevN, hi = n, glo = prev;
				for (int i = 0; i < 24; i++) {
					double mid = (lo + hi) / 2, gm = gap(pts, mid);
					if (Double.isNaN(gm)) break;
					if (gm > 0 == glo > 0) {
						lo = mid;
						glo = gm;
					} else hi = mid;
				}
				double[] e = endFor(pts, (lo + hi) / 2);
				if (e != null) {
					int cx = (int) Math.floor(e[0]), cy = (int) Math.round(e[1] - 1), cz = (int) Math.floor(e[2]);
					for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -2; dy <= 2; dy++) {
						int x = cx + dx, y = cy + dy, z = cz + dz;
						double err = error(pts, x, y, z);
						if (bestAny == null || err < bestAny.error()) bestAny = new Result(x, y, z, err);
						if ((best == null || err < best.error()) && canHold.test(x, y, z)) best = new Result(x, y, z, err);
					}
				}
			}
			prevN = n;
			prev = g;
		}
		if (best != null && best.exact()) return best;
		if (bestAny != null && bestAny.exact()) return bestAny;
		return best != null ? best : bestAny;
	}
}
