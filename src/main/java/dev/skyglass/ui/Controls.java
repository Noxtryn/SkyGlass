package dev.skyglass.ui;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The controls of the design system, drawn as shapes into the open batch ({@code Glass.begin/end}); their words go to a {@link Texts}
 * queue and are drawn after the batch. All of them look the same in every window: a switch is always this switch - in Glassy a slot of glass
 * with a key in it, in Classic one of Minecraft's grey buttons that says ON or OFF (6.12.2026). The sizes are the same in both.
 */
public final class Controls {
	private Controls() {
	}

	public static final int SWITCH_W = 26, SWITCH_H = 15;
	public static final int STEPPER_W = 46, CONTROL_H = 16;
	public static final int SLIDER_W = 110;

	// ------------------------------------------------------------------------------------------------ Classic's pieces

	/** One of Minecraft's grey buttons: a black frame, light from the top left; pressed in: the light from below. */
	public static void key(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, boolean pressed, float alpha) {
		int face = Glass.lerp(pressed ? 0xFF4C4C4C : 0xFF6E6E6E, pressed ? 0xFF565656 : 0xFF7E88B4, hover);
		int light = pressed ? 0xFF3A3A3A : 0xFFA9A9A9, dark = pressed ? 0xFF6A6A6A : 0xFF4B4B4B;
		Glass.rect(g, x, y, x + w, y + h, Ui.fade(0xFF000000, alpha));
		Glass.rect(g, x + 1, y + 1, x + w - 1, y + h - 1, Ui.fade(face, alpha));
		Glass.rect(g, x + 1, y + 1, x + w - 1, y + 2, Ui.fade(light, alpha));
		Glass.rect(g, x + 1, y + 2, x + 2, y + h - 1, Ui.fade(light, alpha));
		Glass.rect(g, x + 2, y + h - 2, x + w - 1, y + h - 1, Ui.fade(dark, alpha));
		Glass.rect(g, x + w - 2, y + 2, x + w - 1, y + h - 1, Ui.fade(dark, alpha));
	}

