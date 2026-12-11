package dev.skyglass.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The text of one layer, written after its shapes: shapes go into one batch ({@code Glass.begin/end}), and no text may be drawn
 * while a batch is open - so text is queued here while laying out and drawn in one go after the batch. Sizes are whole numbers only
 * (1 = body, 2 = large title), so the pixel font stays sharp.
 */
public final class Texts {
	private String[] str = new String[128];
	private int[] xs = new int[128], ys = new int[128], cols = new int[128];
	private byte[] sizes = new byte[128];
	private int n;

	public void add(String s, int x, int y, int argb) {
		add(s, x, y, argb, 1);
	}

	public void add(String s, int x, int y, int argb, int size) {
		if (s == null || s.isEmpty() || (argb >>> 24) < 10) return; // (almost) invisible: nothing to draw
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
