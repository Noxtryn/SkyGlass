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

	/** The rounded rectangle row by row (the corner rows anti-aliased): only rectangles, collected into the open batch. */
	private static void roundRows(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int top, int bottom) {
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		boolean flat = top == bottom;
		if (r == 0) {
			if (flat) rect(g, x, y, x + w, y + h, top);
			else grad(g, x, y, x + w, y + h, top, bottom);
			return;
		}
		if (r <= 2) { // cheap path for small tiles: just cut the corner pixels
			int c = flat ? top : lerp(top, bottom, 0.5f);
			rect(g, x + 1, y, x + w - 1, y + h, c);
			rect(g, x, y + 1, x + 1, y + h - 1, c);
			rect(g, x + w - 1, y + 1, x + w, y + h - 1, c);
			return;
		}
		for (int i = 0; i < r; i++) {
			float dy = r - (i + 0.5f);
			float inset = r - (float) Math.sqrt(r * r - dy * dy);
			int ix = (int) Math.ceil(inset);
			float cov = ix - inset;
			int cTop = flat ? top : lerp(top, bottom, (i + 0.5f) / h);
			int cBot = flat ? top : lerp(top, bottom, (h - i - 0.5f) / h);
			int yTop = y + i;
			int yBot = y + h - 1 - i;
			rect(g, x + ix, yTop, x + w - ix, yTop + 1, cTop);
			rect(g, x + ix, yBot, x + w - ix, yBot + 1, cBot);
			if (cov > 0.04f && ix > 0) {
				int pt = mulAlpha(cTop, cov);
				int pb = mulAlpha(cBot, cov);
				rect(g, x + ix - 1, yTop, x + ix, yTop + 1, pt);
				rect(g, x + w - ix, yTop, x + w - ix + 1, yTop + 1, pt);
				rect(g, x + ix - 1, yBot, x + ix, yBot + 1, pb);
				rect(g, x + w - ix, yBot, x + w - ix + 1, yBot + 1, pb);
			}
		}
		if (flat) {
			rect(g, x, y + r, x + w, y + h - r, top);
		} else {
			grad(g, x, y + r, x + w, y + h - r, lerp(top, bottom, (float) r / h), lerp(top, bottom, (float) (h - r) / h));
		}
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
		if (r <= 1) {
			rect(g, x + 1, y, x + w - 1, y + 1, color);
			rect(g, x + 1, y + h - 1, x + w - 1, y + h, color);
			rect(g, x, y + 1, x + 1, y + h - 1, color);
			rect(g, x + w - 1, y + 1, x + w, y + h - 1, color);
			return;
		}
		rect(g, x + r, y, x + w - r, y + 1, color);
		rect(g, x + r, y + h - 1, x + w - r, y + h, color);
		rect(g, x, y + r, x + 1, y + h - r, color);
		rect(g, x + w - 1, y + r, x + w, y + h - r, color);
		int ri = r - 1;
		for (int i = 0; i < r; i++) {
			float dy = r - (i + 0.5f);
			float outer = r - (float) Math.sqrt(r * r - dy * dy);
			float inner = dy >= ri ? r : 1 + (ri - (float) Math.sqrt(ri * ri - dy * dy));
			int o = (int) Math.ceil(outer);
			int in = Math.min(r, Math.max((int) Math.ceil(inner), o + 1));
			float cov = o - outer;
			int yTop = y + i;
			int yBot = y + h - 1 - i;
			rect(g, x + o, yTop, x + in, yTop + 1, color);
			rect(g, x + w - in, yTop, x + w - o, yTop + 1, color);
			rect(g, x + o, yBot, x + in, yBot + 1, color);
			rect(g, x + w - in, yBot, x + w - o, yBot + 1, color);
			if (cov > 0.05f && o > 0) {
				int c = mulAlpha(color, cov);
				rect(g, x + o - 1, yTop, x + o, yTop + 1, c);
				rect(g, x + w - o, yTop, x + w - o + 1, yTop + 1, c);
				rect(g, x + o - 1, yBot, x + o, yBot + 1, c);
				rect(g, x + w - o, yBot, x + w - o + 1, yBot + 1, c);
			}
		}
	}

	/** Soft drop shadow made of a few translucent rounded rectangles (lighter or none, as the theme wants). */
	public static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int spread, int alpha) {
		float s = Theme.shadow();
		if (s <= 0f) return;
		alpha = Math.round(alpha * s);
		begin();
		try {
			for (int k = spread; k >= 1; k--) {
				int a = Math.max(1, alpha * (spread - k + 1) / (spread * (spread + 1) / 2 + 1));
				round(g, x - k, y - k + 2, w + 2 * k, h + 2 * k, r + k, argb(a, 0x000000));
			}
		} finally {
			end(g);
		}
	}

	// ---------------------------------------------------------------- glass widgets ----------------------------

	/** Big frosted-glass panel (in the theme's look). */
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		GlassConfig c = GlassConfig.get();
		Theme t = Theme.cur();
		if (Theme.shaped()) { // SkySupra, Bare, Block: their own shapes (a screen's panel always keeps a base under its text)
			Theme.surface(g, x, y, w, h, r, 1f, true, true);
			return;
		}
		if (t != Theme.GLASSY) {
			begin();
			try {
				int tint = Theme.tint();
				switch (t) {
					case CLASSIC -> { // Minecraft's tooltip: near-black purple, the purple frame inside the edge
						round(g, x, y, w, h, r, 0xF0000000 | tint);
						Theme.frame(g, x, y, w, h, Theme.frameTop(-1), Theme.frameBottom(-1));
					}
					case SOLID -> {
						shadow(g, x, y, w, h, r, 4, 46);
						round(g, x, y, w, h, r, argb(0xF4, lighten(tint, 0.07f)), argb(0xF4, lerp(0xFF000000 | tint, 0xFF000000, 0.25f) & 0xFFFFFF));
						outline(g, x, y, w, h, r, 0x3AFFFFFF);
					}
					default -> round(g, x, y, w, h, r, argb(Math.round(255 * Math.min(0.9f, 0.25f + Theme.opacity())), tint)); // Minimal: a dark wash
				}
			} finally {
				end(g);
			}
			return;
		}
		float o = c.glassOpacity;
		int topTint = argb(Math.round(255 * o * 0.80f), lighten(c.tint, 0.10f));
		int botTint = argb(Math.round(255 * o), c.tint);
		begin();
		try {
			shadow(g, x, y, w, h, r, 5, 46);
			round(g, x, y, w, h, r, topTint, botTint);
			// frosted sheen on the upper part
			int sheenH = Math.max(r * 2, h / 3);
			round(g, x + 1, y + 1, w - 2, Math.min(sheenH, h - 2), Math.max(1, r - 1), 0x2CFFFFFF, 0x05FFFFFF);
			outline(g, x, y, w, h, r, 0x4DFFFFFF);
			// specular line
			if (w > r * 4) rect(g, x + r + 1, y + 1, x + w - r - 1, y + 2, 0x38FFFFFF);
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
		if (Theme.cur() == Theme.SUPRA) { // night blue, its gold brighter under the mouse and when chosen
			begin();
			try {
				Theme.supraBody(g, x, y, w, h, r, 1f);
				outline(g, x, y, w, h, r, lerp(argb(0xA0, Theme.GOLD_DARK), argb(0xFF, Theme.GOLD), selected ? 1f : hover));
				if (selected) outline(g, x - 1, y - 1, w + 2, h + 2, r + 1, argb(0x60, Theme.GOLD));
			} finally {
				end(g);
			}
			return;
		}
		if (Theme.cur() == Theme.BARE || Theme.cur() == Theme.BLOCK) { // no glass: a line (Bare) or a flat block with a stripe (Block)
			begin();
			try {
				if (Theme.cur() == Theme.BLOCK) rect(g, x, y, x + w, y + h, argb(0xD8, Theme.tint()));
				rect(g, x, y, x + (Theme.cur() == Theme.BLOCK ? 3 : 1), y + h, lerp(argb(0x80, accent), argb(0xFF, accent), selected ? 1f : hover));
			} finally {
				end(g);
			}
			return;
		}
		begin();
		try {
			round(g, x, y, w, h, r, top, bot);
			int border = selected ? argb(0xE0, accent) : lerp(0x34FFFFFF, argb(0xB0, accent), hover);
			outline(g, x, y, w, h, r, border);
			if (selected) outline(g, x - 1, y - 1, w + 2, h + 2, r + 1, argb(0x45, accent));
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
