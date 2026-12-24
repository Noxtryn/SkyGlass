package dev.skyglass.map;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import java.util.Arrays;

/**
 * Paints an island as it looks from above, in colours (24.12.2026). It is made from the island's ways: along every way there is ground one walks on, beside it
 * land that is darker, and then the sea, lava, rock or the sky. What the ground is like - grass, sand, stone - {@link MapSoil} knows by the area; hills have
 * a light and a dark side. What is on your floor is bright, what is above or below it pale. Pure, tested; it works on a thread of its own and keeps its
 * fields, so painting again costs no memory.
 */
final class MapGround {
	/** So many blocks to both sides of a way are ground one walks on; so far reaches the roof of a house from the ways in it. */
	static final double HALF = 6.5, ROOF = 3.6;
	/** So far above or below you something is still on your floor, and from where on it is on another one. */
	static final double FLOOR = 14, OTHER = 22;

	/** 1 on your floor, 0 on another one; {@code up}: how many blocks it is above you (or, negative, below). */
	static float near(double up) {
		return (float) Math.clamp((OTHER - Math.abs(up)) / (OTHER - FLOOR), 0, 1);
	}

	/** A square piece of an island as a picture: its north-western corner, pixels per block, pixels a side, and the height whose floor is bright. */
	record Piece(double x, double z, double scale, int size, double y) {
		/** Where a spot of the island is on the picture (0..1). */
		double u(double wx) {
			return (wx - x) * scale / size;
		}

		double v(double wz) {
			return (wz - z) * scale / size;
		}

		double blocks() {
			return size / scale;
		}

		/** Whether all of a map that shows so many blocks around a spot lies on it. */
		boolean holds(double wx, double wz, double span) {
			double half = blocks() / 2;
			return Math.max(Math.abs(wx - x - half), Math.abs(wz - z - half)) <= half - span / 2;
		}
	}

	/**
	 * The piece to paint next, null while the present one does. {@code span}: how many blocks the map shows, {@code pixels}: how wide it is on the screen;
	 * {@code blocks}: a pixel for each block instead, as on the game's own maps. It lies around you, with room to walk.
	 */
	static Piece next(Piece now, double x, double y, double z, double span, double pixels, boolean blocks) {
		int size = Math.clamp((int) Math.ceil((blocks ? span : pixels) * 1.75 / 64) * 64, 320, 1024);
		// as sharp as the screen; a very large map a little less, so that there is still room to walk
		double scale = blocks ? 1 : Math.min(pixels, size / 1.5) / span, half = size / scale / 2, room = (half - span / 2) * 0.6;
		if (now != null && now.size() == size && Math.abs(now.scale() / scale - 1) < 0.01 && Math.abs(now.y() - y) <= 4
				&& Math.abs(x - now.x() - half) <= room && Math.abs(z - now.z() - half) <= room) return null;
		return new Piece(blocks ? Math.floor(x - half) : x - half, blocks ? Math.floor(z - half) : z - half, scale, size, y);
	}

	/** What the theme says: the sky around an island (ARGB), the dark other floors sink into, and whether it is drawn in whole blocks. */
	record Look(int sky, int dark, boolean blocks) {
		static Look now() {
			if (Theme.classic()) return new Look(0xB0101010, 0x101010, true);
			int tint = Glass.lerp(0xFF000000 | Theme.tint(), 0xFF000000, 0.28f);
			return new Look(Glass.argb(Math.round(255 * Math.max(0.45f, Theme.opacity())), tint & 0xFFFFFF), tint & 0xFFFFFF, false);
		}
	}

	/**
	 * A square of points and for each of them the way whose ground is seen there: its rank (the smallest one wins: ground on your floor before ground on
	 * another one before mere land), how many points away it is, how many blocks above you, and what its ground is like (-1: nothing there).
	 */
	private static final class Field {
		int n;
		/** Its corner, points per block, and how many points the ground and the land reach. */
		double x, z;
		float s, half, reach;
		float[] rank = {}, dist = {}, up = {};
		byte[] soil = {};

