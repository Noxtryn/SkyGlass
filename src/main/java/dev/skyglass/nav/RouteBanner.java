package dev.skyglass.nav;

import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The moving banner of a route card (docs/ROUTES-DASHBOARD.md, R2). Minecraft plays no video files, so the banner is drawn live:
 * a small scene for the kind of material on the banner's own colour - facets and glints for gemstones, glittering specks for ores,
 * falling leaves for wood, drifting snow for ice, rising embers for the Crimson Isle, slow waves for everything else - and a band
 * of light that crosses it now and then.
 * <p>Everything is a handful of quads in the batch that is already open for the card: a moving banner is not one GUI element more.
 * Nothing is remembered or allocated per frame - each speck's place comes from the card's seed and the time. {@code motion}:
 * 0 the scene stands still (still a picture, not an empty field), 1 calm, 2 lively (the card under the mouse or the chosen one).
 */
public final class RouteBanner {
	private RouteBanner() {
	}

	/** What moves on a banner. */
	public enum Scene {
		GEM, ORE, LEAVES, SNOW, EMBERS, WAVES
	}

	/** The scene of a banner, from what {@link RouteArt} shows on it. */
	public static Scene scene(RouteArt.Art art) {
		return switch (art.key()) {
			case "ruby", "amber", "sapphire", "jade", "amethyst", "topaz", "jasper", "opal", "aquamarine", "citrine", "onyx", "peridot", "gemstone", "rift", "fairy" -> Scene.GEM;
			case "coal", "diamond", "lapis", "emerald", "redstone", "gold", "iron", "tungsten", "umber", "mithril", "titanium", "obsidian", "relic", "end" -> Scene.ORE;
			case "fig", "mangrove", "forest", "stem", "farm", "hub", "hive", "web" -> Scene.LEAVES;
			case "glacite" -> Scene.SNOW;
			case "crimson", "lantern" -> Scene.EMBERS;
			default -> Scene.WAVES;
		};
	}

	/** Seconds that keep running, small enough to stay exact as a float. */
	public static float clock() {
		return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f;
	}

	/** A number from 0 to 1 that is always the same for this card, this speck and this use. */
	static float rnd(int seed, int i, int salt) {
		int h = seed * 0x9E3779B1 + i * 0x85EBCA6B + salt * 0xC2B2AE35;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		h *= 0x297A2D39;
		h ^= h >>> 15;
		return (h >>> 8) / (float) (1 << 24);
	}

	private static float frac(float v) {
		return v - (float) Math.floor(v);
	}

	private static int white(float alpha) {
		return (Math.round(Math.clamp(alpha, 0f, 1f) * 255) << 24) | 0xFFFFFF;
	}

	private static int tint(int rgb, float alpha) {
		return (Math.round(Math.clamp(alpha, 0f, 1f) * 255) << 24) | (rgb & 0xFFFFFF);
	}

	private static void rect(GuiGraphicsExtractor g, float x, float y, float w, float h, int c) {
		Glass.quad(g, x, y, c, x + w, y, c, x + w, y + h, c, x, y + h, c);
	}

	/**
	 * Draws the scene into the banner's field (the caller has drawn the field's colour and has a batch open).
	 * {@code time}: {@link #clock()}, the same for every card of a frame.
	 */
	public static void draw(GuiGraphicsExtractor g, RouteArt.Art art, int x, int y, int w, int h, int seed, int motion, float time) {
		float t = motion == 0 ? rnd(seed, 0, 9) * 40f : time * (motion == 2 ? 1f : .45f) + rnd(seed, 0, 9) * 40f;
		float left = x + 3, top = y + 2, wide = w - 6, high = h - 4; // inside the rounded corners
		int light = Glass.lighten(art.rgb(), .55f);
		switch (scene(art)) {
			case GEM -> gem(g, left, top, wide, high, seed, t, light);
			case ORE -> ore(g, left, top, wide, high, seed, t, light);
			case LEAVES -> fall(g, left, top, wide, high, seed, t, light, 7, 9f, true);
			case SNOW -> fall(g, left, top, wide, high, seed, t, 0xFFFFFF, 11, 6f, false);
			case EMBERS -> embers(g, left, top, wide, high, seed, t);
			default -> waves(g, left, top, wide, high, seed, t, light);
		}
		if (motion > 0) sheen(g, left, top, wide, high, seed, time, motion == 2 ? .16f : .09f);
	}

	/** Large facets that drift, and glints that light up and go out. */
	private static void gem(GuiGraphicsExtractor g, float x, float y, float w, float h, int seed, float t, int light) {
		for (int i = 0; i < 3; i++) {
			float size = h * (.55f + .5f * rnd(seed, i, 1));
			float cx = x + frac(rnd(seed, i, 2) + t * (.010f + .008f * i)) * (w + size) - size / 2, cy = y + h * (.25f + .5f * rnd(seed, i, 3));
			float l = Math.max(x, cx - size / 2), r = Math.min(x + w, cx + size / 2);
			if (r <= l) continue;
			// a diamond, cut to the field's sides: bright on its upper left edge, clear at the bottom
			float ty = Math.max(y, cy - size / 2), by = Math.min(y + h, cy + size / 2);
			int a = tint(light, .16f), clear = tint(light, 0f);
			Glass.quad(g, Math.clamp(cx, l, r), ty, a, r, Math.clamp(cy, ty, by), tint(light, .06f), Math.clamp(cx, l, r), by, clear, l, Math.clamp(cy, ty, by), tint(light, .10f));
		}
		for (int i = 0; i < 6; i++) {
			float glow = (float) Math.sin(t * (1.1f + rnd(seed, i, 4)) + rnd(seed, i, 5) * 6.283f);
			if (glow <= 0) continue;
			float a = glow * glow * glow * .9f, gx = x + 6 + rnd(seed, i, 6) * (w - 12), gy = y + 5 + rnd(seed, i, 7) * (h - 10), s = 1.5f + 2.5f * a;
			rect(g, gx - s, gy - .4f, s * 2, .8f, white(a));
			rect(g, gx - .4f, gy - s, .8f, s * 2, white(a));
		}
	}

