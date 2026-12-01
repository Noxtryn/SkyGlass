package dev.skyglass.events;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the arrow points (3.2). When you close a burrow of a chain, the game draws an arrow of dust above it ("Follow the arrows!").
 * Measured in the owner's own recording of 1.12.2026 ({@code /skyglass diana record}, five arrows, four of them checked against the
 * burrow dug next): the arrow starts one block above the top centre of the burrow you closed, its shaft is twelve particles in a
 * straight line, and that line runs exactly towards the point one block above the top centre of the next burrow - sideways and in
 * height. So the next burrow is a block whose centre lies on that line. Its colour says roughly how far: green was seen at 49 and 59
 * blocks, yellow at 145, red at 394.
 * <p>
 * What the arrow cannot say is which of the blocks on the line it is, when there are several (twice as far along the same line is
 * a block centre again): {@link #solve} gives them all, the nearest first, and the caller walks down the list when a place turns out
 * to be empty.
 * <p>
 * Own work from own measurements - nothing of another mod's guess is in here. Pure maths, no Minecraft (tested).
 */
public final class DianaArrow {
	private DianaArrow() {
	}

	/** A block on the arrow's line, and how far the line misses its centre (an angle, in radians). */
	public record Result(int x, int y, int z, double angle) {
	}

	static final int MAX_BLOCKS = 600;
	/** The game sends positions as floats: the direction of a good arrow is this exact at the very least. */
	static final double FINE = 1.2e-5;

	/** How many particles the shaft has. */
	static final int SHAFT = 12;

	/** Whether a particle can be the first of an arrow: one block above the top centre of a block (x and z end in .5, y is whole). */
	public static boolean origin(double x, double y, double z) {
		return Math.abs(x - Math.floor(x) - 0.5) < 0.005 && Math.abs(z - Math.floor(z) - 0.5) < 0.005 && Math.abs(y - Math.round(y)) < 0.005;
	}

	/**
	 * Whether twelve particles are an arrow's shaft: the first above a block's centre, each a tenth of a block after the one before,
	 * all in one direction. Other dust in the Hub (pets, cosmetics) is not.
	 */
	public static boolean shaft(List<double[]> pts) {
		if (pts.size() < SHAFT) return false;
		double[] a = pts.get(0), b = pts.get(1);
		if (!origin(a[0], a[1], a[2])) return false;
		double sx = b[0] - a[0], sy = b[1] - a[1], sz = b[2] - a[2], len = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (len < 0.07 || len > 0.13) return false;
		for (int i = 2; i < SHAFT; i++) { // every particle where the first step, taken i times, puts it (the recorder rounds to hundredths)
			double[] p = pts.get(i);
			if (Math.abs(p[0] - a[0] - sx * i) > 0.03 + 0.012 * i || Math.abs(p[1] - a[1] - sy * i) > 0.03 + 0.012 * i || Math.abs(p[2] - a[2] - sz * i) > 0.03 + 0.012 * i) return false;
		}
		return true;
	}

	/** No arrow of that colour was seen pointing nearer than this (green 0, yellow 60, red 146 blocks). */
	public static int minBlocks(float r, float g) {
		return r == 255f && g == 0f ? 146 : r == 255f ? 60 : 0;
	}

	public static List<Result> solve(List<double[]> shaft, int minBlocks, SpadeCurve.CanHold canHold) {
		return solve(shaft, minBlocks, canHold, 2e-3);
	}

	/**
	 * @param shaft the shaft's particles in order (the first is one block above the top centre of the burrow you closed)
	 * @param canHold whether a burrow can be on a block (grass with air above); unknown blocks say yes
	 * @param maxAngle a line that misses every block by more than this points at nothing we can name
	 * @return the blocks on the line, the nearest first; empty when there is none
	 */
	static List<Result> solve(List<double[]> shaft, int minBlocks, SpadeCurve.CanHold canHold, double maxAngle) {
		int n = shaft.size();
		List<Result> out = new ArrayList<>();
		if (n < 2) return out;
		// the direction: the straight line through all of them (they are evenly spaced), which evens out the rounding of each
		double mid = (n - 1) / 2.0, dx = 0, dy = 0, dz = 0;
		for (int i = 0; i < n; i++) {
			double[] p = shaft.get(i);
			dx += (i - mid) * p[0];
			dy += (i - mid) * p[1];
			dz += (i - mid) * p[2];
		}
		double h = Math.sqrt(dx * dx + dz * dz);
		if (h < 1e-9 || h < Math.abs(dy) * 0.05) return out; // straight up or down: no direction
		double[] first = shaft.get(0);
		int ox = (int) Math.floor(first[0]), oy = (int) Math.round(first[1]) - 2, oz = (int) Math.floor(first[2]);
		boolean alongX = Math.abs(dx) >= Math.abs(dz);
		double dom = alongX ? dx : dz, other = alongX ? dz : dx;
		double ratio = other / Math.abs(dom), slope = dy / h, cos = Math.abs(dom) / h;
		int sign = dom > 0 ? 1 : -1;
		double best = Double.MAX_VALUE;
		for (int k = 2; k <= MAX_BLOCKS; k++) {
			double o = k * ratio;
			int oi = (int) Math.round(o);
			double far = Math.sqrt((double) k * k + (double) oi * oi);
			if (far < minBlocks) continue;
			double side = Math.abs(o - oi) * cos; // how far the line passes the block's centre
			double yf = slope * far;
			int yi = (int) Math.round(yf);
			double up = Math.abs(yf - yi);
			double angle = Math.sqrt(side * side + up * up) / far;
			if (angle > maxAngle) continue;
			int x = ox + (alongX ? sign * k : oi), z = oz + (alongX ? oi : sign * k), y = oy + yi;
			if (!canHold.test(x, y, z)) continue;
			out.add(new Result(x, y, z, angle));
			best = Math.min(best, angle);
		}
		double keep = Math.max(best * 2, FINE); // on the line: as good as the best one, within what the rounding allows
		out.removeIf(r -> r.angle() > keep);
		return out;
	}
}
