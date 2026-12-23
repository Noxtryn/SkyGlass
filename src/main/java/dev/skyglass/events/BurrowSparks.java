package dev.skyglass.events;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.world.phys.Vec3;

/**
 * The particles on a marked burrow (23.12.2026, asked for): runes that are drawn into the block as at an enchanting table, sparks that leap
 * from it - blue stars for a start, red crits for a mob, turning gold coins for a treasure, pink ones where you still have to close it -, a
 * light that runs along the block's edge, and two strands that wind up out of it, so it is found from afar too.
 * <p>
 * SkyGlass draws them itself: they are none of the game's particles, so they are there with "Particles: Minimal", and no other mod takes
 * them away. Nothing is kept from frame to frame either - where a particle is follows from the time and its number alone. That costs no
 * tick, never leaves one behind, and is as smooth as the frame rate. At most sixty times a second the shapes are worked out; frames in
 * between show the same ones. Few and larger ones far away, none past {@link #FAR} blocks.
 */
final class BurrowSparks implements Gizmo {
	/** One burrow: the middle of its block's top, its colour, its kind (1 plain, 2 mob, 3 treasure, 4 to close), whether it is surely there. */
	record Source(double x, double y, double z, int rgb, int kind, boolean sure) {
	}

	/** Where a burrow was just dug: its sparks fly apart once. */
	private record Burst(double x, double y, double z, int rgb, long at) {
	}

	static final int CLOSE = 4;
	static final double NEAR = 36, MID = 90, FAR = 170;
	/** The shapes are worked out again after this long. */
	private static final long EVERY_MS = 15, BURST_MS = 750;
	/** Never more shapes than this, whatever is marked. */
	static final int MOST = 2600;
	/** Never more burrows than this with particles (the nearest come first). */
	static final int BURROWS = 6;

	private final List<Burst> bursts = new ArrayList<>(4);
	private Vec3[] corner = new Vec3[4 * 512];
	private int[] colour = new int[512];
	private int n;
	private long builtAt;

	// the picture's own directions: to the right and up, one block long
	private double rx, ry, rz, ux, uy, uz;

	/** How many shapes there are right now (for the tests). */
	int size() {
		return n;
	}

	void burst(Vec3 top, int rgb, long now) {
		bursts.removeIf(b -> now - b.at() > BURST_MS);
		if (bursts.size() < 4) bursts.add(new Burst(top.x, top.y, top.z, rgb, now));
	}

	void clear() {
		n = 0;
		builtAt = 0;
		bursts.clear();
	}

