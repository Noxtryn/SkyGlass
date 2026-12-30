package dev.skyglass.gui;

import java.util.ArrayList;
import java.util.List;

/**
 * What a recipe's picture of RRV or SkyRecipes shows (26.12.2026): both lay their recipes out on small pictures in the light grey of Minecraft's old windows. Read
 * once, such a picture becomes a list of parts - the card, its slots, the dark windows a mob stands in, and what is left as short lines (arrows, plus signs, flames) -
 * and {@link RecipeGlass} draws those parts as glass. So every recipe is covered, also one a later version adds, and no picture has to be copied.
 */
final class RecipePicture {
	/** Something with a frame, in pixels of the picture. */
	record Part(int x, int y, int w, int h) {
	}

	/** One line of pixels of one colour. */
	record Run(int x, int y, int w, int argb) {
	}

	private static final int PANEL = 0xC6C6C6, SLOT = 0x8B8B8B, EDGE = 0x373737, SHADE = 0x555555, DARK = 0x3F3F3F, WHITE = 0xFFFFFF;

	final int w, h;
	/** Whether it is a card of its own (its corners are cut), or lies flat on the window. */
	final boolean card;
	final List<Part> slots = new ArrayList<>(), windows = new ArrayList<>();
	final List<Run> runs = new ArrayList<>();

	private RecipePicture(int w, int h, boolean card) {
		this.w = w;
		this.h = h;
		this.card = card;
	}

	/**
	 * Reads a picture ({@code px}: ARGB, row by row).
	 *
	 * @param art also what is white, black or coloured is part of it (a flame, a filling arrow); in a recipe's own picture those are only edges
	 * @return null when it is not in the known greys: a texture pack has its own idea of it, and that one stays
	 */
	static RecipePicture read(int[] px, int w, int h, boolean art) {
		int seen = 0, known = 0;
		for (int p : px) {
			if (p >>> 24 < 128) continue;
			seen++;
			int c = p & 0xFFFFFF;
			if (c == PANEL || c == SLOT) known++;
		}
		if (seen == 0 || known * 100 < seen * (art ? 20 : 55)) return null;
		RecipePicture out = new RecipePicture(w, h, !art && px[0] >>> 24 < 128 && px[w * h - 1] >>> 24 < 128 && w > 30 && h > 14);
		boolean[] used = new boolean[w * h];
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			if (used[y * w + x]) continue;
			int c = at(px, w, h, x, y);
			if (c != SLOT && c != DARK) continue;
			int fw = 1, fh = 1;
			while (at(px, w, h, x + fw, y) == c) fw++;
			if (fw < 10) continue; // a part of a sign
			while (full(px, w, h, x, y + fh, fw, c)) fh++;
			if (fh < 10) continue;
			if (c == DARK) out.take(out.windows, used, x, y, fw, fh);
			else out.take(out.slots, used, x - 1, y - 1, fw + 2, fh + 2); // with its frame, whatever is joined to it
		}
		for (int y = 0; y < h; y++) for (int x = 0; x < w; ) {
			int p = px[y * w + x], c = p & 0xFFFFFF;
			boolean edge = c == PANEL || !art && (c == WHITE || c == 0 || c == EDGE || c == SHADE || c == DARK || light(c));
			if (used[y * w + x] || p >>> 24 < 128 || edge) {
				x++;
				continue;
			}
			int to = x + 1;
			while (to < w && px[y * w + to] == p && !used[y * w + to]) to++;
			out.runs.add(new Run(x, y, to - x, 0xFF000000 | c));
			x = to;
		}
		return out;
	}

	/** A slip of the brush in a frame: nearly white. */
	private static boolean light(int c) {
		return (c >> 16 & 255) > 230 && (c >> 8 & 255) > 230 && (c & 255) > 230;
	}

	private static int at(int[] px, int w, int h, int x, int y) {
		if (x < 0 || y < 0 || x >= w || y >= h) return -1;
		int p = px[y * w + x];
		return p >>> 24 < 128 ? -1 : p & 0xFFFFFF;
	}

	/** Whether that line of the picture is all in one colour from x on. */
	private static boolean full(int[] px, int w, int h, int x, int y, int n, int c) {
		for (int i = 0; i < n; i++) if (at(px, w, h, x + i, y) != c) return false;
		return true;
	}

	private void take(List<Part> to, boolean[] used, int x, int y, int sw, int sh) {
		to.add(new Part(x, y, sw, sh));
		for (int yy = Math.max(0, y); yy < Math.min(h, y + sh); yy++) for (int xx = Math.max(0, x); xx < Math.min(w, x + sw); xx++) used[yy * w + xx] = true;
	}
}
