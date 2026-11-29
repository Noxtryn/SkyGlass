package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * SkyGlass's own symbols: small pixel glyphs (mostly 9 x 9), one colour. Drawn as rectangles into the open shape batch (no extra GUI
 * element); each row of a glyph is kept as runs, so a symbol is only a handful of rectangles. In the settings they stand white on a
 * coloured rounded square ({@link #tile}).
 */
public final class Symbols {
	private Symbols() {
	}

	/** One glyph: its size and its lit pixels as runs (row, from, to) - worked out once. */
	public static final class Glyph {
		public final int w, h;
		private final int[] runs;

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
			"........#");
	public static final Glyph CHEVRON_RIGHT = new Glyph(
			"#..",
			"##.",
			".##",
			"##.",
			"#..");
	public static final Glyph CHEVRON_DOWN = new Glyph(
			"##.##",
			".###.",
			"..#..");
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
			"..#");
	public static final Glyph UP_DOWN = new Glyph(
			"..#..",
			".###.",
			"##.##",
			".....",
			"##.##",
			".###.",
			"..#..");
	public static final Glyph CHECK = new Glyph(
			"......#",
			".....##",
			"#...##.",
			"##.##..",
			".###...",
			"..#....");
	public static final Glyph XMARK = new Glyph(
			"#...#",
			".#.#.",
			"..#..",
			".#.#.",
			"#...#");
	public static final Glyph PLUS = new Glyph(
			"..#..",
			"..#..",
			"#####",
			"..#..",
			"..#..");
	public static final Glyph MINUS = new Glyph("#####");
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
		draw(g, s, x + (size - s.w) / 2, y + (size - s.h) / 2, Ui.argb(a, 0xFFFFFF));
	}
}
