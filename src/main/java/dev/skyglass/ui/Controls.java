package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The controls of the design system, drawn as shapes into the open batch ({@code Glass.begin/end}); their words go to a {@link Texts}
 * queue and are drawn after the batch. All of them look the same in every window: a switch is always this switch.
 */
public final class Controls {
	private Controls() {
	}

	public static final int SWITCH_W = 26, SWITCH_H = 15;
	public static final int STEPPER_W = 46, CONTROL_H = 16;
	public static final int SLIDER_W = 110;

	// ------------------------------------------------------------------------------------------------ switch

	/** A switch; {@code on} is its moving position 0..1 (from a spring). */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, float on, float alpha) {
		int accent = Ui.accent();
		int off = Ui.fade(0x4A8E8E96, alpha), lit = Ui.argb(Math.round(255 * alpha), accent);
		int track = Glass.lerp(off, lit, on);
		Glass.begin();
		try {
			// 2.1: sharp at the screen's resolution, the knob glides without snapping to GUI pixels
			Glass.round(g, x, y, SWITCH_W, SWITCH_H, SWITCH_H / 2, Glass.lerp(track, Glass.lerp(track, 0xFFFFFFFF, 0.12f), 0.5f), track);
			Glass.outline(g, x, y, SWITCH_W, SWITCH_H, SWITCH_H / 2, Ui.fade(0x1EFFFFFF, alpha));
			float k = SWITCH_H - 4f;
			float kx = x + 2 + on * (SWITCH_W - 4 - k);
			int sh = Ui.fade(0x40000000, alpha), white = Ui.argb(Math.round(255 * alpha), 0xFFFFFF), soft = Ui.argb(Math.round(255 * alpha), 0xE6E8EE);
			Glass.shape(g, kx - 0.5f, y + 2.6f, k + 1f, k + 1f, (k + 1f) / 2f, (px, py) -> sh); // its shadow
			float ky = y + 2;
			Glass.shape(g, kx, ky, k, k, k / 2f, (px, py) -> Glass.lerp(white, soft, (py - ky) / k));
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ segments

	/** The width segments need for these labels. */
	public static int segmentedWidth(Font font, String[] items) {
		int w = 0;
		for (String s : items) w = Math.max(w, font.width(s));
		return (w + 16) * items.length + 4;
	}

	/** Segments in a track; {@code sel} is the moving position of the chosen one (0 .. n-1), {@code hover} the one under the mouse. */
	public static void segmented(GuiGraphicsExtractor g, Font font, Texts t, int x, int y, int w, String[] items, float sel, int chosen, int hover, float alpha) {
		int n = items.length;
		int h = CONTROL_H;
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, Ui.fade(Ui.CONTROL, alpha));
		float segW = (w - 4) / (float) n;
		if (hover >= 0 && hover != chosen) Glass.round(g, Math.round(x + 2 + hover * segW), y + 2, Math.round(segW), h - 4, Ui.R_CONTROL - 2, Ui.fade(0x14FFFFFF, alpha));
		Glass.round(g, Math.round(x + 2 + sel * segW), y + 2, Math.round(segW), h - 4, Ui.R_CONTROL - 2, Ui.fade(0xFF5E5E66, alpha));
		for (int i = 0; i < n; i++) {
			int cx = Math.round(x + 2 + i * segW + segW / 2f);
			t.add(items[i], cx - font.width(items[i]) / 2, y + 4, Ui.fade(i == chosen ? Ui.LABEL : Ui.SECONDARY, alpha));
		}
	}

	// ------------------------------------------------------------------------------------------------ slider

	/** A slider: a thin track filled with the accent up to the knob. */
	public static void slider(GuiGraphicsExtractor g, int x, int y, int w, float frac, float hover, float alpha) {
		int accent = Ui.accent();
		int cy = y + CONTROL_H / 2;
		frac = Ui.clamp01(frac);
		Glass.round(g, x, cy - 2, w, 4, 2, Ui.fade(0x508E8E96, alpha));
		float fx = x + frac * w;
		Glass.begin();
		try {
			int lit = Ui.argb(Math.round(255 * alpha), accent);
			if (fx - x >= 2) Glass.shape(g, x, cy - 2, fx - x, 4, 2, (px, py) -> lit);
			float k = 12 + hover;
			int sh = Ui.fade(0x40000000, alpha), white = Ui.argb(Math.round(255 * alpha), 0xFFFFFF), soft = Ui.argb(Math.round(255 * alpha), 0xE6E8EE);
			Glass.shape(g, fx - k / 2 - 0.5f, cy - k / 2 + 0.8f, k + 1, k + 1, (k + 1) / 2, (px, py) -> sh);
			float ky = cy - k / 2;
			Glass.shape(g, fx - k / 2, ky, k, k, k / 2, (px, py) -> Glass.lerp(white, soft, (py - ky) / k));
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ stepper

	/** A stepper: [ - | + ] ({@code hot}: -1 none, 0 minus, 1 plus). */
	public static void stepper(GuiGraphicsExtractor g, int x, int y, int hot, float alpha) {
		int w = STEPPER_W, h = CONTROL_H;
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, Ui.fade(Ui.CONTROL, alpha));
		if (hot == 0) Glass.round(g, x, y, w / 2, h, Ui.R_CONTROL, Ui.fade(0x1AFFFFFF, alpha));
		if (hot == 1) Glass.round(g, x + w / 2, y, w - w / 2, h, Ui.R_CONTROL, Ui.fade(0x1AFFFFFF, alpha));
		Glass.rect(g, x + w / 2, y + 4, x + w / 2 + 1, y + h - 4, Ui.fade(0x30FFFFFF, alpha));
		int c = Ui.fade(Ui.LABEL, alpha);
		Symbols.draw(g, Symbols.MINUS, x + w / 4 - 2, y + h / 2, c);
		Symbols.draw(g, Symbols.PLUS, x + 3 * w / 4 - 2, y + h / 2 - 2, c);
	}

	// ------------------------------------------------------------------------------------------------ pop-up button

	/** A pop-up button: a value in a soft field with the up/down chevrons on the right. */
	public static void popup(GuiGraphicsExtractor g, Font font, Texts t, int x, int y, int w, String value, float hover, float alpha) {
		Glass.round(g, x, y, w, CONTROL_H, Ui.R_CONTROL, Glass.lerp(Ui.fade(Ui.CONTROL, alpha), Ui.fade(Ui.CONTROL_HOT, alpha), hover));
		Symbols.draw(g, Symbols.UP_DOWN, x + w - 11, y + (CONTROL_H - 7) / 2, Ui.fade(Ui.SECONDARY, alpha));
		t.add(Texts.fit(font, value, w - 22), x + 8, y + 4, Ui.fade(Ui.LABEL, alpha));
	}

	public static int popupWidth(Font font, String[] options) {
		int w = 0;
		for (String s : options) w = Math.max(w, font.width(s));
		return w + 26;
	}

	// ------------------------------------------------------------------------------------------------ colour swatches

	/** A colour dot; the chosen one gets a ring. */
	public static void swatch(GuiGraphicsExtractor g, int cx, int cy, int rgb, float chosen, float hover, float alpha) {
		int r = 6;
		if (chosen > 0.01f) {
			int ring = Ui.argb(Math.round(230 * chosen * alpha), 0xFFFFFF);
			Glass.outline(g, cx - r - 3, cy - r - 3, 2 * r + 6, 2 * r + 6, r + 3, ring);
			Glass.outline(g, cx - r - 2, cy - r - 2, 2 * r + 4, 2 * r + 4, r + 2, ring);
		}
		int s = 2 * r + Math.round(hover);
		Glass.round(g, cx - s / 2, cy - s / 2, s, s, s / 2, Ui.argb(Math.round(255 * alpha), rgb));
		Glass.outline(g, cx - s / 2, cy - s / 2, s, s, s / 2, Ui.fade(0x30FFFFFF, alpha));
	}

	// ------------------------------------------------------------------------------------------------ buttons

	public enum Style {
		/** The main action: accent filled, white words. */
		FILLED,
		/** A softer action: accent tinted, accent words. */
		TINTED,
		/** Grey field, white words. */
		GRAY,
		/** Something that cannot be undone: red. */
		DESTRUCTIVE
	}

	/** A button with its words centred. */
	public static void button(GuiGraphicsExtractor g, Font font, Texts t, int x, int y, int w, int h, String label, Style style, float hover, float alpha) {
		int accent = style == Style.DESTRUCTIVE ? Ui.RED : Ui.accent();
		int fill, words;
		switch (style) {
			case FILLED, DESTRUCTIVE -> {
				fill = Ui.argb(Math.round((220 + 35 * hover) * alpha), Glass.lighten(accent, 0.08f * hover));
				words = Ui.fade(Ui.LABEL, alpha);
			}
			case TINTED -> {
				fill = Ui.argb(Math.round((0x30 + 0x18 * hover) * alpha), accent);
				words = Ui.argb(Math.round(255 * alpha), Glass.lighten(accent, 0.25f));
			}
			default -> {
				fill = Glass.lerp(Ui.fade(Ui.CONTROL, alpha), Ui.fade(Ui.CONTROL_HOT, alpha), hover);
				words = Ui.fade(Ui.LABEL, alpha);
			}
		}
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, fill);
		t.add(label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, words);
	}

	// ------------------------------------------------------------------------------------------------ search field

	/** A search field: magnifier, the text or a grey placeholder, a clear button when there is text. Returns the clear button's x (or -1). */
	public static int search(GuiGraphicsExtractor g, Font font, Texts t, int x, int y, int w, int h, String text, String placeholder, boolean focused, boolean caret, float hover) {
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, Glass.lerp(Ui.CONTROL, Ui.CONTROL_HOT, hover));
		if (focused) Glass.outline(g, x - 1, y - 1, w + 2, h + 2, Ui.R_CONTROL + 1, Ui.argb(0x90, Ui.accent()));
		Symbols.draw(g, Symbols.SEARCH, x + 6, y + (h - 8) / 2, Ui.SECONDARY);
		int tx = x + 19;
		if (text.isEmpty()) {
			t.add(placeholder, tx, y + (h - 8) / 2, Ui.TERTIARY);
			if (caret && focused) Glass.rect(g, tx - 1, y + 4, tx, y + h - 4, Ui.argb(0xD0, Ui.accent()));
			return -1;
		}
		String shown = Texts.fit(font, text, w - 19 - 18);
		t.add(shown, tx, y + (h - 8) / 2, Ui.LABEL);
		if (caret && focused) {
			int cx = tx + font.width(shown) + 1;
			Glass.rect(g, cx, y + 4, cx + 1, y + h - 4, Ui.argb(0xD0, Ui.accent()));
		}
		int bx = x + w - 13;
		Glass.round(g, bx, y + (h - 9) / 2, 9, 9, 4, 0x608E8E96);
		Symbols.draw(g, Symbols.XMARK, bx + 2, y + (h - 9) / 2 + 2, 0xFF1C1C1E);
		return bx;
	}

	// ------------------------------------------------------------------------------------------------ lists

	/** The rounded field behind a group of rows. */
	public static void group(GuiGraphicsExtractor g, int x, int y, int w, int h, float alpha) {
		Glass.round(g, x, y, w, h, Ui.R_GROUP, Ui.fade(Ui.GROUP, alpha));
	}

	/** A hairline (one screen pixel) from x0 to x1. */
	public static void separator(GuiGraphicsExtractor g, int x0, int x1, int y, float alpha) {
		float hh = Ui.hair();
		int c = Ui.fade(Ui.SEPARATOR, alpha);
		Glass.quad(g, x0, y, c, x0, y + hh, c, x1, y + hh, c, x1, y, c);
	}
}
