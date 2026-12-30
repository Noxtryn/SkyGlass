package dev.skyglass.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The text of one layer, written after its shapes: shapes go into one batch ({@code Glass.begin/end}), and no text may be drawn
 * while a batch is open - so text is queued here while laying out and drawn in one go after the batch. Sizes are whole numbers only
 * (1 = body, 2 = large title, 3 = the head of a page), so the pixel font stays sharp.
 */
public final class Texts {
	private String[] str = new String[128];
	private int[] xs = new int[128], ys = new int[128], cols = new int[128];
	private byte[] sizes = new byte[128];
	private int n;
	/** On clear glass the quiet greys are lighter, or one could not read them over the world. */
	public boolean clear;

	private static final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap BRIGHT = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();

	/** A coloured word (the accent, a green "Active") as one can read it on clear glass over a bright world. Greys, and dark ink on a bright field, stay. */
	public static int bright(int rgb) {
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 60) return rgb;
		int to = BRIGHT.getOrDefault(rgb, -1);
		if (to >= 0) return to;
		to = rgb;
		for (int i = 0; i < 30 && dev.skyglass.gui.Tone.contrast(to, 0x6A6D73) < 3.3; i++) to = dev.skyglass.gui.Glass.lerp(0xFF000000 | to, 0xFFFFFFFF, 0.06f) & 0xFFFFFF;
		if (BRIGHT.size() > 512) BRIGHT.clear();
		BRIGHT.put(rgb, to);
		return to;
	}

	public void add(String s, int x, int y, int argb) {
		add(s, x, y, argb, 1);
	}

	public void add(String s, int x, int y, int argb, int size) {
		if (s == null || s.isEmpty() || (argb >>> 24) < 10) return; // (almost) invisible: nothing to draw
		boolean clear = this.clear || dev.skyglass.gui.Theme.soft() && !dev.skyglass.gui.Theme.classic();
		if (clear && ((argb ^ Ui.SECONDARY) & 0xFFFFFF) == 0) argb = argb & 0xFF000000 | (Ui.WINDOW_NOTE & 0xFFFFFF);
		else if (((argb ^ Ui.TERTIARY) & 0xFFFFFF) == 0) {
			if (clear) argb = argb & 0xFF000000 | 0xB4BCCA;
			else if (dev.skyglass.gui.Theme.classic()) argb = argb & 0xFF000000 | 0x757984;
		} else if (clear && !dev.skyglass.gui.Tone.light()) argb = argb & 0xFF000000 | bright(argb & 0xFFFFFF);
		if (n == str.length) {
			int m = n * 2;
			str = java.util.Arrays.copyOf(str, m);
			xs = java.util.Arrays.copyOf(xs, m);
			ys = java.util.Arrays.copyOf(ys, m);
			cols = java.util.Arrays.copyOf(cols, m);
			sizes = java.util.Arrays.copyOf(sizes, m);
		}
		str[n] = s;
		xs[n] = x;
		ys[n] = y;
		cols[n] = argb;
		sizes[n] = (byte) Math.max(1, size);
		n++;
	}

	/** Draws everything queued (no shadow: SkyGlass's own windows always have a dense base; Classic's HUD gets the game's, mixin/GuiGraphicsExtractorMixin) and empties the queue. */
	public void flush(GuiGraphicsExtractor g, Font font) {
		boolean shadow = false;
		for (int i = 0; i < n; i++) {
			if (sizes[i] == 1) g.text(font, str[i], xs[i], ys[i], cols[i], shadow);
			else {
				g.pose().pushMatrix();
				g.pose().translate(xs[i], ys[i]);
				g.pose().scale(sizes[i], sizes[i]);
				g.text(font, str[i], 0, 0, cols[i], shadow);
				g.pose().popMatrix();
			}
			str[i] = null;
		}
		n = 0;
	}

	/** {@code s} cut to {@code max} pixels with an ellipsis. */
	public static String fit(Font font, String s, int max) {
		if (font.width(s) <= max) return s;
		String dots = "…";
		return font.plainSubstrByWidth(s, Math.max(0, max - font.width(dots))) + dots;
	}

	/** {@code s} broken into lines of at most {@code max} pixels, at spaces. */
	public static java.util.List<String> wrap(Font font, String s, int max) {
		java.util.List<String> out = new java.util.ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String w : s.split(" ")) {
			String next = line.isEmpty() ? w : line + " " + w;
			if (!line.isEmpty() && font.width(next) > max) {
				out.add(line.toString());
				line = new StringBuilder(w);
			} else {
				line = new StringBuilder(next);
			}
		}
		if (!line.isEmpty()) out.add(line.toString());
		return out;
	}
}
