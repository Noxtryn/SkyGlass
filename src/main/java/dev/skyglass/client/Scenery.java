package dev.skyglass.client;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Tone;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The picture behind the menus outside a world (22.12.2026, asked for: higher quality): cut diamonds of glass, turning slowly before a night sky -
 * in the light mode before a pale morning. No picture file: real stones in three dimensions, worked out for every screen, so they are sharp at any
 * size. Drawn only where no world is behind the menu. With the effects off it stands still.
 */
public final class Scenery {
	private Scenery() {
	}

	private static final int N = 8;
	/** The corners of a brilliant: 8 around the table, 8 around the girdle, 8 half way down, the tip. */
	private static final float[][] POINTS = new float[N * 3 + 1][];
	private static final int[][] FACETS = new int[N * 5 + N][];
	private static final int[][] EDGES = new int[N * 8][];

	static {
		for (int k = 0; k < N; k++) {
			double a = Math.PI * 2 * k / N, b = a + Math.PI / N;
			POINTS[k] = new float[] {(float) Math.cos(a) * 0.56f, 0.40f, (float) Math.sin(a) * 0.56f};
			POINTS[N + k] = new float[] {(float) Math.cos(b), 0.06f, (float) Math.sin(b)};
			POINTS[2 * N + k] = new float[] {(float) Math.cos(a) * 0.50f, -0.44f, (float) Math.sin(a) * 0.50f};
		}
		POINTS[3 * N] = new float[] {0, -0.92f, 0};
		int f = 0, e = 0;
		for (int k = 0; k < N; k++) {
			int t = k, t1 = (k + 1) % N, g = N + k, g0 = N + (k + N - 1) % N, m = 2 * N + k, m1 = 2 * N + (k + 1) % N;
			FACETS[f++] = new int[] {t, t1, g};
			FACETS[f++] = new int[] {g0, t, g};
			FACETS[f++] = new int[] {g0, g, m};
			FACETS[f++] = new int[] {m, g, m1};
			FACETS[f++] = new int[] {m, m1, 3 * N};
			FACETS[f++] = new int[] {0, t1, t}; // the table, in one plane
			for (int[] l : new int[][] {{t, t1}, {t, g}, {t1, g}, {g, m}, {g, m1}, {m, m1}, {m, 3 * N}, {g0, g}}) EDGES[e++] = l;
		}
	}

	/** Where the stones hang: x and y as parts of the screen, size as a part of its height, how far it is turned and tilted, its colour (0 accent, 1 violet, 2 teal). */
	private static final float[][] STONES = {
			{0.150f, 0.300f, 0.215f, 0.3f, 0.34f, 0}, {0.865f, 0.700f, 0.235f, 1.1f, 0.42f, 1}, {0.060f, 0.660f, 0.072f, 2.0f, 0.30f, 2},
			{0.765f, 0.190f, 0.080f, 0.7f, 0.48f, 2}, {0.275f, 0.850f, 0.095f, 1.6f, 0.38f, 1}, {0.955f, 0.330f, 0.050f, 2.6f, 0.36f, 0}, {0.320f, 0.130f, 0.034f, 0.2f, 0.4f, 1}, {0.665f, 0.905f, 0.040f, 1.9f, 0.44f, 0}};

	private static final float[][] AT = new float[POINTS.length][3];

