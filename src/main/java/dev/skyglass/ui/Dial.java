package dev.skyglass.ui;

import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The round instrument of SkyGlass (27.12.2026): a dark tile with a smooth ring that fills clockwise from the top. The pet has it, and the
 * numbers at the top left. Always inside {@code Glass.begin()/end(g)}.
 */
public final class Dial {
	private Dial() {
	}

	/** A round shape, sharp at the screen's own resolution. */
	public static void disc(GuiGraphicsExtractor g, float cx, float cy, float r, int argb) {
		Glass.shape(g, cx - r, cy - r, r * 2, r * 2, r, (px, py) -> argb);
	}

	/** The tile: its shadow, the dark rim the ring lies on ({@code rim} wide), the face inside, and light along its upper edge. */
	public static void tile(GuiGraphicsExtractor g, float cx, float cy, float r, float rim) {
		int tint = Theme.tint();
		disc(g, cx, cy + 1.2f, r + 1.3f, 0x50000000);
		disc(g, cx, cy, r, Glass.argb(0xFF, Glass.lerp(0xFF000000 | tint, 0xFF000000, 0.5f) & 0xFFFFFF));
		disc(g, cx, cy, r - rim, Glass.argb(0xFF, Glass.lighten(tint, 0.13f)));
		Glass.stroke(g, cx - r, cy - r, r * 2, r * 2, r, 1f, (px, py) -> Glass.argb(Math.round(0x70 - 0x50 * (py - cy + r) / (r * 2)), 0xFFFFFF));
	}

	/**
	 * @param from  the colour at the top, {@code to}: the one at its end, where it is brightest
	 * @param flash 0..1, the whole ring in white: something was just reached
	 */
	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, float half, float frac, int from, int to, float flash) {
		Fx.arc(g, cx, cy, r, half * 2, 0, 360, 0x2EFFFFFF);
		float all = 360 * Ui.clamp01(frac);
		if (all < 1) return;
		float light = -99;
		if (Fx.full()) { // now and then a light runs along it
			long t = System.currentTimeMillis() % 4200;
			if (t < 1100) light = (all + 60) * t / 1100f - 30;
		}
		int n = Math.max(1, (int) Math.ceil(all / 12)); // each piece its own colour, so close that it is one run
		for (int i = 0; i < n; i++) {
			float at = all * i / n, mid = all * (i + 0.5f) / n;
			int rgb = Glass.lerp(0xFF000000 | from, 0xFF000000 | to, mid / all);
			float white = Math.max(0.28f * Ui.clamp01(1f - (all - mid) / 40f), Math.max(0.5f * Ui.clamp01(1f - Math.abs(mid - light) / 28f), flash));
			Fx.arc(g, cx, cy, r, half * 2, at, all / n, Glass.lerp(rgb, 0xFFFFFFFF, white));
		}
		double a = Math.toRadians(all - 90); // round at its front
		if (all < 359) disc(g, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, half, Glass.lerp(0xFF000000 | to, 0xFFFFFFFF, Math.max(0.28f, flash)));
	}
}