	/** A dark field in a grey frame (where one types, where a slider runs). */
	static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean bright, float alpha) {
		Glass.rect(g, x, y, x + w, y + h, Ui.fade(bright ? 0xFFFFFFFF : 0xFF6A6A6A, alpha));
		Glass.rect(g, x + 1, y + 1, x + w - 1, y + h - 1, Ui.fade(0xFF101010, alpha));
	}

	/** "ON" and "OFF" as the game's letters, drawn as squares: a switch has no text queue of its own. */
	private static final String[] O = {".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."}, N = {"#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"},
			F = {"#####", "#....", "###..", "#....", "#....", "#....", "#...."};
	private static final String[][] ON = {O, N}, OFF = {O, F, F};

	private static void word(GuiGraphicsExtractor g, String[][] letters, int x, int y, int argb) {
		for (String[] l : letters) {
			for (int r = 0; r < l.length; r++) for (int c = 0; c < 5; c++) if (l[r].charAt(c) == '#') Glass.rect(g, x + c, y + r, x + c + 1, y + r + 1, argb);
			x += 6;
		}
	}

	// ------------------------------------------------------------------------------------------------ switch

	/** A switch; {@code on} is its moving position 0..1 (from a spring). */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, float on, float alpha) {
		Glass.begin();
		try {
			if (Theme.classic()) {
				boolean lit = on >= 0.5f;
				key(g, x, y, SWITCH_W, SWITCH_H, 0, false, alpha);
				String[][] w = lit ? ON : OFF;
				int wx = x + (SWITCH_W - w.length * 6 + 1) / 2;
				word(g, w, wx + 1, y + 5, Ui.fade(lit ? 0xFF153F15 : 0xFF3F1515, alpha));
				word(g, w, wx, y + 4, Ui.fade(lit ? Theme.C_GREEN : Theme.C_RED, alpha));
				return;
			}
			int accent = Ui.accent(), track = Glass.lerp(Ui.fade(0x1CFFFFFF, alpha), Ui.argb(Math.round(242 * alpha), accent), on);
			float ty = y + 0.5f, th = SWITCH_H - 1f;
			Glass.shape(g, x, ty, SWITCH_W, th, 4.5f, (px, py) -> track);
			int edge = Glass.lerp(Ui.fade(0x34FFFFFF, alpha), Ui.argb(Math.round(200 * alpha), Glass.lighten(accent, 0.45f)), on);
			Glass.stroke(g, x, ty, SWITCH_W, th, 4.5f, 1f, (px, py) -> edge);
			float kw = 11f, kh = th - 4f, kx = x + 2 + on * (SWITCH_W - 4 - kw), ky = ty + 2;
			int knob = Glass.lerp(Ui.argb(Math.round(255 * alpha), 0xAEB6C4), Ui.argb(Math.round(255 * alpha), 0xFFFFFF), on), sh = Ui.fade(0x46000000, alpha);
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
		if (Theme.classic()) { // a row of buttons, the chosen one pressed in
			for (int i = 0; i < n; i++) {
				int bx = Math.round(x + 2 + i * segW), bw = Math.round(x + 2 + (i + 1) * segW) - bx;
				key(g, bx, y, bw, h, i == hover && i != chosen ? 1f : 0f, i == chosen, alpha);
				t.add(items[i], bx + (bw - font.width(items[i])) / 2, y + 4, Ui.fade(i == chosen ? Theme.C_VALUE : 0xFFE0E0E0, alpha));
			}
			return;
		}
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, Ui.fade(0x15FFFFFF, alpha));
		if (hover >= 0 && hover != chosen) Glass.round(g, Math.round(x + 2 + hover * segW), y + 2, Math.round(segW), h - 4, Ui.R_CONTROL - 2, Ui.fade(0x14FFFFFF, alpha));
		int fill = Ui.argb(Math.round(230 * alpha), Ui.accent());
		Glass.shape(g, x + 2 + sel * segW, y + 2, segW, h - 4, Ui.R_CONTROL - 1.5f, (px, py) -> fill); // the chosen one in the accent, gliding
		for (int i = 0; i < n; i++) {
			int cx = Math.round(x + 2 + i * segW + segW / 2f);
			t.add(items[i], cx - font.width(items[i]) / 2, y + 4, Ui.fade(i == chosen ? Ui.LABEL : Ui.SECONDARY, alpha));
		}
	}

	// ------------------------------------------------------------------------------------------------ slider

	/** A slider: a row of cells lit up to the key on it (Classic: a button in a dark slot). */
	public static void slider(GuiGraphicsExtractor g, int x, int y, int w, float frac, float hover, float alpha) {
		int cy = y + CONTROL_H / 2;
		frac = Ui.clamp01(frac);
		Glass.begin();
		try {
			if (Theme.classic()) {
				field(g, x, y + 1, w, CONTROL_H - 2, false, alpha);
				key(g, Math.round(x + frac * (w - 8)), y, 8, CONTROL_H, hover, false, alpha);
				return;
			}
			float fx = x + frac * w;
			Glass.meter(g, x, cy - 2, w, 4, frac, Ui.accent(), alpha);
			float kw = 5 + hover, kh = 12 + hover;
			int sh = Ui.fade(0x58000000, alpha), white = Ui.argb(Math.round(255 * alpha), 0xFFFFFF);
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
			key(g, x, y, w / 2 - 1, h, hot == 0 ? 1f : 0f, false, alpha);
			key(g, x + w / 2 + 1, y, w - w / 2 - 1, h, hot == 1 ? 1f : 0f, false, alpha);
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
		if (Theme.classic()) key(g, x, y, w, CONTROL_H, hover, false, alpha);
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

	/** Where one types: a quiet field, its frame in the accent while it has the keys (Classic: black in a grey frame, white then). */
	public static void input(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover, float alpha) {
		if (Theme.classic()) {
			field(g, x, y, w, h, focused, alpha);
			return;
		}
		Glass.round(g, x, y, w, h, Math.min(h / 2, Ui.R_CONTROL), Glass.lerp(Ui.fade(0x0FFFFFFF, alpha), Ui.fade(0x1CFFFFFF, alpha), focused ? 1f : hover));
		frame(g, x, y, w, h, focused ? Ui.argb(0xD0, Ui.accent()) : 0x24FFFFFF, alpha);
	}

	/** One of several, of which one is chosen (the pages of a window, a filter): tinted in {@code rgb} when it is; Classic: a button, pressed in. */
	public static void tab(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on, float hover, int rgb) {
		if (Theme.classic()) {
			key(g, x, y, w, h, on ? 0f : hover, on, 1f);
			return;
		}
		Glass.round(g, x, y, w, h, Math.min(h / 2, Ui.R_CONTROL), on ? Ui.argb(0x50, rgb) : Glass.lerp(0x10FFFFFF, 0x26FFFFFF, hover));
		frame(g, x, y, w, h, on ? Ui.argb(0xD0, Glass.lighten(rgb & 0xFFFFFF, 0.2f)) : 0x1CFFFFFF, 1f);
	}

	/** The colour of a {@link #tab}'s words. */
	public static int tabText(boolean on, float hover) {
		if (Theme.classic()) return on ? Theme.C_VALUE : 0xFFE0E0E0;
		return on ? Ui.LABEL : Glass.lerp(Ui.SECONDARY, Ui.LABEL, hover);
	}

	/** A key of the keyboard with its name's field ({@code wait}: it listens for the next one). */
	public static void keycap(GuiGraphicsExtractor g, int x, int y, int w, boolean wait, float hover, float alpha) {
		if (Theme.classic()) {
			key(g, x, y, w, CONTROL_H, hover, wait, alpha);
			return;
		}
		Glass.round(g, x, y, w, CONTROL_H, Ui.R_CONTROL, wait ? Ui.argb(Math.round(0x40 * alpha), Ui.accent()) : Glass.lerp(Ui.fade(0x15FFFFFF, alpha), Ui.fade(0x26FFFFFF, alpha), hover));
		frame(g, x, y, w, CONTROL_H, wait ? Ui.argb(0xD0, Ui.accent()) : 0x3AFFFFFF, alpha);
	}

	/** A colour dot; the chosen one gets a ring (Classic: a square in a white frame). */
	public static void swatch(GuiGraphicsExtractor g, int cx, int cy, int rgb, float chosen, float hover, float alpha) {
		int r = 6;
		if (Theme.classic()) {
			Glass.rect(g, cx - 7, cy - 7, cx + 7, cy + 7, Ui.fade(chosen > 0.5f ? 0xFFFFFFFF : hover > 0.5f ? 0xFFB0B0B0 : 0xFF000000, alpha));
			Glass.rect(g, cx - 6, cy - 6, cx + 6, cy + 6, Ui.argb(Math.round(255 * alpha), rgb));
			return;
		}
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
			key(g, x, y, w, h, hover, false, alpha);
			t.add(label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, Ui.fade(style == Style.DESTRUCTIVE ? Theme.C_RED : hover > 0.5f ? 0xFFFFFFA0 : 0xFFFFFFFF, alpha));
			return;
		}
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

	/** The field behind a group of rows: a breath of light in a fine frame (Classic: a dark grey box). */
	public static void group(GuiGraphicsExtractor g, int x, int y, int w, int h, float alpha) {
		if (Theme.classic()) {
			Glass.rect(g, x, y, x + w, y + h, Ui.fade(0xFF000000, alpha));
			Glass.rect(g, x + 1, y + 1, x + w - 1, y + h - 1, Ui.fade(0xFF262626, alpha));
			return;
		}
		int edge = Ui.fade(0x18FFFFFF, alpha);
		Glass.round(g, x, y, w, h, Ui.R_GROUP, Ui.fade(0x0BFFFFFF, alpha), Ui.fade(0x07FFFFFF, alpha));
		Glass.stroke(g, x, y, w, h, Ui.R_GROUP, 1f, (px, py) -> edge);
	}

	/** A hairline (one screen pixel) from x0 to x1; in Classic a black line between two boxes. */
	public static void separator(GuiGraphicsExtractor g, int x0, int x1, int y, float alpha) {
		if (Theme.classic()) {
			Glass.rect(g, x0, y, x1, y + 1, Ui.fade(0xFF000000, alpha));
			return;
		}
		float hh = Ui.hair();
		int c = Ui.fade(Ui.SEPARATOR, alpha);
		Glass.quad(g, x0, y, c, x0, y + hh, c, x1, y + hh, c, x1, y, c);
	}
}
