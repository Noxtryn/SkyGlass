package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared HUD typography, rules and progress tracks. Shapes use the current Glass batch. */
public final class Bands {
	private Bands() {
	}

	/** The room at both sides; how high the head and a band are, the air under a band and above it, the room a line's symbol takes. */
	public static final int PAD = 7, HEAD = 17, BAND = 13, AIR = 2, GAP = 4, SIGN = 11;
	/** The size of a band's name. */
	public static final float BAND_TEXT = 0.85f;
	/** A hint before a value; a note in the head. */
	public static final int DIM = 0xE1E9F5, NOTE = 0xE5ECF8;

	public static int col(int rgb, float a) {
		return Glass.mulAlpha(0xFF000000 | rgb & 0xFFFFFF, a);
	}

	/** Whether a colour is nearly white, grey or black. */
	public static boolean pale(int rgb) {
		int hi = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255)), lo = Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255));
		return hi - lo < 40;
	}

	/** A colour as it can be read on dark glass: the dark ones (an epic's purple, a rare one's blue) as much lighter as they need to be, the hue kept. */
	public static int readable(int rgb) {
		float light = (0.2126f * (rgb >> 16 & 255) + 0.7152f * (rgb >> 8 & 255) + 0.0722f * (rgb & 255)) / 255f;
		float least = pale(rgb) ? 0.68f : 0.55f; // a grey one needs more: it has no colour to stand out by
		return light >= least ? rgb & 0xFFFFFF : Glass.lighten(rgb, (least - light) / (1f - light));
	}

	/** The colour a line's symbol has: its value's - or, where that is nearly white, its category's. */
	public static int signColor(int rgb, int category) {
		return (pale(rgb) ? category : rgb) & 0xFFFFFF;
	}

	/** A line's name: light, with a breath of its symbol's colour. */
	public static int nameColor(int sign) {
		return Glass.lerp(0xFFC6CEDC, 0xFF000000 | sign, 0.2f) & 0xFFFFFF;
	}

	public static int bandSign(int rgb) {
		return Glass.lighten(rgb, 0.3f);
	}

	public static int bandName(int rgb) {
		return Glass.lighten(readable(rgb), Theme.classic() ? 0.12f : 0.41f);
	}

	public static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int left, int right) {
		Glass.quad(g, x, y, left, x, y + h, left, x + w, y + h, right, x + w, y, right);
	}

	/** A fine line one screen pixel thick - in Classic. Glassy has no lines inside a card (27.12.2026, asked for): the room between its parts says it. */
	public static void hairline(GuiGraphicsExtractor g, float x, float y, float w, int argb, float a) {
		if (!Theme.classic()) return;
		int c = Glass.mulAlpha(argb, a);
		box(g, x, y, w, Ui.hair(), c, c);
	}

	/** A single fading rule, in Classic only as every line. No tinted title surfaces or side strips. */
	public static void rule(GuiGraphicsExtractor g, float x, float y, float width, int rgb, float alpha) {
		if (width > 0 && Theme.classic()) box(g, x, y, width, Ui.hair(), col(rgb, alpha * 0.55f), col(rgb, alpha * 0.08f));
	}

	/** Keep the hue of resource colours and lift small type over clear glass. */
	public static int glassInk(int argb) {
		if (Theme.classic()) return argb;
		float y = ((argb >> 16 & 255) * 0.21f + (argb >> 8 & 255) * 0.72f + (argb & 255) * 0.07f);
		float floor = 218 + 20 * Math.max(0, 0.75f - Theme.opacity());
		if (y >= floor) return argb;
		return (argb & 0xFF000000) | Glass.lighten(argb, (floor - y) / (255 - y));
	}

	public static void head(GuiGraphicsExtractor g, float x, float y, float w, float radius, int rgb, float a) {
		rule(g, x + PAD, y + HEAD, w - 2 * PAD, bandName(rgb), a);
	}

	public static void field(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float a) {
		if (!Theme.classic()) rule(g, x + PAD, y + h - 2, w - 2 * PAD, rgb, a);
	}

	// These thin bars have no moving shine. Keep their exact local coordinates so the rounded edges stay pixel-identical.
	private record Meter(float x, float y, float width, float fraction, int ink, float pixel) {}

	public static void stillMeter(GuiGraphicsExtractor g, float x, float y, float width, float fraction, int ink) {
		if (Theme.classic()) {
			meter(g, x, y, width, fraction, ink, 1f);
			return;
		}
		Glass.kept(g, new Meter(x, y, width, fraction, ink, Glass.hp()), 0, 0,
				() -> meter(g, x, y, width, fraction, ink, 1f));
	}

	public static void meter(GuiGraphicsExtractor g, float x, float y, float width, float fraction, int rgb, float alpha) {
		if (!Theme.classic()) { // 27.12.2026: round, on a track of its own
			int back = Glass.mulAlpha(0x26FFFFFF, alpha);
			Glass.shape(g, x, y - 0.5f, width, 3, 1.5f, (px, py) -> back);
			Liquid.fill(g, x, y - 0.5f, width, 3, 1.5f, fraction, readable(rgb), Glass.lighten(readable(rgb), 0.32f), alpha);
			return;
		}
		hairline(g, x, y, width, 0x42FFFFFF, alpha);
		if (fraction > 0) {
			int color = readable(rgb);
			box(g, x, y, width * Math.min(fraction, 1f), 2, col(color, alpha), col(Glass.lighten(color, 0.32f), alpha));
		}
	}
}
