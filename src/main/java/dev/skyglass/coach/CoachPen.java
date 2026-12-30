package dev.skyglass.coach;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * What the coach's pages are drawn with. Shapes go straight into the open batch; signs, words and item pictures wait until it is closed, and
 * what lies on a picture comes last: a page is a handful of draws, whatever stands on it. A place that can be clicked brings what the click
 * does ({@link Runnable}, made when the page is laid out - nothing is made per frame).
 */
final class CoachPen {
	/** Small buttons in a card. */
	static final int BUTTON_H = 14;

	/** What fades and moves; a new one for every page, so the blocks of the last one are not kept. */
	Motion motion = new Motion();
	final Hits hits = new Hits();
	final Texts texts = new Texts();
	GuiGraphicsExtractor g;
	Font font;
	int mx, my;
	/** What is in sight of the part that is drawn right now, from top to bottom. */
	int top, bottom;
	/** What the thing under the mouse does ("" - nothing to say): the line at the window's foot shows it. */
	String hint = "";

	private int[] sign = new int[64], ink = new int[64];
	private float[] sx = new float[64], sy = new float[64], ss = new float[64];
	private int signs;
	private ItemStack[] stacks = new ItemStack[64];
	private float[] ix = new float[64], iy = new float[64], scale = new float[64];
	private boolean[] dim = new boolean[64], mark = new boolean[64];
	private int items;

	/** A new part of the window: everything drawn until {@link #end} is clipped to {@code top} .. {@code bottom} by the caller. */
	void begin(GuiGraphicsExtractor g, Font font, int mx, int my, int top, int bottom) {
		this.g = g;
		this.font = font;
		this.mx = mx;
		this.my = my;
		this.top = top;
		this.bottom = bottom;
		signs = items = 0;
		Glass.begin();
	}

	void end() {
		Glass.end(g);
		if (signs > 0) {
			Signs.begin();
			for (int i = 0; i < signs; i++) Signs.draw(sign[i], sx[i], sy[i], ss[i], ink[i]);
			Signs.end(g);
		}
		texts.flush(g, font);
		if (items == 0) return;
		for (int i = 0; i < items; i++) {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(ix[i], iy[i]);
			pose.scale(scale[i], scale[i]);
			ItemPictures.item(g, stacks[i], 0, 0);
			pose.popMatrix();
			stacks[i] = null;
		}
		Glass.begin();
		try {
			for (int i = 0; i < items; i++) {
				float size = 16 * scale[i];
				if (dim[i]) Glass.shape(g, ix[i] - 1, iy[i] - 1, size + 2, size + 2, 4, (px, py) -> 0x9A16181D); // not yours yet: it stands back
				if (mark[i]) { // yours: a green tick on its corner
					Glass.round(g, Math.round(ix[i] + size) - 7, Math.round(iy[i] + size) - 7, 9, 9, 4, 0xFF000000 | Ui.GREEN);
					Symbols.draw(g, Symbols.CHECK, Math.round(ix[i] + size) - 6, Math.round(iy[i] + size) - 5, 0xFF14161B);
				}
			}
		} finally {
			Glass.end(g);
		}
	}

	/** Something threw while a part was drawn: the batch is thrown away with it. */
	void abort() {
		Glass.abort();
		signs = items = 0;
	}

	// ------------------------------------------------------------------------------------------------ what waits

	void text(String s, int x, int y, int argb) {
		if (y + 10 > top && y < bottom) texts.add(s, x, y, argb);
	}

	/** Words that end at {@code right}; returns where they begin. */
	int right(String s, int right, int y, int argb) {
		int x = right - font.width(s);
		text(s, x, y, argb);
		return x;
	}

	void sign(int which, float x, float y, float size, int argb) {
		if (which < 0 || y + size <= top || y >= bottom) return;
		if (signs == sign.length) {
			int m = signs * 2;
			sign = java.util.Arrays.copyOf(sign, m);
			ink = java.util.Arrays.copyOf(ink, m);
			sx = java.util.Arrays.copyOf(sx, m);
			sy = java.util.Arrays.copyOf(sy, m);
			ss = java.util.Arrays.copyOf(ss, m);
		}
		sign[signs] = which;
		ink[signs] = argb;
		sx[signs] = x;
		sy[signs] = y;
		ss[signs++] = size;
	}

