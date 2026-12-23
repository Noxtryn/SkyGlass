package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.Tone;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The controls of the design system, drawn as shapes into the open batch ({@code Glass.begin/end}); their words go to a {@link Texts}
 * queue and are drawn after the batch. All of them look the same in every window: a switch is always this switch - in Glassy a slot of glass
 * with a key in it, in Classic a flat round one (6.12.2026, asked for: modern). The sizes are the same in both.
 */
public final class Controls {
	private Controls() {
	}

	public static final int SWITCH_W = 26, SWITCH_H = 15;
	public static final int STEPPER_W = 46, CONTROL_H = 16;
	public static final int SLIDER_W = 110;

	// ------------------------------------------------------------------------------------------------ Classic's pieces

	/** A matte plate (a button, a key, a field that opens a menu) in one colour, a shade lighter under the mouse. */
	public static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int argb, float hover, float alpha) {
		int a = argb >>> 24, hot = Glass.argb(Math.min(255, a < 255 ? a + 0x1C : a), Glass.lighten(argb & 0xFFFFFF, a < 255 ? 0f : 0.12f));
		Glass.flat(g, x, y, w, h, Math.min(h / 2f, Ui.R_CONTROL), Glass.lerp(argb, hot, hover), 0, alpha);
	}

	/** Where one types: the darkest field, its fine line in the accent while it has the keys. */
	private static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float alpha) {
		Glass.flat(g, x, y, w, h, Math.min(h / 2f, Ui.R_CONTROL), Theme.F_FIELD, focused ? Ui.argb(0xFF, Ui.accent()) : Theme.F_LINE, alpha);
	}

	// ------------------------------------------------------------------------------------------------ switch

	/** A switch; {@code on} is its moving position 0..1 (from a spring). */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, float on, float alpha) {
		Glass.begin();
		try {
			if (Theme.classic()) { // a round track, a round knob
				float th = SWITCH_H - 1f, d = th - 4f;
				int track = Glass.lerp(Ui.fade(Theme.F_CTRL_HOT, alpha), Ui.argb(Math.round(255 * alpha), Ui.accent()), on), knob = Ui.fade(Tone.light() ? Tone.WHITE : Glass.lerp(0xFFB3BAC6, 0xFFFFFFFF, on), alpha);
				Glass.shape(g, x, y + 0.5f, SWITCH_W, th, th / 2, (px, py) -> track);
				Glass.shape(g, x + 2 + on * (SWITCH_W - 4 - d), y + 2.5f, d, d, d / 2, (px, py) -> knob);
				return;
			}
			int accent = Ui.accent(), track = Glass.lerp(Ui.fade(0x1CFFFFFF, alpha), Ui.argb(Math.round(242 * alpha), accent), on);
			float ty = y + 0.5f, th = SWITCH_H - 1f;
			Glass.shape(g, x, ty, SWITCH_W, th, 4.5f, (px, py) -> track);
			int edge = Glass.lerp(Ui.fade(0x34FFFFFF, alpha), Ui.argb(Math.round(200 * alpha), Glass.lighten(accent, 0.45f)), on);
			Glass.stroke(g, x, ty, SWITCH_W, th, 4.5f, 1f, (px, py) -> edge);
			float kw = 11f, kh = th - 4f, kx = x + 2 + on * (SWITCH_W - 4 - kw), ky = ty + 2;
			int knob = Tone.light() ? Ui.fade(Tone.WHITE, alpha) : Glass.lerp(Ui.argb(Math.round(255 * alpha), 0xAEB6C4), Ui.argb(Math.round(255 * alpha), 0xFFFFFF), on), sh = Ui.fade(0x46000000, alpha);
			Glass.shape(g, kx - 0.5f, ky + 0.8f, kw + 1, kh + 0.6f, 3.2f, (px, py) -> sh); // its shadow
			Glass.shape(g, kx, ky, kw, kh, 3f, (px, py) -> knob);
			int mark = Glass.lerp(Ui.fade(0x50000000, alpha), Ui.argb(Math.round(210 * alpha), accent), on); // a notch in the key
			Glass.shape(g, kx + kw / 2 - 0.5f, ky + kh / 2 - 2.5f, 1f, 5f, 0.5f, (px, py) -> mark);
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
		float segW = (w - 4) / (float) n;
		if (Theme.classic()) { // a dark track, the chosen one a plate on it, gliding
			Glass.flat(g, x, y, w, h, Ui.R_CONTROL, Theme.F_FIELD, Theme.F_LINE, alpha);
			Glass.flat(g, x + 2 + sel * segW, y + 2, segW, h - 4, Ui.R_CONTROL - 1.5f, Theme.F_CTRL_HOT, 0, alpha);
			for (int i = 0; i < n; i++) {
				int cx = Math.round(x + 2 + i * segW + segW / 2f);
				t.add(items[i], cx - font.width(items[i]) / 2, y + 4, Ui.fade(i == chosen ? Ui.LABEL : i == hover ? 0xFFD3D8E0 : Ui.SECONDARY, alpha));
			}
			return;
		}
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, Ui.fade(0x15FFFFFF, alpha));
		if (hover >= 0 && hover != chosen) Glass.round(g, Math.round(x + 2 + hover * segW), y + 2, Math.round(segW), h - 4, Ui.R_CONTROL - 2, Ui.fade(0x14FFFFFF, alpha));
		int fill = Ui.argb(Math.round(230 * alpha), Ui.accent());
		Glass.shape(g, x + 2 + sel * segW, y + 2, segW, h - 4, Ui.R_CONTROL - 1.5f, (px, py) -> fill); // the chosen one in the accent, gliding
		for (int i = 0; i < n; i++) {
			int cx = Math.round(x + 2 + i * segW + segW / 2f);
			t.add(items[i], cx - font.width(items[i]) / 2, y + 4, Ui.fade(i == chosen ? Tone.on(Ui.accent(), Ui.LABEL) : Ui.SECONDARY, alpha));
		}
	}

	// ------------------------------------------------------------------------------------------------ slider

	/** A slider: a row of cells lit up to the key on it (Classic: a thin line with a round knob). */
	public static void slider(GuiGraphicsExtractor g, int x, int y, int w, float frac, float hover, float alpha) {
		int cy = y + CONTROL_H / 2;
		frac = Ui.clamp01(frac);
		Glass.begin();
		try {
			if (Theme.classic()) {
				float at = x + frac * w, d = 9 + hover * 1.5f;
				int back = Ui.fade(Theme.F_CTRL_HOT, alpha), lit = Ui.argb(Math.round(255 * alpha), Ui.accent()), dot = Ui.fade(Tone.light() ? Tone.WHITE : 0xFFFFFFFF, alpha);
				Glass.shape(g, x, cy - 1.5f, w, 3, 1.5f, (px, py) -> back);
				if (frac > 0.005f) Glass.shape(g, x, cy - 1.5f, Math.max(3, at - x), 3, 1.5f, (px, py) -> lit);
				Glass.shape(g, at - d / 2, cy - d / 2, d, d, d / 2, (px, py) -> dot);
				return;
			}
			float fx = x + frac * w;
			Glass.meter(g, x, cy - 2, w, 4, frac, Ui.accent(), alpha);
			float kw = 5 + hover, kh = 12 + hover;
			int sh = Ui.fade(0x58000000, alpha), white = Ui.fade(Tone.light() ? Tone.WHITE : 0xFFFFFFFF, alpha);
			Glass.shape(g, fx - kw / 2 - 0.6f, cy - kh / 2 + 0.4f, kw + 1.2f, kh + 1f, 2.4f, (px, py) -> sh);
			Glass.shape(g, fx - kw / 2, cy - kh / 2, kw, kh, 2f, (px, py) -> white);
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ stepper

	/** A stepper: [ - | + ] ({@code hot}: -1 none, 0 minus, 1 plus). */
	public static void stepper(GuiGraphicsExtractor g, int x, int y, int hot, float alpha) {
		int w = STEPPER_W, h = CONTROL_H;
		if (Theme.classic()) {
			plate(g, x, y, w / 2 - 1, h, Theme.F_CTRL, hot == 0 ? 1f : 0f, alpha);
			plate(g, x + w / 2 + 1, y, w - w / 2 - 1, h, Theme.F_CTRL, hot == 1 ? 1f : 0f, alpha);
		} else {
			Glass.round(g, x, y, w, h, Ui.R_CONTROL, Ui.fade(0x15FFFFFF, alpha));
			if (hot == 0) Glass.round(g, x, y, w / 2, h, Ui.R_CONTROL, Ui.fade(0x1AFFFFFF, alpha));
			if (hot == 1) Glass.round(g, x + w / 2, y, w - w / 2, h, Ui.R_CONTROL, Ui.fade(0x1AFFFFFF, alpha));
			Glass.rect(g, x + w / 2, y + 4, x + w / 2 + 1, y + h - 4, Ui.fade(0x30FFFFFF, alpha));
			frame(g, x, y, w, h, 0x24FFFFFF, alpha);
		}
		int c = Ui.fade(Ui.LABEL, alpha);
		Symbols.draw(g, Symbols.MINUS, x + w / 4 - 2, y + h / 2, c);
		Symbols.draw(g, Symbols.PLUS, x + 3 * w / 4 - 2, y + h / 2 - 2, c);
	}

	// ------------------------------------------------------------------------------------------------ pop-up button

	/** A pop-up button: a value in a soft field with the up/down chevrons on the right. */
	public static void popup(GuiGraphicsExtractor g, Font font, Texts t, int x, int y, int w, String value, float hover, float alpha) {
		if (Theme.classic()) plate(g, x, y, w, CONTROL_H, Theme.F_CTRL, hover, alpha);
		else {
			Glass.round(g, x, y, w, CONTROL_H, Ui.R_CONTROL, Glass.lerp(Ui.fade(0x15FFFFFF, alpha), Ui.fade(0x26FFFFFF, alpha), hover));
			frame(g, x, y, w, CONTROL_H, 0x24FFFFFF, alpha);
		}
		Symbols.draw(g, Symbols.UP_DOWN, x + w - 11, y + (CONTROL_H - 7) / 2, Ui.fade(Ui.SECONDARY, alpha));
		t.add(Texts.fit(font, value, w - 22), x + 8, y + 4, Ui.fade(Ui.LABEL, alpha));
	}

	public static int popupWidth(Font font, String[] options) {
		int w = 0;
		for (String s : options) w = Math.max(w, font.width(s));
		return w + 26;
	}

	// ------------------------------------------------------------------------------------------------ colour swatches

	/** A fine frame around a control, one screen pixel. */
	private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int argb, float alpha) {
		int c = Ui.fade(argb, alpha);
		Glass.stroke(g, x, y, w, h, Ui.R_CONTROL, 1f, (px, py) -> c);
	}

	/** Where one types: a quiet field, its frame in the accent while it has the keys. */
	public static void input(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover, float alpha) {
		if (Theme.classic()) {
			field(g, x, y, w, h, focused, alpha);
			return;
		}
		Glass.round(g, x, y, w, h, Math.min(h / 2, Ui.R_CONTROL), Glass.lerp(Ui.fade(0x0FFFFFFF, alpha), Ui.fade(0x1CFFFFFF, alpha), focused ? 1f : hover));
		frame(g, x, y, w, h, focused ? Ui.argb(0xD0, Ui.accent()) : 0x24FFFFFF, alpha);
	}

	/** One of several, of which one is chosen (the pages of a window, a filter): tinted in {@code rgb} when it is; Classic: a plate in it. */
	public static void tab(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on, float hover, int rgb) {
		if (Theme.classic()) {
			plate(g, x, y, w, h, on ? Glass.lerp(Theme.F_CTRL, 0xFF000000 | rgb, 0.34f) : Theme.F_HOT, on ? 0f : hover, 1f);
			return;
		}
		Glass.round(g, x, y, w, h, Math.min(h / 2, Ui.R_CONTROL), on ? Ui.argb(0x50, rgb) : Glass.lerp(0x10FFFFFF, 0x26FFFFFF, hover));
		frame(g, x, y, w, h, on ? Ui.argb(0xD0, Glass.lighten(rgb & 0xFFFFFF, 0.2f)) : 0x1CFFFFFF, 1f);
	}

	/** The colour of a {@link #tab}'s words. */
	public static int tabText(boolean on, float hover) {
		return on ? Ui.LABEL : Glass.lerp(Ui.SECONDARY, Ui.LABEL, hover);
	}

	/** A key of the keyboard with its name's field ({@code wait}: it listens for the next one). */
	public static void keycap(GuiGraphicsExtractor g, int x, int y, int w, boolean wait, float hover, float alpha) {
		if (Theme.classic()) {
			if (wait) field(g, x, y, w, CONTROL_H, true, alpha);
			else plate(g, x, y, w, CONTROL_H, Theme.F_CTRL, hover, alpha);
			return;
		}
		Glass.round(g, x, y, w, CONTROL_H, Ui.R_CONTROL, wait ? Ui.argb(Math.round(0x40 * alpha), Ui.accent()) : Glass.lerp(Ui.fade(0x15FFFFFF, alpha), Ui.fade(0x26FFFFFF, alpha), hover));
		frame(g, x, y, w, CONTROL_H, wait ? Ui.argb(0xD0, Ui.accent()) : 0x3AFFFFFF, alpha);
	}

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
		if (Theme.classic()) {
			int plate = switch (style) {
				case FILLED -> Ui.argb(0xFF, Ui.accent());
				case TINTED -> Ui.argb(0x30, Ui.accent());
				case DESTRUCTIVE -> Ui.argb(0x38, Ui.RED);
				default -> Theme.F_CTRL;
			};
			int ink = switch (style) {
				case FILLED -> Tone.on(Ui.accent(), Theme.ink(Ui.accent()));
				case TINTED -> 0xFF000000 | Glass.lighten(Ui.accent(), 0.35f);
				case DESTRUCTIVE -> 0xFFFF9A92;
				default -> Ui.LABEL;
			};
			plate(g, x, y, w, h, plate, hover, alpha);
			t.add(label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, Ui.fade(ink, alpha));
			return;
		}
		int accent = style == Style.DESTRUCTIVE ? Ui.RED : Ui.accent();
		int fill, words;
		switch (style) {
			case FILLED, DESTRUCTIVE -> {
				fill = Ui.argb(Math.round((220 + 35 * hover) * alpha), Glass.lighten(accent, 0.08f * hover));
				words = Ui.fade(Tone.on(accent, Ui.LABEL), alpha);
			}
			case TINTED -> {
				fill = Ui.argb(Math.round((0x30 + 0x18 * hover) * alpha), accent);
				words = Ui.argb(Math.round(255 * alpha), Glass.lighten(accent, 0.25f));
			}
			default -> {
				fill = Glass.lerp(Ui.fade(0x15FFFFFF, alpha), Ui.fade(0x26FFFFFF, alpha), hover);
				words = Ui.fade(Ui.LABEL, alpha);
			}
		}
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, fill);
		frame(g, x, y, w, h, style == Style.GRAY ? 0x24FFFFFF : Ui.argb(style == Style.TINTED ? 0x70 : 0x90, Glass.lighten(accent, 0.4f)), alpha);
		t.add(label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, words);
	}

	// ------------------------------------------------------------------------------------------------ search field

	/** A search field: magnifier, the text or a grey placeholder, a clear button when there is text. Returns the clear button's x (or -1). */
	public static int search(GuiGraphicsExtractor g, Font font, Texts t, int x, int y, int w, int h, String text, String placeholder, boolean focused, boolean caret, float hover) {
		input(g, x, y, w, h, focused, hover, 1f);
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

	/** The field behind a group of rows: a breath of light in a fine frame (Classic: a matte one, a step lighter than the window). */
	public static void group(GuiGraphicsExtractor g, int x, int y, int w, int h, float alpha) {
		if (Theme.classic()) {
			Glass.flat(g, x, y, w, h, Ui.R_GROUP, Theme.F_CARD, 0, alpha);
			return;
		}
		int edge = Ui.fade(0x18FFFFFF, alpha);
		Glass.round(g, x, y, w, h, Ui.R_GROUP, Ui.fade(0x0BFFFFFF, alpha), Ui.fade(0x07FFFFFF, alpha));
		Glass.stroke(g, x, y, w, h, Ui.R_GROUP, 1f, (px, py) -> edge);
	}

	/** A hairline (one screen pixel) from x0 to x1. */
	public static void separator(GuiGraphicsExtractor g, int x0, int x1, int y, float alpha) {
		float hh = Ui.hair();
		int c = Ui.fade(Theme.classic() ? Theme.F_LINE : Ui.SEPARATOR, alpha);
		Glass.quad(g, x0, y, c, x0, y + hh, c, x1, y + hh, c, x1, y, c);
	}
}