		/** Fills it with all the ways, seen from the height {@code y}. */
		void read(MapData d, double x, double z, double y, float s, int n, float half, float reach) {
			this.x = x;
			this.z = z;
			this.s = s;
			this.n = n;
			this.half = half;
			this.reach = reach;
			if (rank.length != n * n) {
				rank = new float[n * n];
				dist = new float[n * n];
				up = new float[n * n];
				soil = new byte[n * n];
			}
			Arrays.fill(rank, half + reach);
			Arrays.fill(dist, reach);
			Arrays.fill(soil, (byte) -1);
			for (int i = 0, o = 0; i < d.ways.length; i += 6, o += 2) {
				way((float) (d.ways[i] - x) * s, (float) (d.ways[i + 2] - z) * s, (float) (d.ways[i + 1] - y), d.soils[o], (float) (d.ways[i + 3] - x) * s, (float) (d.ways[i + 5] - z) * s,
						(float) (d.ways[i + 4] - y), d.soils[o + 1]);
			}
		}

		/** One way: from (ax, ay) to (bx, by), {@code ah} and {@code bh} blocks above you. */
		private void way(float ax, float ay, float ah, byte as, float bx, float by, float bh, byte bs) {
			int x0 = Math.max(0, (int) Math.floor(Math.min(ax, bx) - reach)), x1 = Math.min(n - 1, (int) Math.ceil(Math.max(ax, bx) + reach));
			int y0 = Math.max(0, (int) Math.floor(Math.min(ay, by) - reach)), y1 = Math.min(n - 1, (int) Math.ceil(Math.max(ay, by) + reach));
			if (x0 > x1 || y0 > y1) return;
			float dx = bx - ax, dy = by - ay, len = dx * dx + dy * dy, tx = len == 0 ? 0 : dx / len, ty = len == 0 ? 0 : dy / len;
			for (int y = y0; y <= y1; y++) {
				float py = y + 0.5f - ay, along = py * ty;
				for (int x = x0, k = y * n + x0; x <= x1; x++, k++) {
					float px = x + 0.5f - ax, t = px * tx + along;
					t = t < 0 ? 0 : t > 1 ? 1 : t;
					float ex = px - t * dx, ey = py - t * dy, d2 = ex * ex + ey * ey, best = rank[k];
					if (d2 >= best * best) continue; // it can only be worse than what is there: so for most points, and it is quick to see
					float d = (float) Math.sqrt(d2), h = ah + (bh - ah) * t, r = d < half ? d + (1 - near(h)) * half : d + half;
					if (r >= best || d >= reach) continue;
					rank[k] = r;
					dist[k] = d;
					up[k] = h;
					soil[k] = t < 0.5f ? as : bs;
				}
			}
		}
	}

	/** The ground itself for each pixel, and the land beside it for every {@link #WIDE} blocks: that is far more of the picture, and it need not be so exact. */
	private final Field ground = new Field(), land = new Field();
	private static final int WIDE = 2;
	/** The same as {@link #ground} has them. */
	private float[] dist, up;
	private byte[] soil;
	/** The roofs: how far their nearest way is (blocks), whose house it is and which side of the roof (four numbers each house; 0: no roof). */
	private float[] roofs = {};
	private int[] roof = {};
	/** How bright the slopes are, for every {@link #STEP} blocks. */
	private float[] slope = {}, height = {}, weight = {};
	private int cells;
	/** The blocks between its points, and where it begins: always at the same places of the island, so a new picture has the same hills. */
	private static final int STEP = 4;
	private double gridX, gridZ;
	private static final MapSoil[] SOILS = MapSoil.values();

	/** What a pixel is painted with; one for all, so nothing is made anew. */
	private Piece piece;
	private int n;
	private float s, half;