	/** An item's picture; {@code dim}: it stands back, {@code mark}: with a tick. */
	void item(ItemStack s, float x, float y, float size, boolean dim, boolean mark) {
		if (s == null || y + size <= top || y >= bottom) return;
		if (items == stacks.length) {
			int m = items * 2;
			stacks = java.util.Arrays.copyOf(stacks, m);
			ix = java.util.Arrays.copyOf(ix, m);
			iy = java.util.Arrays.copyOf(iy, m);
			scale = java.util.Arrays.copyOf(scale, m);
			this.dim = java.util.Arrays.copyOf(this.dim, m);
			this.mark = java.util.Arrays.copyOf(this.mark, m);
		}
		stacks[items] = s;
		ix[items] = x;
		iy[items] = y;
		scale[items] = size / 16;
		this.dim[items] = dim;
		this.mark[items++] = mark;
	}

	// ------------------------------------------------------------------------------------------------ the mouse

	/** Whether the mouse is on this, as far as it is in sight. */
	boolean hot(int x, int y, int w, int h) {
		return my >= top && my < bottom && mx >= x && my >= y && mx < x + w && my < y + h;
	}

	/** A place that can be clicked, as far as it is in sight. */
	void hit(int x, int y, int w, int h, Runnable does) {
		if (does == null) return;
		int a = Math.max(y, top), b = Math.min(y + h, bottom);
		if (b > a) hits.add(x, a, w, b - a, 0, 0, does);
	}

	// ------------------------------------------------------------------------------------------------ pieces

	/** A small button; returns its width. {@code hint}: what it does, in the line at the foot. */
	int button(String label, int x, int y, Controls.Style style, Object key, Runnable does, String hint) {
		int w = width(label);
		boolean hot = hot(x, y, w, BUTTON_H);
		if (hot) this.hint = hint;
		if (y + BUTTON_H > top && y < bottom) Controls.button(g, font, texts, x, y, w, BUTTON_H, label, style, motion.fade(key, hot, 12f), 1f);
		hit(x, y, w, BUTTON_H, does);
		return w;
	}

	int width(String label) {
		return font.width(label) + 12;
	}

	/** A small square button with a symbol in it. */
	void icon(Symbols.Glyph s, int x, int y, Object key, Runnable does, String hint) {
		boolean hot = hot(x, y, BUTTON_H, BUTTON_H);
		if (hot) this.hint = hint;
		if (y + BUTTON_H > top && y < bottom) {
			Controls.button(g, font, texts, x, y, BUTTON_H, BUTTON_H, "", Controls.Style.GRAY, motion.fade(key, hot, 12f), 1f);
			Symbols.draw(g, s, x + (BUTTON_H - s.w) / 2, y + (BUTTON_H - s.h) / 2, hot ? Ui.LABEL : Ui.FIELD);
		}
		hit(x, y, BUTTON_H, BUTTON_H, does);
	}

	/** A box to tick. */
	void box(int x, int y, boolean on, boolean hot, int rgb) {
		if (on) {
			Glass.round(g, x, y, 9, 9, 3, 0xFF000000 | rgb);
			Symbols.draw(g, Symbols.CHECK, x + 1, y + 2, 0xFF14161B);
		} else {
			Glass.round(g, x, y, 9, 9, 3, hot ? 0x30FFFFFF : 0x14FFFFFF);
			Glass.outline(g, x, y, 9, 9, 3, hot ? 0xB0FFFFFF : 0x60FFFFFF);
		}
	}

	/** The field a card stands on, a shade lighter under the mouse. */
	void card(int x, int y, int w, int h, Object key, boolean hot) {
		Controls.group(g, x, y, w, h, 1f);
		glow(x, y, w, h, key, hot);
	}

	/** The light under the mouse on something that can be clicked. */
	void glow(int x, int y, int w, int h, Object key, boolean hot) {
		float f = motion.fade(key, hot, 12f);
		if (f > 0.01f) Glass.round(g, x, y, w, h, Math.min(h / 2, Ui.R_GROUP), Ui.fade(Ui.HOVER, f));
	}
}
