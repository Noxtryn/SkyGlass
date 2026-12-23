package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * SkyGlass's own symbols: small pixel glyphs (mostly 9 x 9), one colour. Drawn as rectangles into the open shape batch (no extra GUI
 * element); each row of a glyph is kept as runs, so a symbol is only a handful of rectangles. In the settings they stand white on a
 * coloured rounded square ({@link #tile}). The signs of the controls - cross, tick, plus, chevrons, the magnifier - are smooth lines since 6.12.2026.
 */
public final class Symbols {
	private Symbols() {
	}

	/** One glyph: its size and its lit pixels as runs (row, from, to) - worked out once. */
	public static final class Glyph {
		public final int w, h;
		private final int[] runs;
		/** Drawn as lines instead of pixels: each {x, y, x, y ...} in the glyph's own pixels; and a ring {x, y, radius} (the magnifier's glass). */
		private float[][] lines;
		private float[] ring;

		Glyph lines(float[]... l) {
			lines = l;
			return this;
		}

		Glyph ring(float x, float y, float r) {
			ring = new float[] {x, y, r};
			return this;
		}

		Glyph(String... rows) {
			h = rows.length;
			int width = 0;
			java.util.List<Integer> r = new java.util.ArrayList<>();
			for (int y = 0; y < rows.length; y++) {
				String row = rows[y];
				width = Math.max(width, row.length());
				int x = 0;
				while (x < row.length()) {
					if (row.charAt(x) != '#') {
						x++;
						continue;
					}
					int start = x;
					while (x < row.length() && row.charAt(x) == '#') x++;
					r.add(y);
					r.add(start);
					r.add(x);
				}
			}
			w = width;
			runs = r.stream().mapToInt(Integer::intValue).toArray();
		}
	}

	public static final Glyph GEAR = new Glyph(
			"....#....",
			".#.###.#.",
			"..#####..",
			".##...##.",
			"###...###",
			".##...##.",
			"..#####..",
			".#.###.#.",
			"....#....");
	public static final Glyph APPEARANCE = new Glyph(
			"...###...",
			".##.####.",
			".#..####.",
			"#...#####",
			"#...#####",
			"#...#####",
			".#..####.",
			".##.####.",
			"...###...");
	public static final Glyph BELL = new Glyph(
			"....#....",
			"..#####..",
			".#######.",
			".#######.",
			".#######.",
			".#######.",
			"#########",
			".........",
			"...###...");
	public static final Glyph GRID = new Glyph(
			"####.####",
			"####.####",
			"####.####",
			"####.####",
			".........",
			"####.####",
			"####.####",
			"####.####",
			"####.####");
	public static final Glyph LIST = new Glyph(
			".........",
			"##.######",
			".........",
			"##.######",
			".........",
			"##.######",
			".........",
			"##.######",
			".........");
	public static final Glyph PERSON = new Glyph(
			"...###...",
			"..#####..",
			"..#####..",
			"...###...",
			".........",
			"..#####..",
			".#######.",
			"#########",
			"#########");
	public static final Glyph BUBBLE = new Glyph(
			".#######.",
			"#########",
			"#########",
			"#########",
			"#########",
			".#######.",
			".##......",
			"##.......",
			".........");
	public static final Glyph BAG = new Glyph(
			"...###...",
			"..#...#..",
			"..#...#..",
			"#########",
			"#########",
			"#########",
			"#########",
			"#########",
			".#######.");
	public static final Glyph CHEST = new Glyph(
			".#######.",
			"#########",
			"#########",
			".........",
			"####.####",
			"###...###",
			"####.####",
			"#########",
			".#######.");
	public static final Glyph ARROW = new Glyph(
			".......##",
			".....####",
			"...#####.",
			".#######.",
			"#######..",
			"....###..",
			"....##...",
			"....#....",
			"....#....");
	public static final Glyph CHART = new Glyph(
			".......##",
			".......##",
			"....##.##",
			"....##.##",
			".##.##.##",
			".##.##.##",
			".##.##.##",
			".##.##.##",
			".........");
	public static final Glyph KEYBOARD = new Glyph(
			".........",
			"#########",
			"#.#.#.#.#",
			"#########",
			"#.#.#.#.#",
			"#########",
			"##.....##",
			"#########",
			".........");
	/** 1.56.11: a mouse pointer. */
	public static final Glyph CURSOR = new Glyph(
			"#........",
			"##.......",
			"###......",
			"####.....",
			"#####....",
			"######...",
			"####.....",
			"#..##....",
			"....##...");
	public static final Glyph PICKAXE = new Glyph(
			".#######.",
			"##..#..##",
			"#...#...#",
			"....#....",
			"....#....",
			"....#....",
			"....#....",
			"....#....",
			".........");
	public static final Glyph SWORD = new Glyph(
			"....#....",
			"...###...",
			"...###...",
			"...###...",
			"...###...",
			"...###...",
			".#######.",
			"....#....",
			"...###...");
	public static final Glyph FISH = new Glyph(
			".........",
			"....###..",
			"#..#####.",
			"##.##.###",
			"#########",
			"##.######",
			"#..#####.",
			"....###..",
			".........");
	public static final Glyph LEAF = new Glyph(
			".....####",
			"...######",
			"..#######",
			".#####.##",
			".####.###",
			".###.####",
			".##.####.",
			".#.####..",
			"#........");
	/** 1.59.39: a mushroom - the Mushroom Desert. */
	public static final Glyph MUSHROOM = new Glyph(
			"..#####..",
			".#######.",
			"####.####",
			"##.###.##",
			"#########",
			"...###...",
			"...###...",
			"...###...",
			"..#####..");
	public static final Glyph TREE = new Glyph(
			"...###...",
			".#######.",
			"#########",
			"#########",
			".#######.",
			"...###...",
			"....#....",
			"....#....",
			"...###...");
	public static final Glyph SKULL = new Glyph(
			"..#####..",
			".#######.",
			"#########",
			"##..#..##",
			"##..#..##",
			"#########",
			".###.###.",
			"..#####..",
			"..#.#.#..");
	public static final Glyph EYE = new Glyph(
			".........",
			"...###...",
			".##...##.",
			"#...#...#",
			"#..###..#",
			"#...#...#",
			".##...##.",
			"...###...",
			".........");
	public static final Glyph STAR = new Glyph(
			"....#....",
			"....#....",
			"...###...",
			"#########",
			".#######.",
			"..#####..",
			"..##.##..",
			".##...##.",
			".#.....#.");
	public static final Glyph INFO = new Glyph(
			"..#####..",
			".###.###.",
			"#########",
			"###..####",
			"####.####",
			"####.####",
			"###...###",
			".#######.",
			"..#####..");
	public static final Glyph SEARCH = new Glyph(
			".###.....",
			"#...#....",
			"#...#....",
			"#...#....",
			".###.#...",
			"......#..",
			".......#.",
			"........#").ring(3.1f, 3.1f, 2.6f).lines(new float[] {5.1f, 5.1f, 7.6f, 7.6f});
	public static final Glyph CHEVRON_RIGHT = new Glyph(
			"#..",
			"##.",
			".##",
			"##.",
			"#..").lines(new float[] {0.5f, 0.3f, 2.5f, 2.5f, 0.5f, 4.7f});
	public static final Glyph CHEVRON_DOWN = new Glyph(
			"##.##",
			".###.",
			"..#..").lines(new float[] {0.3f, 0.4f, 2.5f, 2.5f, 4.7f, 0.4f});
	/** A dollar sign: Money Making Methods. */
	public static final Glyph DOLLAR = new Glyph(
			"....#....",
			"..#####..",
			".##.#....",
			".##.#....",
			"..#####..",
			"....#.##.",
			"....#.##.",
			"..#####..",
			"....#....");
	public static final Glyph CHEVRON_LEFT = new Glyph(
			"..#",
			".##",
			"##.",
			".##",
			"..#").lines(new float[] {2.5f, 0.3f, 0.5f, 2.5f, 2.5f, 4.7f});
	public static final Glyph UP_DOWN = new Glyph(
			"..#..",
			".###.",
			"##.##",
			".....",
			"##.##",
			".###.",
			"..#..").lines(new float[] {0.6f, 2.3f, 2.5f, 0.5f, 4.4f, 2.3f}, new float[] {0.6f, 4.7f, 2.5f, 6.5f, 4.4f, 4.7f});
	public static final Glyph CHECK = new Glyph(
			"......#",
			".....##",
			"#...##.",
			"##.##..",
			".###...",
			"..#....").lines(new float[] {0.6f, 3.2f, 2.6f, 5.2f, 6.4f, 0.9f});
	public static final Glyph XMARK = new Glyph(
			"#...#",
			".#.#.",
			"..#..",
			".#.#.",
			"#...#").lines(new float[] {0.4f, 0.4f, 4.6f, 4.6f}, new float[] {4.6f, 0.4f, 0.4f, 4.6f});
	public static final Glyph PLUS = new Glyph(
			"..#..",
			"..#..",
			"#####",
			"..#..",
			"..#..").lines(new float[] {0.3f, 2.5f, 4.7f, 2.5f}, new float[] {2.5f, 0.3f, 2.5f, 4.7f});
	public static final Glyph MINUS = new Glyph("#####").lines(new float[] {0.3f, 0.5f, 4.7f, 0.5f});
	// ---- for the HUD widgets
	public static final Glyph GHOST = new Glyph(
			"...###...",
			".#######.",
			".##.#.##.",
			"#########",
			"#########",
			"#########",
			"#########",
			"##.###.##",
			"#...#...#");
	public static final Glyph GEM = new Glyph(
			".........",
			"..#####..",
			".##.#.##.",
			"#########",
			".#######.",
			"..#####..",
			"...###...",
			"....#....",
			".........");
	public static final Glyph EGG = new Glyph(
			"...###...",
			"..#####..",
			".#######.",
			".#######.",
			"#########",
			"#########",
			"#########",
			".#######.",
			"..#####..");
	public static final Glyph CLOCK = new Glyph(
			"..#####..",
			".#.....#.",
			"#...#...#",
			"#...#...#",
			"#...###.#",
			"#.......#",
			"#.......#",
			".#.....#.",
			"..#####..");
	public static final Glyph ORB = new Glyph(
			"...###...",
			".#######.",
			"##..#####",
			"#.#######",
			"#########",
			"#########",
			"#########",
			".#######.",
			"...###...");
	public static final Glyph TROPHY = new Glyph(
			"#.#####.#",
			"#.#####.#",
			".#######.",
			"..#####..",
			"...###...",
			"....#....",
			"...###...",
			"..#####..",
			".........");

	/** The glyph at (x, y) in one colour, scaled by a whole number (into the open batch). */
	public static void draw(GuiGraphicsExtractor g, Glyph s, int x, int y, int argb, int scale) {
		if ((argb >>> 24) == 0) return;
		if (s.lines != null && !dev.skyglass.gui.Theme.plain()) {
			float t = 1.15f * scale;
			if (s.ring != null) Glass.ring(g, x + s.ring[0] * scale, y + s.ring[1] * scale, (s.ring[2] - 0.5f) * scale, (s.ring[2] + 0.3f) * scale, argb);
			for (float[] l : s.lines) for (int i = 0; i + 3 < l.length; i += 2) Glass.line(g, x + l[i] * scale, y + l[i + 1] * scale, x + l[i + 2] * scale, y + l[i + 3] * scale, t, argb);
			return;
		}
		int[] r = s.runs;
		for (int i = 0; i < r.length; i += 3) {
			int yy = y + r[i] * scale;
			Glass.rect(g, x + r[i + 1] * scale, yy, x + r[i + 2] * scale, yy + scale, argb);
		}
	}

	public static void draw(GuiGraphicsExtractor g, Glyph s, int x, int y, int argb) {
		draw(g, s, x, y, argb, 1);
	}

	/** The glyph in white, centred on a rounded square of {@code size} in {@code rgb}, lighter at the top (the settings' look). */
	public static void tile(GuiGraphicsExtractor g, Glyph s, int x, int y, int size, int rgb, float alpha) {
		int a = Math.round(255 * Ui.clamp01(alpha));
		Glass.round(g, x, y, size, size, Math.max(3, size / 4), Ui.argb(a, Glass.lighten(rgb, 0.12f)), Ui.argb(a, rgb));
		draw(g, s, x + (size - s.w) / 2, y + (size - s.h) / 2, Ui.argb(a, dev.skyglass.gui.Tone.WHITE));
	}
}