	/** Paints a piece, {@code size * size} pixels (ARGB) from left to right and top to bottom. */
	void paint(MapData d, Piece p, Look look, int[] out) {
		piece = p;
		n = p.size();
		s = (float) p.scale();
		half = (float) Math.max(2.5, HALF * s);
		boolean rock = d.around != null && d.around.solid();
		double land = MapSoil.land(d.around), wild = MapSoil.coast(d.around);
		ground.read(d, p.x(), p.z(), p.y(), s, n, half, half + 1);
		dist = ground.dist;
		up = ground.up;
		soil = ground.soil;
		if (!rock) land(d, land + wild);
		if (roof.length != n * n) {
			roofs = new float[n * n];
			roof = new int[n * n];
		}
		Arrays.fill(roof, 0);
		for (int i = 0; i < d.houses.length; i++) room(d.rooms, 6 * i, d.houses[i]);
		slopes(d);
		boolean blocks = look.blocks();
		for (int y = 0, k = 0; y < n; y++) for (int x = 0; x < n; x++, k++) {
			double wx = p.x() + (x + 0.5) / s, wz = p.z() + (y + 0.5) / s;
			// how far the land reaches here; well inside the ground that does not matter
			float f = dist[k], coast = rock ? half : f < half - 1.5f * s ? 2 * half : Math.max(half, (float) (land + wild * (2 * MapSoil.noise(wx / 9, wz / 9, 61) - 1)) * s);
			float in = soil[k] < 0 ? -9 * s : coast - f;
			int beyond = in >= 0.5f ? 0 : beyond(d.around, look, wx, wz, -in / s, blocks);
			if (in <= -0.5f || blocks && in < 0) {
				out[k] = beyond;
				continue;
			}
			int c = 0xFF000000 | ground(look, k, x, y, wx, wz, in / s, rock);
			out[k] = in >= 0.5f || blocks ? c : Glass.lerp(beyond, c, in + 0.5f);
		}
		// beyond the picture its edge goes on: after a jump, until the next picture is there, nothing is to be seen there instead of streaks
		int edge = d.around == null ? look.sky() : 0xFF000000 | look.dark();
		for (int i = 0; i < n; i++) out[i] = out[n * (n - 1) + i] = out[i * n] = out[i * n + n - 1] = edge;
	}

	/** The ground at a pixel; {@code in}: how many blocks it is to where the land ends. */
	private int ground(Look look, int k, int x, int y, double wx, double wz, float in, boolean rock) {
		int off = Math.round(1.8f * s); // from one floor to another it gets dark over some blocks
		float pale = 1 - (near(k, x - off, y - off) + near(k, x + off, y - off) + near(k, x - off, y + off) + near(k, x + off, y + off) + 2 * near(up[k])) / 6, beside = MapSoil.smooth((dist[k] - half + 0.7f * s) / (1.4f * s));
		if (roof[k] != 0) return MapSoil.mix(MapSoil.roof(roof[k] >> 2, roof[k] & 3, (float) ROOF - roofs[k]), look.dark(), 0.55f * pale);
		// areas do not end along a ruler
		float ox = (MapSoil.noise(wx / 7, wz / 7, 51) - 0.5f) * 10 * s, oy = (MapSoil.noise(wx / 7, wz / 7, 52) - 0.5f) * 10 * s;
		int one = soil(k, x + ox, y + oy), two = soil(k, x + ox + 0.9f * s, y + oy + 0.7f * s);
		float px = look.blocks() ? 0 : 1 / s;
		int c = SOILS[one].at(wx, wz, px, this);
		if (two != one) c = MapSoil.mix(c, SOILS[two].at(wx, wz, px, this), 0.5f);
		c = MapSoil.light(c, slope(wx, wz));
		c = MapSoil.light(c, -0.2f * beside);
		int back = Math.round(1.3f * s), from = x < back || y < back ? k : k - back * n - back; // a house throws a shadow
		if (roof[from] != 0) c = MapSoil.light(c, -0.3f);
		if (in < 1.4f) c = MapSoil.light(c, (rock ? -0.18f : -0.34f) * (1 - in / 1.4f)); // where it ends it falls off
		return MapSoil.mix(c, look.dark(), (0.55f - 0.2f * beside) * pale);
	}

