package dev.skyglass.map;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import java.util.Arrays;
import java.util.function.LongFunction;

/**
 * The ground of the maps (24.12.2026): the real blocks as one sees them from straight above, a pixel for each of them ({@link BlockGround}) - and where you
 * have not been yet only how the land lies, dark, as far as the island's ways tell of it. Pure, tested; it works on the maps' own thread and keeps its fields,
 * so painting again costs no memory.
 */
final class MapGround {
	/** So far above or below you something is still on your floor, and from where on it is on another one. */
	static final double FLOOR = 14, OTHER = 22;
	/** So many blocks to both sides of a way there is ground for certain, and so far there may be some. */
	private static final float WAY = 6.5f, LAND = 11;

	/** 1 on your floor, 0 on another one; {@code up}: how many blocks it is above you (or, negative, below). */
	static float near(double up) {
		return (float) Math.clamp((OTHER - Math.abs(up)) / (OTHER - FLOOR), 0, 1);
	}

	/**
	 * Where the world is cut open: nothing as high as {@code cut} is seen, only what lies around the height {@code y} and below it. With a spot (x, z) it is the
	 * cave there, and nothing else; without one (NaN) everything at this height.
	 */
	record Eye(double x, double y, double z, double cut) {
		/** Cut open at a height, over a head there. */
		Eye(double y) {
			this(Double.NaN, y, Double.NaN, y + 3);
		}

		boolean cave() {
			return !Double.isNaN(x);
		}
	}

	/** A piece of an island as a picture, a pixel for each block: its north-western block, how many there are, and where it is cut open (null: seen from the sky). */
	record Piece(int x, int z, int wide, int high, Eye eye) {
		/** Where a spot of the island is on the picture (0..1). */
		double u(double wx) {
			return (wx - x) / wide;
		}

		double v(double wz) {
			return (wz - z) / high;
		}

		/** Whether all of a map that shows so many blocks around a spot lies on it. */
		boolean holds(double wx, double wz, double span) {
			return Math.abs(wx - x - wide / 2.0) <= (wide - span) / 2 && Math.abs(wz - z - high / 2.0) <= (high - span) / 2;
		}
	}

	/** The piece a small map needs that shows so many blocks around you; null while the present one does. There is room to walk on it. */
	static Piece next(Piece now, double x, double z, double span, Eye eye) {
		int size = Math.clamp((int) Math.ceil(span * 1.75 / 64) * 64, 256, 1024);
		if (now != null && now.wide() >= size && alike(now.eye(), eye) && now.holds(x, z, span + (now.wide() - span) * 0.4)) return null;
		return new Piece((int) Math.floor(x) - size / 2, (int) Math.floor(z) - size / 2, size, size, eye);
	}

	/** Whether two eyes see nearly the same: some steps up or down in one cave. */
	private static boolean alike(Eye a, Eye b) {
		return a == null || b == null ? a == b : a.cut() == b.cut() && Math.abs(a.y() - b.y()) <= 3;
	}

	/** What the theme says: the sky around an island (ARGB), and the dark that rock and unknown land are made of. */
	record Look(int sky, int dark) {
		static Look now() {
			if (Theme.classic()) return new Look(0xB0101010, 0x101010);
			int tint = Glass.lerp(0xFF000000 | Theme.tint(), 0xFF000000, 0.28f);
			return new Look(Glass.argb(Math.round(255 * Math.max(0.45f, Theme.opacity())), tint & 0xFFFFFF), tint & 0xFFFFFF);
		}

		/** The same for a window: nothing shines through its sky. */
		Look solid() {
			return new Look(0xFF000000 | sky, dark);
		}

		/** What is cut through, and what is not open to where you are. */
		int rock() {
			return Glass.lerp(0xFF000000 | dark, 0xFF000000, 0.35f);
		}

		/** What lies around an island: the sky; around a cave there is nothing but rock. */
		int around(Eye eye) {
			return eye != null && eye.cave() ? rock() : sky;
		}

		/** Land nobody has seen yet. */
		private int land(float much) {
			return Glass.lerp(0xFF000000 | dark, 0xFF8FA8D8, much);
		}
	}

	private final BlockGround blocks = new BlockGround();
	/** How far it is from each pixel to the nearest way, times itself. */
	private float[] far = {};

	/** Paints a piece, {@code wide * high} pixels (ARGB) from left to right and top to bottom. {@code seen}: the chunks that are known. */
	void paint(MapData d, LongFunction<BlockTile> seen, Piece p, Look look, int[] out) {
		if (!blocks.take(seen, p)) land(d, p, look, out);
		blocks.paint(look, out);
		// beyond the picture its edge goes on: after a jump, until the next one is there, nothing is to be seen there instead of streaks
		int edge = look.around(p.eye()), n = p.wide(), high = p.high();
		for (int i = 0; i < n; i++) out[i] = out[n * (high - 1) + i] = edge;
		for (int i = 0; i < high; i++) out[i * n] = out[i * n + n - 1] = edge;
	}

	/** The land along the ways: all of them, or in a cave those on your floor. */
	private void land(MapData d, Piece p, Look look, int[] out) {
		int size = p.wide() * p.high();
		if (far.length < size) far = new float[size];
		Arrays.fill(far, 0, size, LAND * LAND);
		float[] w = d.ways;
		for (int i = 0; i < w.length; i += 6) {
			if (p.eye() == null || Math.max(near(w[i + 1] - p.eye().y()), near(w[i + 4] - p.eye().y())) > 0) way(p, w[i] - p.x(), w[i + 2] - p.z(), w[i + 3] - p.x(), w[i + 5] - p.z());
		}
		int none = look.around(p.eye()), way = look.land(0.21f), land = look.land(0.1f);
		for (int i = 0; i < size; i++) out[i] = far[i] >= LAND * LAND ? none : far[i] >= WAY * WAY ? land : way;
	}

	private void way(Piece p, float ax, float ay, float bx, float by) {
		int x0 = Math.max(0, (int) (Math.min(ax, bx) - LAND)), x1 = Math.min(p.wide() - 1, (int) (Math.max(ax, bx) + LAND));
		int y0 = Math.max(0, (int) (Math.min(ay, by) - LAND)), y1 = Math.min(p.high() - 1, (int) (Math.max(ay, by) + LAND));
		float dx = bx - ax, dy = by - ay, len = dx * dx + dy * dy, tx = len == 0 ? 0 : dx / len, ty = len == 0 ? 0 : dy / len;
		for (int y = y0; y <= y1; y++) {
			float py = y + 0.5f - ay;
			for (int x = x0, k = y * p.wide() + x0; x <= x1; x++, k++) {
				float px = x + 0.5f - ax, t = px * tx + py * ty;
				t = t < 0 ? 0 : t > 1 ? 1 : t;
				float ex = px - t * dx, ey = py - t * dy, d = ex * ex + ey * ey;
				if (d < far[k]) far[k] = d;
			}
		}
	}
}
