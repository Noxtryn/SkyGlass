package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

/**
 * Drawing helpers for the "glassy rounded" look: anti-aliased rounded rectangles, frosted panels, soft shadows,
 * pills and buttons. Everything is built from plain rectangles; a card's rectangles go to the game as one GUI element (QuadBatch).
 */
public final class Glass {
	private Glass() {
	}

	// ---------------------------------------------------------------- colour helpers ---------------------------

	public static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}

	public static int mulAlpha(int color, float f) {
		int a = Math.round((color >>> 24) * f);
		return (Math.max(0, Math.min(255, a)) << 24) | (color & 0xFFFFFF);
	}

	public static int lerp(int c1, int c2, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int a = (int) (((c1 >>> 24) & 0xFF) * (1 - t) + ((c2 >>> 24) & 0xFF) * t);
		int r = (int) (((c1 >> 16) & 0xFF) * (1 - t) + ((c2 >> 16) & 0xFF) * t);
		int g = (int) (((c1 >> 8) & 0xFF) * (1 - t) + ((c2 >> 8) & 0xFF) * t);
		int b = (int) ((c1 & 0xFF) * (1 - t) + (c2 & 0xFF) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** Mix a colour towards white. */
	public static int lighten(int rgb, float t) {
		return lerp(0xFF000000 | rgb, 0xFFFFFFFF, t) & 0xFFFFFF;
	}

	// ---------------------------------------------------------------- primitives -------------------------------

	// A card is one GUI element: what is drawn between begin and end is collected and handed over in one go (see QuadBatch).
	private static final QuadBatch.Builder BATCH = new QuadBatch.Builder();
	private static int depth;

	/** Starts collecting rectangles (calls nest). Nothing else - no text, no item - may be drawn before the matching {@link #end}. */
	public static void begin() {
		if (depth++ == 0) BATCH.clear();
	}

	/** Drops an open batch (something threw between begin and end): what comes next is drawn normally again. */
	public static void abort() {
		depth = 0;
		BATCH.clear();
	}

	/** Ends collecting; the outermost end hands everything to the game as one element. */
	public static void end(GuiGraphicsExtractor g) {
		if (depth > 0 && --depth == 0) BATCH.submit(g);
	}

	/** Draws something that keeps its colours in the light mode (a picture of the HUD), also inside an open batch. */
	public static void asIs(GuiGraphicsExtractor g, Runnable shapes) {
		if (!Tone.light()) {
			shapes.run();
			return;
		}
		if (depth > 0) BATCH.submit(g);
		Tone.pause();
		begin();
		try {
			shapes.run();
			BATCH.submit(g);
		} finally {
			end(g);
			Tone.resume();
		}
	}

	/** A plain rectangle, into the open batch when there is one. */
	public static void rect(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (depth > 0) BATCH.add(x0, y0, x1, y1, color, color);
		else g.fill(x0, y0, x1, y1, color);
	}

	/** Any four-cornered shape (corners in order around it, a colour each) - for rings and arcs; into the open batch, else on its own. */
	public static void quad(GuiGraphicsExtractor g, float ax, float ay, int ac, float bx, float by, int bc, float cx, float cy, int cc, float dx, float dy, int dc) {
		begin();
		try {
			BATCH.quad(ax, ay, ac, bx, by, bc, cx, cy, cc, dx, dy, dc);
		} finally {
			end(g);
		}
	}

	/** A rectangle with a vertical gradient, into the open batch when there is one. */
	public static void grad(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int top, int bottom) {
		if (depth > 0) BATCH.add(x0, y0, x1, y1, top, bottom);
		else g.fillGradient(x0, y0, x1, y1, top, bottom);
	}

	/** Whether a GUI-space rectangle can reach the screen after the current pose and clip. */
	public static boolean visible(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		return QuadBatch.visible(g, new ScreenRectangle(x, y, w, h).transformMaxBounds(g.pose()));
	}

	/** Solid anti-aliased rounded rectangle. */
	public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		round(g, x, y, w, h, r, color, color);
	}

	/** Anti-aliased rounded rectangle with a vertical gradient from {@code top} to {@code bottom}. */
	public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int top, int bottom) {
		if (w <= 0 || h <= 0) return;
		begin();
		try {
			roundRows(g, x, y, w, h, Theme.r(r), top, bottom); // the theme decides how round corners are
		} finally {
			end(g);
		}
	}

	/** The rounded rectangle: square ones as plain rectangles, round ones as a sharp vector shape (2.1). */
	private static void roundRows(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int top, int bottom) {
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		if (r == 0) {
			if (top == bottom) rect(g, x, y, x + w, y + h, top);
			else grad(g, x, y, x + w, y + h, top, bottom);
			return;
		}
		if (top == bottom) shape(g, x, y, w, h, r, (px, py) -> top);
		else shape(g, x, y, w, h, r, (px, py) -> lerp(top, bottom, (py - y) / h));
	}

	/** One pixel rounded outline. */
	public static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		if (w <= 1 || h <= 1 || (color >>> 24) == 0) return;
		begin();
		try {
			outlineRows(g, x, y, w, h, Theme.r(r), color);
		} finally {
			end(g);
		}
	}

	private static void outlineRows(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		if (Theme.plain()) { // a plain frame, one GUI pixel
			rect(g, x, y, x + w, y + 1, color);
			rect(g, x, y + h - 1, x + w, y + h, color);
			rect(g, x, y + 1, x + 1, y + h - 1, color);
			rect(g, x + w - 1, y + 1, x + w, y + h - 1, color);
			return;
		}
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		stroke(g, x, y, w, h, r, (px, py) -> color); // 2.1: a fine line at the screen's resolution
	}

	/** Soft drop shadow: a shade under the shape that fades out over {@code spread} pixels around it (lighter or none, as the theme wants). */
	public static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int spread, int alpha) {
		shade(g, x, y, w, h, r, spread, Math.round(alpha * Theme.shadow()));
	}

	private static void shade(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int spread, int alpha) {
		if (alpha <= 0 || w <= 0 || h <= 0) return;
		int a = Math.round(alpha * 0.55f);
		if (a <= 0) return;
		int shade = argb(a, 0x000000);
		begin();
		try {
			float sy = y + 1.5f, rr = Math.max(0, Math.min(r, Math.min(w, h) / 2));
			int n = segs(rr + spread, hp());
			band(x, sy, w, h, rr, n, 0f, 1f, spread * 1.6f, 0f, (px, py) -> shade); // fades out, a little wider than it used to be
			shape(g, x, sy, w, h, rr, (px, py) -> shade);
		} finally {
			end(g);
		}
	}

	// ---------------------------------------------------------------- sharp shapes (2.1) ----------------------

	/*
	 * 2.1 (asked for: "2k, really glassy"): rounded shapes are no longer built row by row from GUI pixels - at GUI scale 3 or 4 one of those
	 * is a block of 9 or 16 screen pixels, so corners looked stepped. They are drawn as vector shapes now: the corners from as many
	 * points as the screen needs, and every edge with a soft rim one screen pixel wide (anti-aliasing at the real resolution). Outlines
	 * are a fine line two screen pixels thick. Still only quads in the open batch: one GUI element per card as before.
	 */

	/** A colour at a spot of a shape (GUI coordinates). */
	@FunctionalInterface
	public interface Paint {
		int at(float px, float py);
	}

	/** One screen pixel in GUI pixels. */
	public static float hp() {
		double s = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
		return s <= 0 ? 1f : (float) (1.0 / s);
	}

	private static final float[][] COS = new float[33][], SIN = new float[33][], DIRECTIONS = new float[33][];

	/** Points per corner for a radius: enough that the arc is round on the screen, few for small ones. */
	private static int segs(float r, float hp) {
		float rp = r / hp; // the radius in screen pixels
		return Math.max(2, Math.min(32, (int) Math.ceil(Math.sqrt(rp) * 2.2f)));
	}

	private static float[] cos(int n) {
		if (COS[n] == null) {
			float[] c = new float[n + 1], s = new float[n + 1];
			for (int i = 0; i <= n; i++) {
				double a = Math.PI / 2 * i / n;
				c[i] = (float) Math.cos(a);
				s[i] = (float) Math.sin(a);
			}
			SIN[n] = s;
			COS[n] = c;
		}
		return COS[n];
	}

	/** Precomputed outward directions, in the same corner and vertex order as the rounded outline. */
	private static float[] directions(int n) {
		if (DIRECTIONS[n] == null) {
			float[] c = cos(n), sin = SIN[n];
			float[] points = new float[8 * (n + 1)];
			int k = 0;
			for (int q = 0; q < 4; q++) {
				for (int i = 0; i <= n; i++) {
					switch (q) {
						case 0 -> { points[k++] = -c[i]; points[k++] = -sin[i]; }
						case 1 -> { points[k++] = sin[i]; points[k++] = -c[i]; }
						case 2 -> { points[k++] = c[i]; points[k++] = sin[i]; }
						default -> { points[k++] = -sin[i]; points[k++] = c[i]; }
					}
				}
			}
			DIRECTIONS[n] = points;
		}
		return DIRECTIONS[n];
	}

	/** The outline grown by o, clockwise from the left end of the top-left corner. */
	private static int ring(float x, float y, float w, float h, float r, float o, int n, float[] out) {
		float[] unit = directions(n);
		float rr = Math.max(0f, r + o);
		int k = 0;
		for (int q = 0; q < 4; q++) {
			float cx = q == 0 || q == 3 ? x + r : x + w - r;
			float cy = q < 2 ? y + r : y + h - r;
			for (int i = 0; i <= n; i++) {
				out[k] = cx + unit[k] * rr;
				k++;
				out[k] = cy + unit[k] * rr;
				k++;
			}
		}
		return k / 2;
	}

	/** Borrowed only for a synchronous geometry calculation; nested paint callbacks get their own arrays. */
	private static final class Scratch {
		float[] xs = new float[72], ts = new float[72];
		final float[] ra = new float[8 * 33], rb = new float[8 * 33];
		int[] side = new int[33];
		void slices(int size) {
			if (size > xs.length) {
				xs = new float[size];
				ts = new float[size];
			}
		}
	}

	private static final ArrayDeque<Scratch> SCRATCH = new ArrayDeque<>();
	private static Scratch scratch() {
		Scratch s = SCRATCH.pollLast();
		return s == null ? new Scratch() : s;
	}
	private static void release(Scratch s) {
		if (s.xs.length <= 512 && SCRATCH.size() < 4) SCRATCH.addLast(s);
	}

	/** A band between the outline grown by oa (colour alpha fa) and by ob (alpha fb). */
	private static void band(float x, float y, float w, float h, float r, int n, float oa, float fa, float ob, float fb, Paint p) {
		Scratch work = scratch();
		try {
			float[] ra = work.ra, rb = work.rb;
			int m = ring(x, y, w, h, r, oa, n, ra);
			ring(x, y, w, h, r, ob, n, rb);
			if (m == 0) return;
			int a0 = mulAlpha(p.at(ra[0], ra[1]), fa), d0 = mulAlpha(p.at(rb[0], rb[1]), fb), a = a0, d = d0; // each corner's colour is worked out once, for both pieces that meet there
			for (int k = 0; k < m; k++) {
				int j = (k + 1) % m;
				float ax = ra[k * 2], ay = ra[k * 2 + 1], bx = ra[j * 2], by = ra[j * 2 + 1];
				float cx = rb[j * 2], cy = rb[j * 2 + 1], dx = rb[k * 2], dy = rb[k * 2 + 1];
				if (ax == bx && ay == by && cx == dx && cy == dy) continue;
				int b = j == 0 ? a0 : mulAlpha(p.at(bx, by), fa), c = j == 0 ? d0 : mulAlpha(p.at(cx, cy), fb);
				BATCH.quad(ax, ay, a, bx, by, b, cx, cy, c, dx, dy, d);
				a = b;
				d = c;
			}
		} finally {
			release(work);
		}
	}

	/**
	 * A filled rounded rectangle, painted by {@code p}, with a soft rim of one screen pixel: the inside in vertical slices (so a colour
	 * that changes from left to right is exact, also at the {@code stops} given), the rim around it.
	 */
	public static void shape(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, Paint p, float... stops) {
		if (w <= 0 || h <= 0) return;
		begin();
		try {
			if (Theme.plain()) { // square, and its edges where they are
				BATCH.quad(x, y, p.at(x, y), x, y + h, p.at(x, y + h), x + w, y + h, p.at(x + w, y + h), x + w, y, p.at(x + w, y));
				return;
			}
			float hp = hp(), e = hp * 0.5f;
			r = Math.max(0f, Math.min(r, Math.min(w, h) / 2));
			float ix = x + e, iy = y + e, iw = w - hp, ih = h - hp, ir = Math.max(0f, r - e);
			if (iw <= 0 || ih <= 0) {
				BATCH.quad(x, y, p.at(x, y), x, y + h, p.at(x, y + h), x + w, y + h, p.at(x + w, y + h), x + w, y, p.at(x + w, y));
				return;
			}
			int n = segs(r, hp);
			float[] c = cos(n), s = SIN[n];
			// the slices: the top-left corner's points, the stops in between, the top-right corner's points
			Scratch work = scratch();
			try {
				work.slices(2 * (n + 1) + stops.length);
				float[] xs = work.xs, ts = work.ts;
				int m = 0;
				for (int i = 0; i <= n; i++) { // left end of the corner first
					xs[m] = ix + ir - c[i] * ir;
					ts[m++] = iy + ir - s[i] * ir;
				}
				for (float sx : stops) {
					if (sx > ix + ir && sx < ix + iw - ir) {
						xs[m] = sx;
						ts[m++] = iy;
					}
				}
				for (int i = 0; i <= n; i++) {
					xs[m] = ix + iw - ir + s[i] * ir;
					ts[m++] = iy + ir - c[i] * ir;
				}
				if (stops.length > 1) sortSlices(xs, ts, m);
				float bottom = iy + ih + iy; // the bottom of a slice mirrors its top
				for (int k = 0; k + 1 < m; k++) {
					float x0 = xs[k], x1 = xs[k + 1];
					if (x1 - x0 < 1e-4f) continue;
					float t0 = ts[k], t1 = ts[k + 1], b0 = bottom - t0, b1 = bottom - t1;
					BATCH.quad(x0, t0, p.at(x0, t0), x0, b0, p.at(x0, b0), x1, b1, p.at(x1, b1), x1, t1, p.at(x1, t1));
				}
			} finally {
				release(work);
			}
			band(ix, iy, iw, ih, ir, n, 0f, 1f, hp, 0f, p); // the soft rim
		} finally {
			end(g);
		}
	}

	/**
	 * A filled rounded rectangle whose colour changes both ways (25.12.2026): painted on a grid of {@code cols} by {@code rows} fields, for light that
	 * falls on glass from one spot. {@link #shape} only knows the colour at the top and the bottom of a slice.
	 */
	public static void field(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int cols, int rows, Paint p) {
		field(g, x, y, w, h, r, cols, rows, 32, p);
	}

	/** The same for the small ones a grid has hundreds of: its corners from three points each, a third of the geometry. */
	public static void small(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int cols, int rows, Paint p) {
		field(g, x, y, w, h, r, cols, rows, 3, p);
	}

	private static void field(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int cols, int rows, int corner, Paint p) {
		if (w <= 0 || h <= 0) return;
		begin();
		try {
			float hp = hp(), e = hp * 0.5f;
			r = Theme.plain() ? 0 : Math.max(0f, Math.min(r, Math.min(w, h) / 2));
			float ix = x + e, iy = y + e, iw = w - hp, ih = h - hp, ir = Math.max(0f, r - e);
			if (iw <= 0 || ih <= 0) return;
			int n = Math.min(corner, segs(r, hp));
			float[] c = cos(n), s = SIN[n];
			Scratch work = scratch();
			try {
				work.slices(2 * (n + 1) + cols);
				float[] xs = work.xs, ts = work.ts;
				int m = 0;
				for (int i = 0; i <= n; i++) {
					xs[m] = ix + ir - c[i] * ir;
					ts[m++] = iy + ir - s[i] * ir;
				}
				for (int i = 1; i < cols; i++) {
					float sx = ix + iw * i / cols;
					if (sx > ix + ir && sx < ix + iw - ir) {
						xs[m] = sx;
						ts[m++] = iy;
					}
				}
				for (int i = 0; i <= n; i++) {
					xs[m] = ix + iw - ir + s[i] * ir;
					ts[m++] = iy + ir - c[i] * ir;
				}
				float both = iy + ih + iy;
				if (rows >= work.side.length) work.side = new int[rows + 1];
				int[] side = work.side; // the colours down a slice's right side are those of the next one's left
				int known = -1;
				for (int k = 0; k + 1 < m; k++) {
					float x0 = xs[k], x1 = xs[k + 1];
					if (x1 - x0 < 1e-4f) continue;
					float t0 = ts[k], t1 = ts[k + 1], h0 = both - 2 * t0, h1 = both - 2 * t1;
					if (known != k) {
						side[0] = p.at(x0, t0);
						for (int j = 0; j < rows; j++) side[j + 1] = p.at(x0, t0 + h0 * (j + 1) / rows);
					}
					int la = side[0], ra = p.at(x1, t1);
					side[0] = ra;
					for (int j = 0; j < rows; j++) {
						float a0 = t0 + h0 * j / rows, a1 = t1 + h1 * j / rows, b0 = t0 + h0 * (j + 1) / rows, b1 = t1 + h1 * (j + 1) / rows;
						int lb = side[j + 1], rb = p.at(x1, b1);
						BATCH.quad(x0, a0, la, x0, b0, lb, x1, b1, rb, x1, a1, ra);
						la = lb;
						side[j + 1] = ra = rb;
					}
					known = k + 1;
				}
			} finally {
				release(work);
			}
			band(ix, iy, iw, ih, ir, n, 0f, 1f, hp, 0f, p);
		} finally {
			end(g);
		}
	}

	/** Light around a shape in a colour of its own, bright at the edge and gone after {@code spread} pixels ({@link #shadow} is the dark one). */
	public static void halo(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float spread, Paint p) {
		if (w <= 0 || h <= 0 || spread <= 0 || Theme.classic()) return;
		begin();
		try {
			float rr = Math.max(0, Math.min(r, Math.min(w, h) / 2));
			int n = segs(rr + spread, hp());
			band(x, y, w, h, rr, n, 0f, 1f, spread * 0.3f, 0.46f, p); // falls off quickly at first, then slowly: a straight ramp looks like a frame
			band(x, y, w, h, rr, n, spread * 0.3f, 0.46f, spread * 0.6f, 0.15f, p);
			band(x, y, w, h, rr, n, spread * 0.6f, 0.15f, spread, 0f, p);
		} finally {
			end(g);
		}
	}

	private static final Map<Object, QuadBatch.Mesh> KEPT = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Object, QuadBatch.Mesh> eldest) {
			return size() > 256;
		}
	};
	private static final QuadBatch.Mesh NOTHING = new QuadBatch.Mesh(new float[0], new int[0], 0, 0, 0, 0);

	/**
	 * Shows at (x, y) what {@code draw} draws around (0, 0), drawn once for this {@code key} - a record of everything it depends on, the size of a pixel
	 * ({@link #hp}) too.
	 */
	public static void kept(GuiGraphicsExtractor g, Object key, float x, float y, Runnable draw) {
		if (key == null) { // it is moving: built for this frame only
			stamp(g, mesh(draw), x, y);
			return;
		}
		QuadBatch.Mesh m = KEPT.get(key);
		if (m == null) {
			m = mesh(draw);
			KEPT.put(key, m = m == null ? NOTHING : m);
		}
		stamp(g, m, x, y);
	}

	/** Collects what {@code draw} draws as geometry of its own, without showing it: for {@link #stamp}. Null: nothing was drawn. */
	public static QuadBatch.Mesh mesh(Runnable draw) {
		begin();
		int from = BATCH.count();
		float[] reach = BATCH.reach();
		try {
			draw.run();
			return BATCH.count() == from ? null : BATCH.snapshot(from);
		} finally {
			BATCH.cut(from, reach);
			if (depth > 0) depth--;
		}
	}

	/** Shows such geometry at that spot. */
	public static void stamp(GuiGraphicsExtractor g, QuadBatch.Mesh mesh, float x, float y) {
		if (mesh == null) return;
		begin();
		try {
			if (x == 0 && y == 0) BATCH.append(mesh);
			else BATCH.append(mesh, x, y);
		} finally {
			end(g);
		}
	}

	/**
	 * (2.4) A ring around (cx, cy) from {@code rIn} to {@code rOut}, soft on its outer edge - around a square picture it covers the
	 * corners, so a player's face looks round (the profile circle of the settings).
	 */
	private static final float[][] CIRCLE = new float[129][];

	private static float[] circle(int n) {
		if (CIRCLE[n] == null) {
			float[] points = new float[2 * (n + 1)];
			for (int i = 0; i <= n; i++) {
				double a = Math.PI * 2 * i / n;
				points[2 * i] = (float) Math.cos(a);
				points[2 * i + 1] = (float) Math.sin(a);
			}
			CIRCLE[n] = points;
		}
		return CIRCLE[n];
	}

	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float rIn, float rOut, int color) {
		begin();
		try {
			float hp = hp();
			int n = Math.max(32, Math.min(128, (int) (rOut / hp)));
			int clear = color & 0xFFFFFF;
			float[] points = circle(n);
			for (int i = 0; i < n; i++) {
				float c0 = points[2 * i], s0 = points[2 * i + 1], c1 = points[2 * i + 2], s1 = points[2 * i + 3];
				BATCH.quad(cx + c0 * rIn, cy + s0 * rIn, color, cx + c1 * rIn, cy + s1 * rIn, color, cx + c1 * rOut, cy + s1 * rOut, color, cx + c0 * rOut, cy + s0 * rOut, color);
				float ro = rOut + hp;
				BATCH.quad(cx + c0 * rOut, cy + s0 * rOut, color, cx + c1 * rOut, cy + s1 * rOut, color, cx + c1 * ro, cy + s1 * ro, clear, cx + c0 * ro, cy + s0 * ro, clear);
			}
		} finally {
			end(g);
		}
	}

	/** A line from (ax, ay) to (bx, by), {@code t} thick and soft at its edges over one screen pixel - whichever way it runs (6.12.2026: the small symbols). */
	public static void line(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, float t, int argb) {
		float dx = bx - ax, dy = by - ay, len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 1e-4f || (argb >>> 24) == 0) return;
		dx /= len;
		dy /= len;
		float e = hp(), h = Math.max(e / 4, (t - e) / 2), s = h + e, nx = -dy, ny = dx;
		float ax0 = ax - dx * h, ay0 = ay - dy * h, bx0 = bx + dx * h, by0 = by + dy * h; // a little longer: two lines meet in a full corner
		int clear = argb & 0xFFFFFF;
		begin();
		try {
			quad(g, ax0 - nx * h, ay0 - ny * h, argb, ax0 + nx * h, ay0 + ny * h, argb, bx0 + nx * h, by0 + ny * h, argb, bx0 - nx * h, by0 - ny * h, argb);
			quad(g, ax0 - nx * s, ay0 - ny * s, clear, ax0 - nx * h, ay0 - ny * h, argb, bx0 - nx * h, by0 - ny * h, argb, bx0 - nx * s, by0 - ny * s, clear);
			quad(g, ax0 + nx * h, ay0 + ny * h, argb, ax0 + nx * s, ay0 + ny * s, clear, bx0 + nx * s, by0 + ny * s, clear, bx0 + nx * h, by0 + ny * h, argb);
			quad(g, ax0 - dx * e - nx * h, ay0 - dy * e - ny * h, clear, ax0 - dx * e + nx * h, ay0 - dy * e + ny * h, clear, ax0 + nx * h, ay0 + ny * h, argb, ax0 - nx * h, ay0 - ny * h, argb);
			quad(g, bx0 - nx * h, by0 - ny * h, argb, bx0 + nx * h, by0 + ny * h, argb, bx0 + dx * e + nx * h, by0 + dy * e + ny * h, clear, bx0 + dx * e - nx * h, by0 + dy * e - ny * h, clear);
		} finally {
			end(g);
		}
	}

	private static void sortSlices(float[] xs, float[] ts, int m) {
		for (int i = 1; i < m; i++) {
			float x = xs[i], t = ts[i];
			int j = i - 1;
			while (j >= 0 && xs[j] > x) {
				xs[j + 1] = xs[j];
				ts[j + 1] = ts[j];
				j--;
			}
			xs[j + 1] = x;
			ts[j + 1] = t;
		}
	}

	/** A fine rounded line along the inside of the edge: two screen pixels (one GUI pixel at most), soft on both sides. */
	public static void stroke(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, Paint p) {
		stroke(g, x, y, w, h, r, 2f, p);
	}

	/** The same line, {@code px} screen pixels thick. */
	public static void stroke(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float px, Paint p) {
		if (w <= 0 || h <= 0) return;
		begin();
		try {
			if (Theme.plain()) r = 0;
			float hp = hp(), sw = Math.min(1f, hp * px), e = hp * 0.5f;
			r = Math.max(0f, Math.min(r, Math.min(w, h) / 2));
			int n = segs(r, hp);
			band(x, y, w, h, r, n, -sw - e, 0f, -sw + e, 1f, p);
			band(x, y, w, h, r, n, -sw + e, 1f, -e, 1f, p);
			band(x, y, w, h, r, n, -e, 1f, e, 0f, p);
		} finally {
			end(g);
		}
	}

	/** Light on the edge for one that is there already: a line as fine as {@link #stroke}'s, from a third of its pieces. */
	public static void gleam(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, Paint p) {
		if (w <= 0 || h <= 0) return;
		begin();
		try {
			float hp = hp();
			r = Math.max(0f, Math.min(r, Math.min(w, h) / 2));
			int n = Math.min(5, segs(r, hp));
			band(x, y, w, h, r, n, -1.5f * hp, 0f, -0.5f * hp, 1f, p);
			band(x, y, w, h, r, n, -0.5f * hp, 1f, 0.5f * hp, 0f, p);
		} finally {
			end(g);
		}
	}

	/** A three-stop colour from left to right over [x0, x1]: {@code a} at the start, {@code b} in the middle, {@code c} at the end. */
	public static Paint across(float x0, float x1, int a, int b, int c) {
		float span = Math.max(1e-3f, x1 - x0);
		return (px, py) -> {
			float t = (px - x0) / span;
			return t <= 0.5f ? lerp(a, b, t * 2) : lerp(b, c, (t - 0.5f) * 2);
		};
	}

	/** The colour of a progress from 0 to 1: red, over yellow, to green. */
	public static int progress(float f) {
		f = Math.max(0f, Math.min(1f, f));
		return f <= 0.5f ? lerp(0xFFFF5A4E, 0xFFFFD84A, f * 2) & 0xFFFFFF : lerp(0xFFFFD84A, 0xFF5BE07A, (f - 0.5f) * 2) & 0xFFFFFF;
	}

	/**
	 * A progress in red, yellow and green (2.1): the colour runs from red over yellow to green along the whole bar, so one that is almost
	 * full ends green. Since 6.12.2026 in the same cells as every bar; in Classic one colour, the progress's.
	 */
	public static void progressBar(GuiGraphicsExtractor g, float x, float y, float w, float h, float frac, float alpha) {
		meter(g, x, y, w, h, frac, Theme.classic() ? progress(frac) : -1, alpha);
	}

	// ---------------------------------------------------------------- the instrument's marks (6.12.2026) -------

	/** A plain rectangle between any two points, into the open batch. */
	private static void box(float x, float y, float w, float h, int left, int right) {
		BATCH.quad(x, y, left, x, y + h, left, x + w, y + h, right, x + w, y, right);
	}

	/**
	 * Glassy's line under a title: the card's colour, running out into a fine scale - a mark every four pixels, a longer one every twenty.
	 * Classic has a plain fine line in its windows and none on the HUD.
	 */
	public static void scale(GuiGraphicsExtractor g, float x, float y, float w, int rgb, float fade) {
		if (w < 8 || fade <= 0.01f || Theme.plain()) return;
		float hp = hp(), t = hp * 2;
		begin();
		try {
			if (Theme.classic()) {
				int line = mulAlpha(Theme.F_LINE, fade);
				box(x, y + hp, w, hp, line, line);
				return;
			}
			int full = argb(Math.round(255 * fade), rgb), gone = argb(0, rgb), white = argb(Math.round(34 * fade), 0xFFFFFF);
			box(x, y + hp, w, hp, white, white); // one screen pixel all along, the colour on it two pixels thick
			box(x, y, w * 0.2f, t, full, full);
			box(x + w * 0.2f, y, w * 0.28f, t, full, gone);
			int n = (int) (w / 4);
			for (int i = 1; i <= n; i++) {
				boolean big = i % 5 == 0;
				int c = argb(Math.round((big ? 58 : 27) * Math.min(1f, 0.25f + i * 4 / w) * fade), 0xFFFFFF);
				box(x + i * 4 - hp, y + t, hp, hp * (big ? 3.5f : 2f), c, c);
			}
		} finally {
			end(g);
		}
	}

	/**
	 * How far something is, as a thin bar: in Glassy one smooth line (27.12.2026: no cells any more; {@link dev.skyglass.ui.Liquid}),
	 * on Classic's HUD a plain bar on black, in its windows a round one on grey. {@code color} -1: from red over yellow to green along the bar.
	 */
	public static void meter(GuiGraphicsExtractor g, float x, float y, float w, float h, float frac, int color, float fade) {
		frac = Math.max(0f, Math.min(1f, frac));
		boolean run = color == -1;
		int rgb = run ? progress(frac) : color & 0xFFFFFF;
		if (w <= 0 || h <= 0 || fade <= 0.01f) return;
		begin();
		try {
			if (Theme.plain()) {
				int back = argb(Math.round(0xB0 * fade), 0x000000), fill = argb(Math.round(255 * fade), rgb);
				box(x, y, w, h, back, back);
				if (frac > 0) box(x, y, Math.max(1f, w * frac), h, fill, fill);
				return;
			}
			if (Theme.classic()) {
				int back = mulAlpha(Theme.F_CTRL, fade), fill = argb(Math.round(255 * fade), rgb);
				shape(g, x, y, w, h, h / 2, (px, py) -> back);
				if (frac > 0) shape(g, x, y, Math.max(h, w * frac), h, h / 2, (px, py) -> fill);
				return;
			}
			int back = argb(Math.round(32 * fade), 0xFFFFFF);
			shape(g, x, y, w, h, h / 2, (px, py) -> back);
			dev.skyglass.ui.Liquid.fill(g, x, y, w, h, h / 2, frac, run ? progress(frac * 0.35f) : lerp(0xFF000000 | rgb, 0xFF000000, 0.16f) & 0xFFFFFF, rgb, fade);
		} finally {
			end(g);
		}
	}

	// ---------------------------------------------------------------- glass widgets ----------------------------

	/** Big frosted-glass panel: a deep soft shadow, the tinted body, a frosted sheen, a fine edge and the light on its top edge. */
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		surface(g, x, y, w, h, r, 1f, 0); // 2.3: the website's glass
	}

	/**
	 * The one surface of SkyGlass. Glassy (6.12.2026, asked for: more modern, more technical): the tint at the chosen density (100 % is solid), a
	 * shade lighter at the top and darker at the foot, light falling in from the top left, a bright edge one screen pixel fine that fades
	 * downwards with a dark one around it, and two shadows - a tight one and a wide soft one. Classic: a flat matte field in a fine frame;
	 * on the HUD without the frame, or nothing at all ({@code classicBox}). {@code fade} fades all of it (opening, closing);
	 * {@code rim} 0 for the usual edge, else that colour.
	 */
	public static void surface(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade, int rim) {
		if (w <= 0 || h <= 0 || fade <= 0.002f) return;
		if (Theme.classic()) {
			if (!Theme.hud) flat(g, x, y, w, h, Math.min(r, 7), Theme.F_GROUND, rim != 0 ? rim : Theme.F_LINE, fade);
			else if (GlassConfig.get().classicBox) rect(g, x, y, x + w, y + h, mulAlpha(Theme.C_BOX, fade));
			return;
		}
		int tint = Theme.tint();
		glass(g, x, y, w, h, r, fade, rim, Theme.opacity(), lighten(tint, 0.065f), lerp(0xFF000000 | tint, 0xFF000000, 0.18f) & 0xFFFFFF);
	}

	/**
	 * The ground of SkyGlass's own windows (the settings, the planners, the leaderboards): the same glass, so dense that one reads on it
	 * whatever is behind; in Classic a flat matte sheet with a fine line around it and a soft shadow under it.
	 */
	public static void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		window(g, x, y, w, h, Theme.first() ? Tone.light() ? 0.7f : 0.56f : 0.88f); // the first one lies over the soft world; one over another must hide what is under it
	}

	/**
	 * A clear pane (28.12.2026, asked for: more glass, one sees through): no window around it, the soft world shows behind it; {@code dense} for what lies over
	 * other panes. In a batch.
	 */
	public static void pane(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float alpha, boolean dense) {
		pane(g, x, y, w, h, r, alpha, dense, Theme.soft());
		if (w >= 70 && h >= 24) dev.skyglass.ui.Lux.drift(g, x, y, w, h, r, GlassConfig.get().accent, 0.15f * alpha); // small ones stay calm: a page has many
	}

	static void pane(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float alpha, boolean dense, boolean soft) {
		if (alpha < 0.999f) paned(g, x, y, w, h, r, alpha, dense, soft);
		else kept(g, new Pane(w, h, r, dense, Theme.classic(), Theme.plain(), soft, Tone.light(), Theme.body(0x3A4350), Theme.opacity(), hp()), x, y, () -> paned(g, 0, 0, w, h, r, 1f, dense, soft)); // a page has twenty of them, and they stand still
	}

	private record Pane(float w, float h, float r, boolean dense, boolean classic, boolean plain, boolean soft, boolean light, int body, float opacity, float pixel) {}

	private static void paned(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float alpha, boolean dense, boolean soft) {
		if (Theme.classic()) {
			flat(g, x, y, w, h, Math.min(r, 8), dense ? Theme.F_GROUND : Theme.F_CARD, dense ? Theme.F_LINE : 0, alpha);
			return;
		}
		int a = Theme.paneAlpha(dense ? 0xE4 : !soft ? 0xD4 : Tone.light() ? 0x94 : 0x78);
		int top = argb(Math.round(a * alpha), Theme.body(dense ? 0x343B47 : Tone.light() ? 0x4C5666 : 0x3A4350)), low = argb(Math.round(Math.min(255, a + 0x0C) * alpha), Theme.body(dense ? 0x222731 : 0x20262F));
		shape(g, x, y, w, h, r, (px, py) -> lerp(top, low, Math.max(0, Math.min(1, (py - y) / h))));
		stroke(g, x, y, w, h, r, 1f, (px, py) -> argb(Math.round((0x58 - 0x3C * Math.max(0, Math.min(1, (py - y) / h))) * alpha), 0xFFFFFF));
	}

	/** The window's glass, {@code clear} (0..1) thick where the world behind it is soft. */
	public static void window(GuiGraphicsExtractor g, int x, int y, int w, int h, float clear) {
		if (Theme.classic()) {
			begin();
			try {
				shade(g, x, y + 5, w, h, 8, 12, 96);
				flat(g, x, y, w, h, 8, Theme.F_GROUND, Theme.F_LINE, 1f);
			} finally {
				end(g);
			}
			return;
		}
		boolean soft = Theme.soft(); // clear glass over a soft world, dense glass over a sharp one
		int top = Theme.body(soft ? 0x2B313B : 0x191C22), bottom = Theme.body(soft ? 0x151920 : 0x0D0F13);
		begin();
		try {
			glass(g, x, y, w, h, dev.skyglass.ui.Ui.R_WINDOW, 1f, 0, soft ? clear : 0.975f, top, bottom);
			dev.skyglass.ui.Lux.air(g, x, y, w, h, Math.min(dev.skyglass.ui.Ui.R_WINDOW, Math.min(w, h) / 2f), GlassConfig.get().accent, 0.8f, 1f);
		} finally {
			end(g);
		}
	}

	/** A matte field in one colour with a line of one screen pixel around it ({@code line} 0: none) - what Classic's windows are made of. */
	public static void flat(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int argb, int line, float fade) {
		if (w <= 0 || h <= 0 || fade <= 0.002f) return;
		int c = mulAlpha(argb, fade), l = mulAlpha(line, fade);
		begin();
		try {
			shape(g, x, y, w, h, r, (px, py) -> c);
			if ((line >>> 24) != 0) stroke(g, x, y, w, h, r, 1f, (px, py) -> l);
		} finally {
			end(g);
		}
	}

	private record SurfaceKey(int x, int y, int w, int h, int r, int rim, float density, int top, int bottom,
	                          float pixel, boolean classic, boolean plain) {}
	private static final Map<SurfaceKey, QuadBatch.Mesh> SURFACES = new LinkedHashMap<>(64, 0.75f, true) {
		@Override protected boolean removeEldestEntry(Map.Entry<SurfaceKey, QuadBatch.Mesh> eldest) {
			return size() > 64;
		}
	};

	/** The glass itself (Glassy), between two colours of one's own and as dense as asked: the light, the edges and the shadows of every surface. */
	public static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade, int rim, float density, int top, int bottom) {
		int a = Math.round(255 * density * fade), rr = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		float hp = hp();
		// The outer shadow grows less than 20 GUI pixels; include the soft edges and round outwards.
		if (w > 0 && h > 0) {
			int pad = (int) Math.ceil(24 + hp * 2);
			if (!visible(g, x - pad, y - pad, w + pad * 2, h + pad * 2)) return;
		}
		SurfaceKey key = fade == 1f && w > 0 && h > 0
				? new SurfaceKey(x, y, w, h, rr, rim, density, top, bottom, hp, Theme.classic(), Theme.plain()) : null;
		begin();
		try {
			int from = BATCH.count();
			QuadBatch.Mesh cached = key == null ? null : SURFACES.get(key);
			if (cached != null) {
				BATCH.append(cached);
				return;
			}
			shadow(g, x, y + 4, w, h, rr, 9, Math.round(66 * fade));
			shadow(g, x, y, w, h, rr, 2, Math.round(60 * fade));
			round(g, x, y, w, h, rr, argb(a, top), argb(a, bottom));
			float lw = Math.min(w * 0.62f, 170f), lh = Math.min(h, 48);
			shape(g, x, y, w, lh, rr, (px, py) -> {
				float f = Math.max(0f, 1 - (px - x) / lw) * Math.max(0f, 1 - (py - y) / lh);
				return argb(Math.round(0x20 * f * fade), Tone.WHITE); // light: white in both modes
			}, x + lw * 0.33f, x + lw * 0.66f, x + lw);
			int dark = argb(Math.round(0x80 * fade), 0x000000);
			stroke(g, x - hp, y - hp, w + 2 * hp, h + 2 * hp, rr + hp, 1f, (px, py) -> dark);
			stroke(g, x, y, w, h, rr, 1f, (px, py) -> rim != 0 ? mulAlpha(rim, fade) : argb(Math.round((0x58 - 0x40 * (py - y) / h) * fade), 0xFFFFFF));
			sheenLine(g, x, y, w, rr, argb(Math.round(0x30 * fade), Tone.WHITE));
			if (key != null && BATCH.count() - from <= 4096) SURFACES.put(key, BATCH.snapshot(from));
		} finally {
			end(g);
		}
	}

	/**
	 * The light on the top edge of a glass shape: a line one screen pixel thin just inside the edge, bright in the middle and fading out
	 * towards the corners (2.1 - a GUI pixel thick before).
	 */
	public static void sheenLine(GuiGraphicsExtractor g, int x, int y, int w, int r, int color) {
		if (w <= r * 2 + 4 || Theme.classic()) return;
		float hp = hp();
		float y0 = y + Math.max(hp * 1.5f, 0.6f), y1 = y0 + Math.max(hp, 0.34f);
		float x0 = x + r * 0.6f, x1 = x + w - r * 0.6f, mid = (x0 + x1) / 2;
		int lit = Tone.light() ? color & 0xFF000000 | Tone.WHITE & 0xFFFFFF : color, clear = lit & 0xFFFFFF;
		begin();
		try {
			BATCH.quad(x0, y0, clear, x0, y1, clear, mid, y1, lit, mid, y0, lit);
			BATCH.quad(mid, y0, lit, mid, y1, lit, x1, y1, clear, x1, y0, clear);
		} finally {
			end(g);
		}
	}

	/** Smaller glass card used for pages / sets. */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float hover, boolean selected, int accentOverride) {
		GlassConfig c = GlassConfig.get();
		int accent = accentOverride != 0 ? accentOverride : c.accent;
		if (Theme.classic()) {
			flatCard(g, x, y, w, h, hover, selected, accent);
			return;
		}
		if (c.softGlow && Fx.full() && (hover > 0.01f || selected)) { // a soft halo: brighter under the mouse, the chosen one breathes
			float breathe = selected ? 0.18f + 0.08f * (float) Math.sin((System.currentTimeMillis() % 2400L) / 2400.0 * Math.PI * 2) : 0f;
			Fx.sprite(g, Fx.GLOW, x + w / 2f, y + h / 2f, Math.max(w, h) * 1.5f, accent & 0xFFFFFF, Math.max(breathe, 0.22f * hover));
		}
		int top = lerp(0x2AFFFFFF, argb(0x40, accent), selected ? 0.35f : hover * 0.25f);
		int bot = lerp(0x0DFFFFFF, argb(0x1C, accent), selected ? 0.35f : hover * 0.25f);
		begin();
		try {
			round(g, x, y, w, h, r, top, bot);
			int border = selected ? argb(0xE0, accent) : lerp(0x34FFFFFF, argb(0xB0, accent), hover);
			outline(g, x, y, w, h, r, border);
			if (selected) outline(g, x - 1, y - 1, w + 2, h + 2, r + 1, argb(0x45, accent));
			sheenLine(g, x, y, w, r, lerp(0x50FFFFFF, 0x90FFFFFF, Math.max(hover, selected ? 1f : 0f)));
		} finally {
			end(g);
		}
	}

	/** Classic's card: a matte field one step lighter than the window, the chosen one framed in its colour, lighter under the mouse. */
	public static void flatCard(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, boolean selected, int rgb) {
		flat(g, x, y, w, h, 7, lerp(Theme.F_CARD, Theme.F_HOT, hover), selected ? 0 : Theme.F_LINE, 1f);
		if (selected) outline(g, x, y, w, h, 7, argb(0xFF, rgb));
	}

	/** Classic's slot: a dark field set into the card, lighter under the mouse. */
	public static void flatSlot(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		flat(g, x, y, w, h, Math.max(2, Math.min(4, Math.min(w, h) / 5)), lerp(Theme.F_SIDE, Theme.F_CTRL_HOT, hover), Theme.F_LINE, 1f);
	}

	/** Slot-sized tile with a dark, subtly lit inside. */
	public static void cell(GuiGraphicsExtractor g, int x, int y, int size, float hover) {
		cell(g, x, y, size, size, hover);
	}

	/** Like {@link #cell} but wider than tall. */
	public static void cell(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		if (Theme.classic()) flatSlot(g, x, y, w, h, hover);
		else round(g, x, y, w, h, 2, lerp(0x40000000, 0x50FFFFFF, hover * 0.5f), lerp(0x2A000000, 0x38FFFFFF, hover * 0.5f));
	}

	/** Where one types (the same field as in the settings). */
	public static void pill(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover) {
		begin();
		try {
			dev.skyglass.ui.Controls.input(g, x, y, w, h, focused, hover, 1f);
		} finally {
			end(g);
		}
	}

	/** A button with a centred label, as in the settings; {@code active}: switched on, or what one came for. */
	public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean active, float hover) {
		begin();
		try {
			if (Theme.classic()) dev.skyglass.ui.Controls.plate(g, x, y, w, h, active ? argb(0xFF, GlassConfig.get().accent & 0xFFFFFF) : Theme.F_CTRL, hover, 1f);
			else dev.skyglass.ui.Controls.tab(g, x, y, w, h, active, hover, GlassConfig.get().accent & 0xFFFFFF);
		} finally {
			end(g); // the label after the glass, never inside the batch
		}
		int color = active ? Theme.classic() ? Tone.on(GlassConfig.get().accent & 0xFFFFFF, Theme.ink(GlassConfig.get().accent & 0xFFFFFF)) : 0xFFFFFFFF : lerp(0xFFB8C4D6, 0xFFFFFFFF, hover);
		g.text(font, label, x + (w - font.width(label)) / 2, y + (h - font.lineHeight) / 2 + 1, color, Theme.textShadow());
	}

	// ---------------------------------------------------------------- text -------------------------------------

	public static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color) {
		g.text(font, s, x, y, color, Theme.textShadow());
	}

	public static void text(GuiGraphicsExtractor g, Font font, Component s, int x, int y, int color) {
		g.text(font, s, x, y, color, Theme.textShadow());
	}

	/**
	 * Draws text scaled by {@code scale}; (x, y) is the top-left corner in screen pixels. The game's letters are only crisp when one of their
	 * pixels is a whole number of the screen's: in Classic, where they are used, a bigger title takes the next smaller size that is.
	 */
	public static void textScaled(GuiGraphicsExtractor g, Font font, String s, float x, float y, float scale, int color) {
		if (scale > 1f && Theme.classic() && !Letters.on()) {
			float hp = hp(), crisp = Math.max(1f, (float) Math.floor(scale / hp + 0.01f) * hp);
			y += (scale - crisp) * 4;
			scale = crisp;
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		g.text(font, s, 0, 0, color, Theme.textShadow());
		pose.popMatrix();
	}

	public static String ellipsize(Font font, String s, int maxWidth) {
		if (font.width(s) <= maxWidth) return s;
		String dots = "...";
		return font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width(dots))) + dots;
	}

	public static boolean inside(int px, int py, int x, int y, int w, int h) {
		return px >= x && py >= y && px < x + w && py < y + h;
	}
}