	private float near(int k, int x, int y) {
		int i = Math.clamp(y, 0, n - 1) * n + Math.clamp(x, 0, n - 1);
		return near(up[soil[i] < 0 ? k : i]);
	}

	private int soil(int k, float x, float y) {
		int i = Math.clamp((int) y, 0, n - 1) * n + Math.clamp((int) x, 0, n - 1);
		return soil[i] < 0 ? soil[k] : soil[i];
	}

	/** What lies around the land, {@code off} blocks from it. */
	private static int beyond(MapSoil around, Look look, double wx, double wz, float off, boolean blocks) {
		if (around == null) return look.sky();
		int c = around.at(wx, wz, 0, null);
		if (around.solid()) c = MapSoil.light(c, -0.52f - 0.2f * Math.clamp(1 - off / 2.5f, 0f, 1f));
		else c = MapSoil.light(c, 0.24f * MapSoil.smooth(1 - off / 5) + (off < 0.8f ? 0.2f : 0)); // shallow, and the surf
		return 0xFF000000 | c;
	}

	/** How many blocks it is from a spot of the island to the nearest way (as far as the picture knows). */
	float way(double wx, double wz) {
		int x = (int) Math.floor((wx - piece.x()) * s), y = (int) Math.floor((wz - piece.z()) * s);
		return x < 0 || y < 0 || x >= n || y >= n ? 99 : dist[y * n + x] / s;
	}

	/** The land beside the ground, so many blocks wide: from its own coarse field into the pixels that are not ground. */
	private void land(MapData d, double wide) {
		int m = (int) Math.ceil(n / s / WIDE) + 3;
		double x = (Math.floor(piece.x() / WIDE) - 1) * WIDE, z = (Math.floor(piece.z() / WIDE) - 1) * WIDE;
		land.read(d, x, z, piece.y(), 1f / WIDE, m, (float) HALF / WIDE, (float) wide / WIDE + 1);
		for (int py = 0, k = 0; py < n; py++) for (int px = 0; px < n; px++, k++) {
			if (soil[k] >= 0) continue;
			float gx = (float) (piece.x() + (px + 0.5) / s - x) / WIDE - 0.5f, gy = (float) (piece.z() + (py + 0.5) / s - z) / WIDE - 0.5f;
			int ix = (int) gx, iy = (int) gy, i = iy * m + ix, near = (gy - iy < 0.5f ? i : i + m) + (gx - ix < 0.5f ? 0 : 1);
			if (land.soil[near] < 0) continue;
			float fx = gx - ix, fy = gy - iy;
			float[] f = land.dist;
			dist[k] = Math.max(half, ((f[i] * (1 - fx) + f[i + 1] * fx) * (1 - fy) + (f[i + m] * (1 - fx) + f[i + m + 1] * fx) * fy) * WIDE * s);
			up[k] = land.up[near];
			soil[k] = land.soil[near];
		}
	}