	public static void draw(GuiGraphicsExtractor g, int w, int h) {
		boolean light = Tone.light();
		Tone.pause(); // its colours are made for each mode here
		Glass.begin();
		try {
			double t = Fx.none() ? 12 : (System.currentTimeMillis() % 3_600_000L) / 1000.0;
			int accent = GlassConfig.get().accent & 0xFFFFFF;
			int[] hues = light ? new int[] {Glass.lighten(accent, 0.10f), 0x9A8CFF, 0x57D2DE} : new int[] {accent, 0x8B7BFF, 0x4FF0DC};
			sky(g, w, h, t, light, hues);
			look(w, h);
			float calm = Fx.none() ? 0 : Fx.full() ? 1f : 0.6f;
			int n = 0;
			for (float[] s : STONES) {
				// near (large) stones float further, turn slower and move more against the mouse than far ones
				float near = Math.min(1f, s[2] * 4.5f), way = n++ % 2 == 0 ? 1 : -1;
				float bob = (float) Math.sin(t * (0.75 - near * 0.3) + s[3] * 3) * h * (0.008f + 0.010f * near) * calm, sway = (float) Math.cos(t * 0.31 + s[3] * 5) * w * 0.004f * calm;
				float cx = s[0] * w + sway - lookX * near * w * 0.018f * calm, cy = s[1] * h + bob - lookY * near * h * 0.022f * calm;
				float tilt = s[4] + (float) Math.sin(t * 0.42 + s[3] * 2) * 0.10f * calm;
				stone(g, cx, cy, s[2] * h, s[3] + (float) (t * (0.62 - near * 0.34)) * way, tilt, hues[(int) s[5]], light, (float) t);
				dust(g, cx, cy, s[2] * h, hues[(int) s[5]], light, (float) t, s[3], calm);
			}
		} finally {
			Glass.end(g);
			Tone.resume();
		}
	}

	private static float lookX, lookY;
	private static long lookAt;

