package dev.skyglass.ui;

import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * What fills a bar (27.12.2026, asked for: no dark lines in it, all of it like a liquid): one body without marks or gaps, round at its front, light above and
 * deeper below, with a soft shine on it. With effects a breath of light drifts through it, slowly. Always inside {@code Glass.begin()/end(g)}.
 */
public final class Liquid {
	private Liquid() {
	}

	/** One drift from end to end, and how wide its light is. */
	private static final long DRIFT_MS = 5200;
	private static final float WAVE = 26;

	/** How long the filled part is: never shorter than it is high, so its front stays round; nothing at 0. */
	public static float length(float w, float h, float frac) {
		return !(frac > 0.001f) ? 0 : Math.min(w, Math.max(Math.min(h, w), w * Math.min(1f, frac)));
	}

	/** Fills {@code frac} of the bar x, y, w, h in {@code rgb}. */
	public static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float frac, int rgb, float fade) {
		fill(g, x, y, w, h, r, frac, Glass.lerp(0xFF000000 | rgb, 0xFF000000, 0.1f) & 0xFFFFFF, rgb, fade);
	}

	/** The same from one colour at its start to another at its front. */
	public static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float frac, int from, int to, float fade) {
		float len = length(w, h, frac);
		if (len <= 0 || fade <= 0.01f) return;
		boolean deep = h >= 4.5f;
		float up = deep ? 0.24f : 0.12f, down = deep ? 0.14f : 0f;
		int a = 0xFF000000 | from & 0xFFFFFF, b = 0xFF000000 | to & 0xFFFFFF;
		Glass.shape(g, x, y, len, h, Math.min(r, h / 2), (px, py) -> {
			float v = Ui.clamp01((py - y) / h);
			int c = Glass.lerp(a, b, Ui.clamp01((px - x) / len));
			return Glass.mulAlpha(v < 0.5f ? Glass.lerp(c, 0xFFFFFFFF, up * (1 - 2 * v)) : Glass.lerp(c, 0xFF000000, down * (2 * v - 1)), fade);
		});
		if (!deep) return;
		float in = Math.min(r, h / 2);
		if (len > 2 * in + 2) {
			int shine = Glass.mulAlpha(0x5CFFFFFF, fade), gone = Glass.mulAlpha(0x0CFFFFFF, fade);
			float top = y + h * 0.14f, high = h * 0.3f;
			Glass.shape(g, x + in * 0.7f, top, len - in * 1.4f, high, high / 2, (px, py) -> Glass.lerp(shine, gone, Ui.clamp01((py - top) / high)));
		}
		if (Fx.light() && len > WAVE) drift(g, x + in, y, len - 2 * in, h, fade);
	}

	private static void drift(GuiGraphicsExtractor g, float x, float y, float w, float h, float fade) {
		float mid = x - WAVE / 2 + (w + WAVE) * (System.currentTimeMillis() % DRIFT_MS) / DRIFT_MS;
		int lit = Glass.mulAlpha(0x38FFFFFF, fade), clear = 0x00FFFFFF;
		slope(g, x, y, w, h, mid - WAVE / 2, mid, clear, lit);
		slope(g, x, y, w, h, mid, mid + WAVE / 2, lit, clear);
	}

	/** One side of the light, cut to the bar. */
	private static void slope(GuiGraphicsExtractor g, float x, float y, float w, float h, float from, float to, int a, int b) {
		float l = Math.max(x, from), r = Math.min(x + w, to);
		if (r <= l) return;
		int cl = Glass.lerp(a, b, (l - from) / (to - from)), cr = Glass.lerp(a, b, (r - from) / (to - from));
		Glass.quad(g, l, y, cl, l, y + h, cl, r, y + h, cr, r, y, cr);
	}
}