	/** A way inside a house: the roof reaches so far beyond it to all four sides, as houses do. */
	private void room(float[] at, int i, int house) {
		float ax = (float) (at[i] - piece.x()) * s, ay = (float) (at[i + 2] - piece.z()) * s, bx = (float) (at[i + 3] - piece.x()) * s, by = (float) (at[i + 5] - piece.z()) * s;
		float reach = (float) ROOF * s, dx = bx - ax, dy = by - ay, len = dx * dx + dy * dy, h = (at[i + 1] + at[i + 4]) / 2 - (float) piece.y();
		int x0 = Math.max(0, (int) Math.floor(Math.min(ax, bx) - reach)), x1 = Math.min(n - 1, (int) Math.ceil(Math.max(ax, bx) + reach));
		int y0 = Math.max(0, (int) Math.floor(Math.min(ay, by) - reach)), y1 = Math.min(n - 1, (int) Math.ceil(Math.max(ay, by) + reach));
		for (int y = y0; y <= y1; y++) for (int x = x0, k = y * n + x0; x <= x1; x++, k++) {
			float px = x + 0.5f - ax, py = y + 0.5f - ay, t = len == 0 ? 0 : Math.clamp((px * dx + py * dy) / len, 0f, 1f), ex = px - t * dx, ey = py - t * dy;
			float d = Math.max(Math.abs(ex), Math.abs(ey)) / s;
			if (d >= ROOF || roof[k] != 0 && roofs[k] <= d || soil[k] < 0 || Math.abs(up[k] - h) > 9) continue; // not over another floor
			roofs[k] = d;
			roof[k] = (house & 0x3FFFFF | 1) << 2 | (Math.abs(ex) > Math.abs(ey) ? ex < 0 ? 1 : 3 : ey < 0 ? 0 : 2);
		}
	}

	/** The hills: how high the land is every few blocks, evened out, and how much light falls on it - it comes from the north-west. */
	private void slopes(MapData d) {
		cells = (int) Math.ceil(n / s / STEP) + 4;
		gridX = (Math.floor(piece.x() / STEP) - 1) * STEP;
		gridZ = (Math.floor(piece.z() / STEP) - 1) * STEP;
		if (slope.length != cells * cells) {
			slope = new float[cells * cells];
			height = new float[cells * cells];
			weight = new float[cells * cells];
		}
		Arrays.fill(height, 0);
		Arrays.fill(weight, 0);
		int far = 4;
		for (int i = 0; i < d.ways.length; i += 3) {
			float gx = (float) (d.ways[i] - gridX) / STEP, gy = (float) (d.ways[i + 2] - gridZ) / STEP, h = (float) (d.ways[i + 1] - piece.y());
			int x0 = Math.max(0, (int) Math.ceil(gx - far)), x1 = Math.min(cells - 1, (int) Math.floor(gx + far)), y0 = Math.max(0, (int) Math.ceil(gy - far)), y1 = Math.min(cells - 1, (int) Math.floor(gy + far));
			float much = 0.02f + near(h);
			for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
				float w = 1 - ((x - gx) * (x - gx) + (y - gy) * (y - gy)) / (far * far);
				if (w <= 0) continue;
				w *= w * much;
				height[y * cells + x] += w * h;
				weight[y * cells + x] += w;
			}
		}
		for (int k = 0; k < cells * cells; k++) height[k] = weight[k] > 0 ? height[k] / weight[k] : Float.NaN;
		for (int y = 0; y < cells; y++) for (int x = 0; x < cells; x++) {
			float up = rise(x, y, 1, 0) + rise(x, y, 0, 1);
			slope[y * cells + x] = up > 0 ? Math.min(0.24f, up * 0.34f) : Math.max(-0.34f, up * 0.42f);
		}
	}

	/** By how much the land rises per block at a point of that grid, in one direction. */
	private float rise(int x, int y, int dx, int dy) {
		float here = height[y * cells + x], a = high(x - dx, y - dy, here), b = high(x + dx, y + dy, here);
		return Float.isNaN(here) ? 0 : (b - a) / (2 * STEP);
	}

	private float high(int x, int y, float here) {
		if (x < 0 || y < 0 || x >= cells || y >= cells) return here;
		float h = height[y * cells + x];
		return Float.isNaN(h) ? here : h;
	}

	private float slope(double wx, double wz) {
		float gx = (float) (wx - gridX) / STEP, gy = (float) (wz - gridZ) / STEP;
		int ix = (int) gx, iy = (int) gy, k = iy * cells + ix;
		float fx = gx - ix, fy = gy - iy;
		return (slope[k] * (1 - fx) + slope[k + 1] * fx) * (1 - fy) + (slope[k + cells] * (1 - fx) + slope[k + cells + 1] * fx) * fy;
	}
}