	/** Where the mouse is, -1..1 from the middle, followed softly: the stones shift against it, so the picture has depth. */
	private static void look(int w, int h) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lookAt) / 1e9f);
		lookAt = now;
		if (mc.mouseHandler == null || Fx.none()) return;
		dev.skyglass.mixin.MouseHandlerAccessor mouse = (dev.skyglass.mixin.MouseHandlerAccessor) mc.mouseHandler;
		float k = 1 - (float) Math.exp(-3.2 * dt);
		lookX += (Math.clamp((float) (mouse.skyglass$x() / Math.max(1, mc.getWindow().getScreenWidth())) * 2 - 1, -1f, 1f) - lookX) * k;
		lookY += (Math.clamp((float) (mouse.skyglass$y() / Math.max(1, mc.getWindow().getScreenHeight())) * 2 - 1, -1f, 1f) - lookY) * k;
	}

	/** Splinters of light that circle a stone and rise, each fading in and out on its way. */
	private static void dust(GuiGraphicsExtractor g, float cx, float cy, float size, int hue, boolean light, float t, float seed, float calm) {
		int n = calm == 0 ? 0 : size > 60 ? 12 : size > 25 ? 6 : 3;
		for (int i = 0; i < n; i++) {
			float at = (t * (0.07f + 0.05f * ((i * 37 % 11) / 11f)) + i * 0.618f + seed) % 1f, a = i * 2.4f + seed + t * 0.22f;
			float r = size * (0.95f + 0.35f * ((i * 53 % 7) / 7f)), x = cx + (float) Math.cos(a) * r, y = cy + size * (0.75f - 1.5f * at) + (float) Math.sin(a) * size * 0.18f;
			float glow = (float) Math.sin(at * Math.PI);
			int rgb = light ? rich(hue) : Glass.lighten(hue, 0.6f);
			float d = Glass.hp() * (1.2f + i % 3 * 0.6f);
			int col = Glass.argb(Math.round(220 * glow * calm), rgb);
			Glass.quad(g, x - d, y, col, x, y + d * 1.6f, col, x + d, y, col, x, y - d * 1.6f, col);
			if (i % 4 == 0) flare(g, x, y, d * 5 * glow, Glass.argb(Math.round(130 * glow * calm), rgb));
		}
	}

	private static void sky(GuiGraphicsExtractor g, int w, int h, double t, boolean light, int[] hues) {
		int a = light ? 0xFFEAF1FB : 0xFF04050F, b = light ? 0xFFDCE7F8 : 0xFF090E2B, c = light ? 0xFFEDE8FA : 0xFF0E0A2A;
		int mid = Math.round(h * 0.55f);
		Glass.quad(g, 0, 0, a, 0, mid, b, w, mid, b, w, 0, a);
		Glass.quad(g, 0, mid, b, 0, h, c, w, h, c, w, mid, b);
		float s = Math.max(w, h), sway = (float) Math.sin(t * 0.07) * 0.02f;
		float k = light ? 0.42f : 0.26f;
		cloud(g, w * (0.18f + sway), h * 0.26f, s * 0.34f, hues[0], k);
		cloud(g, w * (0.84f - sway), h * 0.74f, s * 0.38f, hues[1], k);
		cloud(g, w * 0.62f, h * (0.12f + sway), s * 0.26f, hues[2], k * 0.55f);
		cloud(g, w * 0.36f, h * (0.94f - sway), s * 0.28f, hues[1], k * 0.6f);
		Random r = new Random(11);
		float hp = Glass.hp();
		for (int i = 0; i < 150; i++) {
			float x = r.nextFloat() * w, y = r.nextFloat() * h, phase = r.nextFloat() * 6.28f, speed = 0.4f + r.nextFloat() * 1.2f, big = r.nextFloat();
			float glow = 0.55f + 0.45f * (float) Math.sin(t * speed + phase);
			int rgb = light ? 0xFFFFFF : i % 5 == 0 ? Glass.lighten(hues[i % 3], 0.6f) : 0xE8EEFF;
			float d = hp * (big > 0.86f ? 1.5f : 1f);
			int col = Glass.argb(Math.round((big > 0.5f ? 190 : 110) * glow), rgb);
			Glass.quad(g, x - d, y, col, x, y + d, col, x + d, y, col, x, y - d, col);
			if (big > 0.94f) flare(g, x, y, hp * (7 + 5 * glow), Glass.argb(Math.round(150 * glow), rgb));
		}
	}

	/** Four fine rays that run out into nothing. */
	private static void flare(GuiGraphicsExtractor g, float x, float y, float len, int col) {
		int clear = col & 0xFFFFFF;
		float d = Glass.hp() * 0.6f;
		Glass.quad(g, x - len, y, clear, x, y + d, col, x + len, y, clear, x, y - d, col);
		Glass.quad(g, x, y - len, clear, x - d, y, col, x, y + len, clear, x + d, y, col);
	}

	/** A soft patch of light: rings whose strength falls off like a bell, so no edge of it shows. */
	private static void cloud(GuiGraphicsExtractor g, float cx, float cy, float r, int rgb, float strength) {
		int rings = 7, seg = 36;
		for (int i = 0; i < rings; i++) {
			float r0 = r * i / rings, r1 = r * (i + 1) / rings;
			int c0 = Glass.argb(Math.round(255 * strength * bell(i / (float) rings)), rgb), c1 = Glass.argb(Math.round(255 * strength * bell((i + 1) / (float) rings)), rgb);
			for (int k = 0; k < seg; k++) {
				double a = Math.PI * 2 * k / seg, b = Math.PI * 2 * (k + 1) / seg;
				float ca = (float) Math.cos(a), sa = (float) Math.sin(a) * 0.72f, cb = (float) Math.cos(b), sb = (float) Math.sin(b) * 0.72f;
				Glass.quad(g, cx + ca * r0, cy + sa * r0, c0, cx + ca * r1, cy + sa * r1, c1, cx + cb * r1, cy + sb * r1, c1, cx + cb * r0, cy + sb * r0, c0);
			}
		}
	}

	private static float bell(float x) {
		return x >= 1 ? 0 : (float) Math.exp(-4.2 * x * x) * (1 - x * x);
	}

	/** One stone: a glow behind it, its far facets shining through, the near ones, the cut's fine lines and a bright rim. */
	private static void stone(GuiGraphicsExtractor g, float cx, float cy, float size, float turn, float tilt, int hue, boolean light, float t) {
		cloud(g, cx, cy, size * 1.75f, hue, light ? 0.30f : 0.34f);
		float ct = (float) Math.cos(turn), st = (float) Math.sin(turn), cx1 = (float) Math.cos(tilt), sx1 = (float) Math.sin(tilt);
		for (int i = 0; i < POINTS.length; i++) {
			float x = POINTS[i][0] * ct - POINTS[i][2] * st, z = POINTS[i][0] * st + POINTS[i][2] * ct, y = POINTS[i][1];
			AT[i][0] = cx + x * size;
			AT[i][1] = cy - (y * cx1 - z * sx1) * size; // seen from a little above
			AT[i][2] = (y * sx1 + z * cx1) * size;
		}
		float lx = (float) Math.sin(t * 0.5) * 0.55f - 0.2f; // the light wanders from side to side
		for (int pass = 0; pass < 2; pass++) {
			for (int f = 0; f < FACETS.length; f++) {
				float[] p = AT[FACETS[f][0]], q = AT[FACETS[f][1]], r = AT[FACETS[f][2]];
				float nx = (q[1] - p[1]) * (r[2] - p[2]) - (q[2] - p[2]) * (r[1] - p[1]), ny = (q[2] - p[2]) * (r[0] - p[0]) - (q[0] - p[0]) * (r[2] - p[2]);
				float area = (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0]);
				if (Math.abs(area) < 1e-3f) continue;
				// the stone is round about its middle: a facet's outer side is the one away from there
				float out = nx * (p[0] + q[0] + r[0] - 3 * cx) + ny * (p[1] + q[1] + r[1] - 3 * cy) + area * (p[2] + q[2] + r[2]);
				boolean near = out * area > 0;
				if (near == (pass == 0)) continue;
				if (out < 0) {
					nx = -nx;
					ny = -ny;
				}
				float nz = Math.abs(area) * (near ? 1 : -1);
				float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
				float lit = Math.max(0f, nx * lx + ny * -0.60f + Math.abs(nz) * 0.62f) / len;
				float play = 0.5f + 0.5f * (float) Math.sin(turn * 5 + f * 2.4f + t * 0.8f); // the fire inside: facets light up as it turns
				lit = Math.min(1f, lit * 0.62f + play * 0.38f);
				facet(g, p, q, r, hue, lit, near, light);
			}
		}
		int fine = Glass.argb(light ? 0x9A : 0x52, light ? 0xFFFFFF : Glass.lighten(hue, 0.55f));
		float hp = Glass.hp();
		for (int[] e : EDGES) {
			float[] p = AT[e[0]], q = AT[e[1]];
			if (p[2] + q[2] > -0.15f * size) Glass.line(g, p[0], p[1], q[0], q[1], hp * 1.2f, fine);
		}
		rim(g, size, hue, light);
		if (size > 30) { // light caught on two corners of the table
			float[] p = AT[0], q = AT[3];
			for (int i = 1; i < N; i++) if (AT[i][0] + AT[i][1] < p[0] + p[1]) p = AT[i];
			for (int i = 0; i < N; i++) if (AT[i][0] - AT[i][1] * 0.4f > q[0] - q[1] * 0.4f) q = AT[i];
			float s = 0.75f + 0.25f * (float) Math.sin(turn * 9);
			flare(g, p[0], p[1], size * 0.20f * s, 0xF0FFFFFF);
			flare(g, q[0], q[1], size * 0.11f * (1.6f - s), 0xC8FFFFFF);
		}
	}

	private static void facet(GuiGraphicsExtractor g, float[] p, float[] q, float[] r, int hue, float lit, boolean near, boolean light) {
		int dark = light ? rich(hue) : Glass.lerp(0xFF000000 | rich(hue), 0xFF040618, 0.84f) & 0xFFFFFF;
		int body = light ? Glass.lighten(hue, 0.38f) : Glass.lerp(0xFF000000 | rich(hue), 0xFF0A0F3A, 0.22f) & 0xFFFFFF;
		int fire = light ? 0xFFFFFF : Glass.lighten(hue, 0.62f);
		float k = lit * lit * (3 - 2 * lit);
		int base = k < 0.55f ? Glass.lerp(0xFF000000 | dark, 0xFF000000 | body, k / 0.55f) : Glass.lerp(0xFF000000 | body, 0xFF000000 | fire, (k - 0.55f) / 0.45f * 0.85f);
		int al = Math.round(255 * (near ? light ? 0.58f : 0.60f : light ? 0.62f : 0.86f));
		int a = Glass.argb(al, Glass.lighten(base & 0xFFFFFF, 0.20f * k + 0.05f)), b = Glass.argb(al, base & 0xFFFFFF), c = Glass.argb(al, Glass.lerp(base, 0xFF000000 | dark, 0.55f) & 0xFFFFFF);
		Glass.quad(g, p[0], p[1], a, q[0], q[1], b, r[0], r[1], c, r[0], r[1], c);
	}

	/** The hue at full strength: a pale accent would make grey stones. */
	private static int rich(int rgb) {
		float[] h = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
		return h[1] < 0.08f ? rgb : java.awt.Color.HSBtoRGB(h[0], Math.min(1f, h[1] * 1.35f + 0.12f), h[2]) & 0xFFFFFF;
	}

	private static final float[][] HULL = new float[POINTS.length * 2][];

	/** The outline: a bright fine line with light running out of it. */
	private static void rim(GuiGraphicsExtractor g, float size, int hue, boolean light) {
		float[][] all = AT.clone();
		java.util.Arrays.sort(all, (a, b) -> a[0] != b[0] ? Float.compare(a[0], b[0]) : Float.compare(a[1], b[1]));
		int n = 0;
		for (int i = 0; i < all.length; i++) n = push(all[i], n, 2);
		int low = n + 1;
		for (int i = all.length - 2; i >= 0; i--) n = push(all[i], n, low);
		n--;
		float hp = Glass.hp(), glow = Math.max(2.5f, size * 0.075f);
		int line = Glass.argb(light ? 0xE6 : 0xF0, light ? rich(hue) : Glass.lighten(hue, 0.42f));
		int near = Glass.argb(light ? 0x46 : 0x66, hue), far = hue;
		float mx = 0, my = 0;
		for (int i = 0; i < n; i++) {
			mx += HULL[i][0] / n;
			my += HULL[i][1] / n;
		}
		for (int i = 0; i < n; i++) {
			float[] p = HULL[i], q = HULL[(i + 1) % n];
			float pl = dist(p, mx, my), ql = dist(q, mx, my), pf = 1 + glow / pl, qf = 1 + glow / ql;
			Glass.quad(g, p[0], p[1], near, q[0], q[1], near, mx + (q[0] - mx) * qf, my + (q[1] - my) * qf, far, mx + (p[0] - mx) * pf, my + (p[1] - my) * pf, far);
		}
		for (int i = 0; i < n; i++) Glass.line(g, HULL[i][0], HULL[i][1], HULL[(i + 1) % n][0], HULL[(i + 1) % n][1], hp * (size > 40 ? 2.6f : 1.8f), line);
	}

	private static float dist(float[] p, float x, float y) {
		return Math.max(0.01f, (float) Math.hypot(p[0] - x, p[1] - y));
	}

	private static int push(float[] p, int n, int least) {
		while (n >= least && (HULL[n - 1][0] - HULL[n - 2][0]) * (p[1] - HULL[n - 2][1]) - (HULL[n - 1][1] - HULL[n - 2][1]) * (p[0] - HULL[n - 2][0]) <= 0) n--;
		HULL[n] = p;
		return n + 1;
	}
}