	/** Specks in the rock that catch the light one after the other. */
	private static void ore(GuiGraphicsExtractor g, float x, float y, float w, float h, int seed, float t, int light) {
		for (int i = 0; i < 14; i++) {
			float gx = x + 3 + rnd(seed, i, 1) * (w - 8), gy = y + 3 + rnd(seed, i, 2) * (h - 8), s = 1.5f + rnd(seed, i, 3) * 1.5f;
			float glow = .5f + .5f * (float) Math.sin(t * (.8f + rnd(seed, i, 4)) + rnd(seed, i, 5) * 6.283f);
			rect(g, gx, gy, s, s, tint(light, .10f + .45f * glow * glow));
			if (glow > .92f) rect(g, gx - 1, gy + s / 2 - .4f, s + 2, .8f, white((glow - .92f) * 9f));
		}
	}

	/** Leaves (swaying) or snow (straight) that fall and come back at the top. */
	private static void fall(GuiGraphicsExtractor g, float x, float y, float w, float h, int seed, float t, int rgb, int count, float speed, boolean sway) {
		for (int i = 0; i < count; i++) {
			float down = frac(rnd(seed, i, 1) + t * speed * (.6f + .8f * rnd(seed, i, 2)) / Math.max(1f, h));
			float gx = x + 3 + rnd(seed, i, 3) * (w - 8) + (sway ? (float) Math.sin(t * 1.3f + rnd(seed, i, 4) * 6.283f) * 4f : -down * 6f);
			float gy = y + down * (h - 3);
			if (gx < x || gx > x + w - 3) continue;
			float a = (float) Math.sin(down * Math.PI); // in at the top, out at the bottom
			if (sway) {
				float turn = (float) Math.sin(t * 2f + i) * 1.2f; // a leaf: a small quad that tilts
				Glass.quad(g, gx, gy - turn * .5f, tint(rgb, .55f * a), gx + 3, gy + turn * .5f, tint(rgb, .55f * a), gx + 3, gy + 1.6f + turn * .5f, tint(rgb, .30f * a), gx, gy + 1.6f - turn * .5f, tint(rgb, .30f * a));
			} else rect(g, gx, gy, 1.4f, 1.4f, tint(rgb, .70f * a));
		}
	}

	private static void embers(GuiGraphicsExtractor g, float x, float y, float w, float h, int seed, float t) {
		for (int i = 0; i < 10; i++) {
			float up = frac(rnd(seed, i, 1) + t * (.10f + .14f * rnd(seed, i, 2)));
			float gx = x + 3 + rnd(seed, i, 3) * (w - 8) + (float) Math.sin(t * 1.7f + i) * 2f, gy = y + h - 2 - up * (h - 3);
			if (gx < x || gx > x + w - 2) continue;
			rect(g, gx, gy, 1.5f, 1.5f, tint(up < .5f ? 0xFFC04A : 0xFF7A2E, (1f - up) * .85f));
		}
	}

	/** Two slow waves along the bottom. */
	private static void waves(GuiGraphicsExtractor g, float x, float y, float w, float h, int seed, float t, int light) {
		int steps = 16;
		for (int layer = 0; layer < 2; layer++) {
			float base = y + h * (.62f + .14f * layer), amp = h * .10f, speed = layer == 0 ? .7f : -.45f, phase = rnd(seed, layer, 1) * 6.283f;
			int c = tint(light, layer == 0 ? .10f : .07f);
			float px = x, py = base + (float) Math.sin(phase + t * speed) * amp;
			for (int i = 1; i <= steps; i++) {
				float nx = x + w * i / steps, ny = base + (float) Math.sin(phase + t * speed + i * .55f) * amp;
				Glass.quad(g, px, py, c, nx, ny, c, nx, y + h, c, px, y + h, c);
				px = nx;
				py = ny;
			}
		}
	}

	/** A soft band of light that crosses the banner every few seconds. */
	private static void sheen(GuiGraphicsExtractor g, float x, float y, float w, float h, int seed, float time, float strength) {
		float period = 5.5f + rnd(seed, 0, 20) * 3f, at = frac(time / period + rnd(seed, 0, 21));
		if (at > .45f) return; // it crosses in under half of its time and rests for the other half
		float band = w * .22f, mid = x - band + (at / .45f) * (w + 2 * band);
		float l = Math.max(x, mid - band), r = Math.min(x + w, mid + band), m = Math.clamp(mid, l, r);
		if (r <= l) return;
		// bright in the middle, clear at both sides; where the field cuts it, as bright as it is there
		int la = white(strength * (1f - (mid - l) / band)), ra = white(strength * (1f - (r - mid) / band)), ma = white(strength * (m == mid ? 1f : 1f - Math.abs(m - mid) / band));
		if (m > l) Glass.quad(g, l, y, la, m, y, ma, m, y + h, ma, l, y + h, la);
		if (r > m) Glass.quad(g, m, y, ma, r, y, ra, r, y + h, ra, m, y + h, ma);
	}
}
