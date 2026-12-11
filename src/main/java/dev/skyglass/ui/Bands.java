package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * What the scoreboard and the HUD's cards are made of in Glassy since 7.12.2026 (asked for: clearer, more colours, more structure, on every
 * HUD the same): the head - the panel's top in its colour -, a band in its own colour over every category, and the colours a line's symbol and
 * name take from its value. The shapes go into the open batch ({@link Glass#begin}).
 */
public final class Bands {
	private Bands() {
	}

	/** The room at both sides; how high the head and a band are, the air under a band and above it, the room a line's symbol takes. */
	public static final int PAD = 7, HEAD = 17, BAND = 13, AIR = 2, GAP = 4, SIGN = 11;
	/** The size of a band's name. */
	public static final float BAND_TEXT = 0.85f;
	/** A hint before a value; a note in the head. */
	public static final int DIM = 0x8792A8, NOTE = 0xA9B2C4;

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
		return Glass.lighten(rgb, 0.62f);
	}

	public static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int left, int right) {
		Glass.quad(g, x, y, left, x, y + h, left, x + w, y + h, right, x + w, y, right);
	}

	/** A fine line one screen pixel thick. */
	public static void hairline(GuiGraphicsExtractor g, float x, float y, float w, int argb, float a) {
		int c = Glass.mulAlpha(argb, a);
		box(g, x, y, w, Ui.hair(), c, c);
	}

	/** A category's band: a bar in its colour at the edge, the colour running out to the right, a fine light on top. In Classic's windows a flat strip. */
	public static void band(GuiGraphicsExtractor g, float x, float y, float w, int rgb, float a) {
		if (Theme.classic()) {
			int flat = Glass.mulAlpha(Theme.F_CARD, a);
			box(g, x, y, w, BAND, flat, flat);
			return;
		}
		box(g, x, y, w, BAND, Glass.mulAlpha(Glass.argb(0x78, rgb), a), Glass.mulAlpha(Glass.argb(0x0E, rgb), a));
		box(g, x, y, 2, BAND, col(rgb, a), col(rgb, a));
		int light = Glass.lighten(rgb, 0.3f);
		box(g, x, y, w, Ui.hair(), Glass.mulAlpha(Glass.argb(0x90, light), a), Glass.argb(0, light));
	}

	/** A small capsule or bar of its own (a pill, a miniboss), {@code r} round: its whole field in the colour, running out to the right. Over its pane. */
	public static void field(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float a) {
		if (Theme.classic()) return;
		int from = Glass.argb(0x78, rgb), to = Glass.argb(0x12, rgb);
		Glass.shape(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), (px, py) -> Glass.mulAlpha(Glass.lerp(from, to, Ui.clamp01((px - x) / w)), a));
	}

	/** Behind the title of a panel at x, y, {@code w} wide: its top in the colour, running out to the right, the corners the panel's, a line under it. In Classic's windows the line alone. */
	public static void head(GuiGraphicsExtractor g, float x, float y, float w, float radius, int rgb, float a) {
		if (Theme.classic()) {
			hairline(g, x + PAD, y + HEAD + 1, w - 2 * PAD, Theme.F_LINE, a);
			return;
		}
		float l = x + 1, t = y + 1, wide = w - 2, high = HEAD + 1, r = Math.max(0, radius - 1);
		int from = Glass.argb(0x88, rgb), to = Glass.argb(0x18, rgb);
		float px = l, pt = t + r;
		int n = r <= 0 ? 0 : 6;
		for (int i = 1; i <= 2 * n + 1; i++) { // in slices: round the left corner, across, round the right one
			boolean left = i <= n;
			double turn = (left ? i : i - n - 1) / (double) Math.max(1, n) * Math.PI / 2;
			float nx = left ? l + r - (float) Math.cos(turn) * r : l + wide - r + (float) Math.sin(turn) * r;
			float nt = t + r - (float) (left ? Math.sin(turn) : Math.cos(turn)) * r;
			int c0 = Glass.mulAlpha(Glass.lerp(from, to, (px - l) / wide), a), c1 = Glass.mulAlpha(Glass.lerp(from, to, (nx - l) / wide), a);
			Glass.quad(g, px, pt, c0, px, t + high, c0, nx, t + high, c1, nx, nt, c1);
			px = nx;
			pt = nt;
		}
		box(g, l, t + high - 1, wide, 1, col(rgb, a), Glass.argb(0, rgb));
	}
}
