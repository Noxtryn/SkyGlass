package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		stroke(g, x, y, w, h, r, (px, py) -> color); // 2.1: a fine line at the screen's resolution
	}

	/** Soft drop shadow: a shade under the shape that fades out over {@code spread} pixels around it (lighter or none, as the theme wants). */
	public static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int spread, int alpha) {
		float s = Theme.shadow();
		if (s <= 0f || w <= 0 || h <= 0) return;
		int a = Math.round(alpha * s * 0.55f);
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

	private static final float[][] COS = new float[33][], SIN = new float[33][];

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

	/**
	 * The outline of a rounded rectangle grown by {@code o} (negative: shrunk), clockwise on the screen from the left end of the top-left
	 * corner: x, y and the outward direction (nx, ny) per point; {@code n + 1} points per corner.
	 */
	private static int ring(float x, float y, float w, float h, float r, float o, int n, float[] out) {
		float[] c = cos(n), s = SIN[n];
		float rr = Math.max(0f, r + o);
		float[] cx = {x + r, x + w - r, x + w - r, x + r}, cy = {y + r, y + r, y + h - r, y + h - r};
		int k = 0;
		for (int q = 0; q < 4; q++) {
			for (int i = 0; i <= n; i++) {
				// TL: left -> up, TR: up -> right, BR: right -> down, BL: down -> left
				float nx, ny;
				switch (q) {
					case 0 -> { nx = -c[i]; ny = -s[i]; }
					case 1 -> { nx = s[i]; ny = -c[i]; }
					case 2 -> { nx = c[i]; ny = s[i]; }
					default -> { nx = -s[i]; ny = c[i]; }
				}
				// a square corner (r 0) still grows round outward: the outward direction is the corner's own
				out[k++] = cx[q] + nx * rr;
				out[k++] = cy[q] + ny * rr;
				out[k++] = nx;
				out[k++] = ny;
			}
		}
		return k / 4;
	}

	private static float[] RA = new float[4 * 4 * 34], RB = new float[4 * 4 * 34];

	/** A band between the outline grown by {@code oa} (colour alpha {@code fa}) and by {@code ob} (alpha {@code fb}). */
	private static void band(float x, float y, float w, float h, float r, int n, float oa, float fa, float ob, float fb, Paint p) {
		int m = ring(x, y, w, h, r, oa, n, RA);
		ring(x, y, w, h, r, ob, n, RB);
		for (int k = 0; k < m; k++) {
			int j = (k + 1) % m;
			float ax = RA[k * 4], ay = RA[k * 4 + 1], bx = RA[j * 4], by = RA[j * 4 + 1];
			float cx = RB[j * 4], cy = RB[j * 4 + 1], dx = RB[k * 4], dy = RB[k * 4 + 1];
			if (ax == bx && ay == by && cx == dx && cy == dy) continue;
			BATCH.quad(ax, ay, mulAlpha(p.at(ax, ay), fa), bx, by, mulAlpha(p.at(bx, by), fa), cx, cy, mulAlpha(p.at(cx, cy), fb), dx, dy, mulAlpha(p.at(dx, dy), fb));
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
			float[] xs = new float[2 * (n + 1) + stops.length], ts = new float[xs.length];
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
			band(ix, iy, iw, ih, ir, n, 0f, 1f, hp, 0f, p); // the soft rim
		} finally {
			end(g);
		}
	}

	/**
	 * (2.4) A ring around (cx, cy) from {@code rIn} to {@code rOut}, soft on its outer edge - around a square picture it covers the
	 * corners, so a player's face looks round (the profile circle of the settings).
	 */
	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float rIn, float rOut, int color) {
		begin();
		try {
			float hp = hp();
			int n = Math.max(32, Math.min(128, (int) (rOut / hp)));
			int clear = color & 0xFFFFFF;
			for (int i = 0; i < n; i++) {
				double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
				float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
				BATCH.quad(cx + c0 * rIn, cy + s0 * rIn, color, cx + c1 * rIn, cy + s1 * rIn, color, cx + c1 * rOut, cy + s1 * rOut, color, cx + c0 * rOut, cy + s0 * rOut, color);
				float ro = rOut + hp;
				BATCH.quad(cx + c0 * rOut, cy + s0 * rOut, color, cx + c1 * rOut, cy + s1 * rOut, color, cx + c1 * ro, cy + s1 * ro, clear, cx + c0 * ro, cy + s0 * ro, clear);
			}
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
		if (w <= 0 || h <= 0) return;
		begin();
		try {
			float hp = hp(), sw = Math.min(1f, hp * 2f), e = hp * 0.5f;
			r = Math.max(0f, Math.min(r, Math.min(w, h) / 2));
			int n = segs(r, hp);
			band(x, y, w, h, r, n, -sw - e, 0f, -sw + e, 1f, p);
			band(x, y, w, h, r, n, -sw + e, 1f, -e, 1f, p);
			band(x, y, w, h, r, n, -e, 1f, e, 0f, p);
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
	 * A progress bar in red, yellow and green (2.1): a glass track, a fill whose colour runs from red over yellow to green along the
	 * whole bar - so a bar that is almost full ends green - and a fine light edge on top of the fill.
	 */
	public static void progressBar(GuiGraphicsExtractor g, float x, float y, float w, float h, float frac, float alpha) {
		frac = Math.max(0f, Math.min(1f, frac));
		float r = h / 2f;
		begin();
		try {
			int track = mulAlpha(0x30FFFFFF, alpha);
			shape(g, x, y, w, h, r, (px, py) -> track);
			if (frac > 0f) {
				float fw = Math.max(h, w * frac);
				Paint across = across(x, x + w, mulAlpha(0xFFFF5A4E, alpha), mulAlpha(0xFFFFD84A, alpha), mulAlpha(0xFF5BE07A, alpha));
				shape(g, x, y, fw, h, r, across, x + w * 0.25f, x + w * 0.5f, x + w * 0.75f);
				if (h >= 3) { // the gloss: a light film over the upper half
					int gl = mulAlpha(0x55FFFFFF, alpha), gl0 = mulAlpha(0x00FFFFFF, alpha);
					float gy = y, gh = h * 0.55f;
					shape(g, x + 0.5f, gy + 0.3f, fw - 1f, gh, gh / 2f, (px, py) -> lerp(gl, gl0, (py - gy) / gh));
				}
			}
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
	 * (2.3) The one glass surface of SkyGlass, exactly as the website's preview draws it: the tint at the chosen density (100 % is solid),
	 * a frost of white over it from 10 % at the top to nothing, a fine white edge (16 %), the light on the top edge and a soft shadow
	 * below. {@code fade} fades all of it (opening, closing); {@code rim} 0 for the white edge, else that colour.
	 */
	public static void surface(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade, int rim) {
		if (w <= 0 || h <= 0 || fade <= 0.002f) return;
		float dens = Theme.opacity();
		int tint = Theme.tint();
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		begin();
		try {
			shadow(g, x, y + 3, w, h, r, 7, Math.round(78 * fade));
			round(g, x, y, w, h, r, argb(Math.round(255 * dens * fade), lighten(tint, 0.04f)), argb(Math.round(255 * dens * fade), tint));
			int top = argb(Math.round(0x1A * fade), 0xFFFFFF), mid = argb(Math.round(0x05 * fade), 0xFFFFFF);
			int fh = Math.max(4, Math.round(h * 0.46f));
			round(g, x, y, w, Math.min(h, fh), r, top, mid); // the frost, strongest at the top
			if (h > fh + 2) rect(g, x + r, y + fh, x + w - r, y + h - r, mid);
			outline(g, x, y, w, h, r, rim != 0 ? mulAlpha(rim, fade) : argb(Math.round(0x29 * fade), 0xFFFFFF));
			sheenLine(g, x, y, w, r, argb(Math.round(0x52 * fade), 0xFFFFFF));
		} finally {
			end(g);
		}
	}

	/**
	 * The light on the top edge of a glass shape: a line one screen pixel thin just inside the edge, bright in the middle and fading out
	 * towards the corners (2.1 - a GUI pixel thick before).
	 */
	public static void sheenLine(GuiGraphicsExtractor g, int x, int y, int w, int r, int color) {
		if (w <= r * 2 + 4) return;
		float hp = hp();
		float y0 = y + Math.max(hp * 1.5f, 0.6f), y1 = y0 + Math.max(hp, 0.34f);
		float x0 = x + r * 0.6f, x1 = x + w - r * 0.6f, mid = (x0 + x1) / 2;
		int clear = color & 0xFFFFFF;
		begin();
		try {
			BATCH.quad(x0, y0, clear, x0, y1, clear, mid, y1, color, mid, y0, color);
			BATCH.quad(mid, y0, color, mid, y1, color, x1, y1, clear, x1, y0, clear);
		} finally {
			end(g);
		}
	}

	/** Smaller glass card used for pages / sets. */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float hover, boolean selected, int accentOverride) {
		GlassConfig c = GlassConfig.get();
		int accent = accentOverride != 0 ? accentOverride : c.accent;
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

	/** Slot-sized tile with a dark, subtly lit inside. */
	public static void cell(GuiGraphicsExtractor g, int x, int y, int size, float hover) {
		round(g, x, y, size, size, 2, lerp(0x40000000, 0x50FFFFFF, hover * 0.5f), lerp(0x2A000000, 0x38FFFFFF, hover * 0.5f));
	}

	/** Like {@link #cell} but wider than tall. */
	public static void cell(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		round(g, x, y, w, h, 2, lerp(0x40000000, 0x50FFFFFF, hover * 0.5f), lerp(0x2A000000, 0x38FFFFFF, hover * 0.5f));
	}

	public static void pill(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover) {
		GlassConfig c = GlassConfig.get();
		int r = h / 2;
		begin();
		try {
			round(g, x, y, w, h, r, lerp(0x50000000, 0x38FFFFFF, hover * 0.4f), lerp(0x38000000, 0x20FFFFFF, hover * 0.4f));
			outline(g, x, y, w, h, r, focused ? argb(0xE0, c.accent) : lerp(0x40FFFFFF, argb(0x90, c.accent), hover));
		} finally {
			end(g);
		}
	}

	/** Glass button with a centred label. */
	public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean active, float hover) {
		GlassConfig c = GlassConfig.get();
		int r = Math.min(h / 2, 8);
		int top = active ? argb(0x70, c.accent) : lerp(0x30FFFFFF, 0x4CFFFFFF, hover);
		int bot = active ? argb(0x38, c.accent) : lerp(0x10FFFFFF, 0x24FFFFFF, hover);
		begin();
		try {
			round(g, x, y, w, h, r, top, bot);
			outline(g, x, y, w, h, r, active ? argb(0xD8, c.accent) : lerp(0x38FFFFFF, argb(0xA0, c.accent), hover));
		} finally {
			end(g); // the label after the glass, never inside the batch
		}
		int tw = font.width(label);
		g.text(font, label, x + (w - tw) / 2, y + (h - font.lineHeight) / 2 + 1, active ? 0xFFFFFFFF : lerp(0xFFB8C4D6, 0xFFFFFFFF, hover), true);
	}

	// ---------------------------------------------------------------- text -------------------------------------

	public static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color) {
		g.text(font, s, x, y, color, true);
	}

	public static void text(GuiGraphicsExtractor g, Font font, Component s, int x, int y, int color) {
		g.text(font, s, x, y, color, true);
	}

	/** Draws text scaled by {@code scale}; (x, y) is the top-left corner in screen pixels. */
	public static void textScaled(GuiGraphicsExtractor g, Font font, String s, float x, float y, float scale, int color) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		g.text(font, s, 0, 0, color, true);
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