	/**
	 * Works the shapes out for this moment.
	 *
	 * @param sources the burrows, the nearest first
	 * @param cam     where the camera is; {@code forward}, {@code right}: its directions
	 * @param amount  how many: 1 few, 2 many
	 * @return whether there is anything to draw
	 */
	boolean update(List<Source> sources, Vec3 cam, Vec3 forward, Vec3 right, long now, int amount) {
		if (now - builtAt < EVERY_MS && now >= builtAt) return n > 0;
		builtAt = now;
		n = 0;
		Vec3 up = right.cross(forward).normalize();
		rx = right.x;
		ry = right.y;
		rz = right.z;
		ux = up.x;
		uy = up.y;
		uz = up.z;
		double t = (now % 86_400_000L) / 1000.0, share = amount >= 2 ? 1 : 0.5;
		int shown = 0;
		for (Source s : sources) {
			if (shown == BURROWS) break;
			double dx = s.x() - cam.x, dy = s.y() - cam.y, dz = s.z() - cam.z;
			if (dx * forward.x + dy * forward.y + dz * forward.z < -4) continue; // behind you
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d > FAR) continue;
			shown++;
			int seed = mix((int) Math.floor(s.x()) * 73856093 ^ (int) Math.floor(s.y()) * 19349663 ^ (int) Math.floor(s.z()) * 83492791);
			double grow = d <= NEAR ? 1 : Math.min(4, d / NEAR + 0.6); // small ones far away would be less than a pixel
			if (d <= NEAR) {
				runes(s, t, seed, (int) Math.round(16 * share));
				if (s.sure()) rim(s, t, share);
			}
			if (d <= MID && s.sure()) sparks(s, t, seed, (int) Math.round((d <= NEAR ? 28 : 12) * share), grow);
			strands(s, t, (int) Math.round((d <= NEAR ? 15 : 11) * Math.max(share, 0.7)), d <= NEAR ? 2.6 : d <= MID ? 4.2 : 7.5, grow);
		}
		for (Burst b : bursts) if (now - b.at() <= BURST_MS) apart(b, (now - b.at()) / 1000.0, (int) Math.round(34 * share));
		return n > 0;
	}

	// ------------------------------------------------------------------------------------------------ what there is to see

	/** Runes from around the block, slowly at first, then drawn into it; around a place that is only guessed they stay farther out. */
	private void runes(Source s, double t, int seed, int count) {
		double wide = s.sure() ? 1 : 1.9;
		int c = lighten(s.rgb(), 0.42);
		for (int i = 0; i < count; i++) {
			int h = mix(seed + i * 7919);
			double life = 1.8 + 1.0 * rnd(h), turn = t / life + rnd(mix(h + 1));
			double f = turn - Math.floor(turn);
			int r = mix(h ^ (int) (long) Math.floor(turn) * 40503);
			double pull = Math.pow(f, 1.8), keep = 1 - pull;
			double a = rnd(r) * Math.PI * 2 + pull * (rnd(mix(r + 1)) < 0.5 ? 1.5 : -1.5);
			double out = (0.85 + 0.75 * rnd(mix(r + 2))) * wide * keep + 0.06;
			double high = 0.14 + (0.35 + 1.25 * rnd(mix(r + 3))) * keep + 0.22 * Math.sin(Math.PI * f);
			double alpha = Math.min(1, f * 5) * Math.min(1, (1 - f) * 5);
			double size = (0.115 + 0.04 * rnd(mix(r + 4))) * (1 - 0.4 * pull);
			rune(s.x() + Math.cos(a) * out, s.y() + high, s.z() + Math.sin(a) * out, size, (r >>> 7) % RUNES.length, argb(0.92 * alpha, c));
		}
	}

	/** Sparks that leap from the block's top and fall back, each kind in its own shape. */
	private void sparks(Source s, double t, int seed, int count, double grow) {
		int hot = lighten(s.rgb(), 0.55);
		for (int i = 0; i < count; i++) {
			int h = mix(seed ^ 0x5bd1e995 + i * 6151);
			double life = 0.8 + 0.55 * rnd(h), turn = t / life + rnd(mix(h + 1));
			double f = turn - Math.floor(turn), at = f * life;
			int r = mix(h ^ (int) (long) Math.floor(turn) * 30011);
			double sx = (rnd(r) - 0.5) * 0.9, sz = (rnd(mix(r + 1)) - 0.5) * 0.9, rise = 1.7 + 1.5 * rnd(mix(r + 2));
			double x = s.x() + sx * (1 + 0.9 * at), z = s.z() + sz * (1 + 0.9 * at), y = s.y() + 0.03 + rise * at - 2.0 * at * at;
			double alpha = Math.min(1, f * 8) * Math.min(1, (1 - f) * 2.6);
			double size = (0.07 + 0.055 * rnd(mix(r + 3))) * grow, spin = (rnd(mix(r + 4)) - 0.5) * 7 * at;
			int c = argb(0.95 * alpha, rnd(mix(r + 5)) < 0.45 ? hot : s.rgb());
			switch (s.kind()) {
				case 2 -> cross(x, y, z, size * 1.15, Math.PI / 4 + spin * 0.4, c); // a crit
				case 3 -> { // a coin that turns over
					double edge = Math.max(0.18, Math.abs(Math.cos(at * 9 + i)));
					flat(x, y, z, size * edge, size, 0, c);
					flat(x, y, z, size * 0.45 * edge, size * 0.45, 0, argb(0.95 * alpha, 0xFFF3C0));
				}
				default -> star(x, y, z, size * 1.7, spin, c);
			}
		}
	}

	/** Four lights that run along the edge of the block's top, each with a tail: exactly this block. */
	private void rim(Source s, double t, double share) {
		int tail = share >= 1 ? 7 : 4, hot = lighten(s.rgb(), 0.75);
		for (int k = 0; k < 4; k++) for (int j = 0; j < tail; j++) {
			double q = (t * 0.42 + k * 0.25 - j * 0.017) * 4, side = q - 4 * Math.floor(q / 4), along = side - Math.floor(side) - 0.5;
			double x = 0, z = 0;
			switch ((int) side) {
				case 0 -> {
					x = along;
					z = -0.5;
				}
				case 1 -> {
					x = 0.5;
					z = along;
				}
				case 2 -> {
					x = -along;
					z = 0.5;
				}
				default -> {
					x = -0.5;
					z = -along;
				}
			}
			double left = 1 - j / (double) tail;
			flat(s.x() + x * 1.04, s.y() + 0.04, s.z() + z * 1.04, 0.022 + 0.04 * left, 0.022 + 0.04 * left, Math.PI / 4, argb(0.95 * left, j == 0 ? hot : s.rgb()));
		}
	}

	/** Two strands that wind up out of the block: thinner and brighter the higher they are, taller the farther away you stand. */
	private void strands(Source s, double t, int count, double tall, double grow) {
		double around = s.sure() ? 0.62 : 1.35;
		for (int k = 0; k < 2; k++) for (int i = 0; i < count; i++) {
			double f = i / (double) count + t * 0.2;
			f -= Math.floor(f);
			double h = f * tall, a = k * Math.PI + h * (6.6 / tall) + t * 1.2, out = around * (1 - 0.6 * f) * Math.max(1, grow * 0.7);
			double alpha = Math.min(1, f * 7) * Math.min(1, (1 - f) * 2.2);
			double size = 0.062 * (1 - 0.45 * f) * grow;
			flat(s.x() + Math.cos(a) * out, s.y() + 0.08 + h, s.z() + Math.sin(a) * out, size, size, a, argb(0.9 * alpha, lighten(s.rgb(), 0.15 + 0.55 * f)));
		}
	}

	/** The burrow is dug: its light flies apart. */
	private void apart(Burst b, double at, int count) {
		double f = at * 1000 / BURST_MS;
		for (int i = 0; i < count; i++) {
			int r = mix((int) b.at() + i * 6151);
			double a = rnd(r) * Math.PI * 2, fast = 1.2 + 3.2 * rnd(mix(r + 1)), rise = 1.0 + 3.6 * rnd(mix(r + 2));
			double way = fast * (at - 0.45 * at * at);
			star(b.x() + Math.cos(a) * way, b.y() + 0.1 + rise * at - 3.2 * at * at, b.z() + Math.sin(a) * way, (0.1 + 0.09 * rnd(mix(r + 3))) * (1 - 0.6 * f),
					at * 6 * (rnd(mix(r + 4)) - 0.5), argb(0.95 * Math.min(1, (1 - f) * 2), lighten(b.rgb(), 0.2 + 0.6 * rnd(mix(r + 5)))));
		}
	}

	// ------------------------------------------------------------------------------------------------ the shapes, facing you

	/** A rectangle turned by {@code angle}, {@code w} and {@code h} from its middle to its edges. */
	private void flat(double x, double y, double z, double w, double h, double angle, int argb) {
		double cos = Math.cos(angle), sin = Math.sin(angle);
		box(x, y, z, -w, -h, w, h, cos, sin, argb);
	}

	/** Two bars across each other. */
	private void cross(double x, double y, double z, double size, double angle, int argb) {
		flat(x, y, z, size, size * 0.27, angle, argb);
		flat(x, y, z, size * 0.27, size, angle, argb);
	}

	/** A star with four points: two slim diamonds. */
	private void star(double x, double y, double z, double size, double angle, int argb) {
		double cos = Math.cos(angle), sin = Math.sin(angle), slim = size * 0.2;
		diamond(x, y, z, size, slim, cos, sin, argb);
		diamond(x, y, z, slim, size, cos, sin, argb);
	}

	private void diamond(double x, double y, double z, double w, double h, double cos, double sin, int argb) {
		if (!room(argb)) return;
		int o = n * 4;
		corner[o] = at(x, y, z, -w, 0, cos, sin); // left, bottom, right, top: turned to the left as you see it - the side that is drawn
		corner[o + 1] = at(x, y, z, 0, -h, cos, sin);
		corner[o + 2] = at(x, y, z, w, 0, cos, sin);
		corner[o + 3] = at(x, y, z, 0, h, cos, sin);
		colour[n++] = argb;
	}

	private void rune(double x, double y, double z, double half, int which, int argb) {
		double cell = half * 2 / 5;
		for (int[] r : RUNES[which]) box(x, y, z, r[0] * cell - half, half - r[3] * cell, r[2] * cell - half, half - r[1] * cell, 1, 0, argb);
	}

	/** The rectangle from ({@code x0}, {@code y0}) to ({@code x1}, {@code y1}) in the picture's own directions around a place. */
	private void box(double x, double y, double z, double x0, double y0, double x1, double y1, double cos, double sin, int argb) {
		if (!room(argb)) return;
		int o = n * 4;
		corner[o] = at(x, y, z, x0, y0, cos, sin);
		corner[o + 1] = at(x, y, z, x1, y0, cos, sin);
		corner[o + 2] = at(x, y, z, x1, y1, cos, sin);
		corner[o + 3] = at(x, y, z, x0, y1, cos, sin);
		colour[n++] = argb;
	}

	private Vec3 at(double x, double y, double z, double a, double b, double cos, double sin) {
		double r = a * cos - b * sin, u = a * sin + b * cos;
		return new Vec3(x + rx * r + ux * u, y + ry * r + uy * u, z + rz * r + uz * u);
	}

	/** Whether another shape fits and can be seen at all. */
	private boolean room(int argb) {
		if (argb >>> 24 < 6 || n >= MOST) return false;
		if (n == colour.length) {
			int next = Math.min(MOST, n * 2);
			colour = java.util.Arrays.copyOf(colour, next);
			corner = java.util.Arrays.copyOf(corner, next * 4);
		}
		return true;
	}

	@Override
	public void emit(GizmoPrimitives p, float alpha) {
		for (int i = 0, o = 0; i < n; i++, o += 4) p.addQuad(corner[o], corner[o + 1], corner[o + 2], corner[o + 3], colour[i]);
	}

	// ------------------------------------------------------------------------------------------------ colours and chance

	/** Never fully solid: solid and clear shapes are drawn in two goes, and these belong together. */
	private static int argb(double alpha, int rgb) {
		return (int) Math.round(Math.max(0, Math.min(0.96, alpha)) * 255) << 24 | rgb & 0xFFFFFF;
	}

	private static int lighten(int rgb, double by) {
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		return (int) (r + (255 - r) * by) << 16 | (int) (g + (255 - g) * by) << 8 | (int) (b + (255 - b) * by);
	}

	private static int mix(int h) {
		h ^= h >>> 15;
		h *= 0x2c1b3c6d;
		h ^= h >>> 12;
		h *= 0x297a2d39;
		return h ^ h >>> 15;
	}

	/** 0 up to 1 from a mixed number. */
	private static double rnd(int h) {
		return (h >>> 8) / 16777216.0;
	}

	/** SkyGlass's own runes on a grid of five by five. */
	private static final int[][][] RUNES = runes(
			"##.## #.... #.##. #..#. ####.", "..#.. ..#.. ##### ..... ..#..", "#...# #...# ##.## ...#. .###.", "#.#.# #.#.. ###.# ....# #####",
			".###. .#... .#.#. ...#. #####", "#.... #.##. #..#. ####. ...#.", "###.. ..#.. #.### #.... ###..", "#.#.. #.#.. #.### #.... #.#..",
			"..### ..#.. ###.. ....# .####", "##### #...# #.#.# ..#.. ..#..", "#..## #..#. ##... .#.## .###.", "..#.. .#.#. #...# .#.#. ..#..");

	/** Each rune as a few rectangles {left, top, right, bottom}: runs of cells, as many rows deep as they go. */
	private static int[][][] runes(String... drawn) {
		int[][][] out = new int[drawn.length][][];
		for (int i = 0; i < drawn.length; i++) {
			String[] rows = drawn[i].split(" ");
			boolean[][] used = new boolean[5][5];
			List<int[]> parts = new ArrayList<>();
			for (int y = 0; y < 5; y++) for (int x = 0; x < 5; x++) {
				if (rows[y].charAt(x) != '#' || used[y][x]) continue;
				int x1 = x;
				while (x1 < 5 && rows[y].charAt(x1) == '#' && !used[y][x1]) x1++;
				int y1 = y + 1;
				down:
				while (y1 < 5) {
					for (int k = x; k < x1; k++) if (rows[y1].charAt(k) != '#' || used[y1][k]) break down;
					y1++;
				}
				for (int yy = y; yy < y1; yy++) for (int xx = x; xx < x1; xx++) used[yy][xx] = true;
				parts.add(new int[] {x, y, x1, y1});
			}
			out[i] = parts.toArray(new int[0][]);
		}
		return out;
	}
}
