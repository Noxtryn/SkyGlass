package dev.skyglass.overlay;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Lux;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * The look of the storage, wardrobe, loadout and equipment overlays (4.29; new on 25.12.2026, asked for: glassy, simpler, clearer, and a joy to
 * look at; docs/REDESIGN.md, "Licht"). The window is the player's own glass, darker, with their accent falling onto it as light; what lies on it has no
 * frames of its own any more - an item shines in its rarity, what is chosen or under the mouse shines in one colour, everything else is quiet. Drawn
 * with {@link Lux}. In Classic (6.12.2026) flat and matte, as all its windows: cards a step lighter than the window, slots a step darker.
 * Since 28.12.2026 (asked for: the same glass as the settings) it is quieter: clear glass over a soft world, a large white title, plain round buttons; light
 * only for what is chosen, and for the items.
 * A day later (asked for: all overlays in the one style) the window's frame is gone as well: clear panes ({@link Glass#pane}) over the soft world, the title on the world.
 * Everything goes through {@link Glass}, so a card is still one element for the game, and what does not change is built only once.
 */
public final class OverlayStyle {
	private OverlayStyle() {
	}

	/** Height of the header, and of what one can press in it and in a bar. */
	public static final int HEAD = 38, CONTROL = 16;
	/** How round a card and a well in it are. */
	private static final float CARD_R = 11, WELL_R = 4;

	private static int accent() {
		return GlassConfig.get().accent & 0xFFFFFF;
	}

	private record Look(String what, float w, float h, float lit, int rgb, float more, boolean soft, boolean light, int body, float opacity, float pixel) {
	}

	/** Something that can be lit, drawn from its corner: at rest and fully lit it is built once, on the way from one to the other in every frame. */
	private static void look(GuiGraphicsExtractor g, String what, float x, float y, float w, float h, float lit, int rgb, float more, Runnable draw) {
		Glass.kept(g, lit > 0 && lit < 1 ? null : new Look(what, w, h, lit, rgb, more, Theme.soft(), dev.skyglass.gui.Tone.light(), Theme.body(0x3A4350), Theme.opacity(), Glass.hp()), x, y, draw);
	}

	/** Behind everything: the world dimmed, as behind the settings. */
	static void backdrop(GuiGraphicsExtractor g, float fade) {
		if (Theme.classic()) g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), Glass.argb(Math.round(105 * fade), 0x000000), Glass.argb(Math.round(150 * fade), 0x000000));
		else Theme.veil(g, fade);
	}

	// ------------------------------------------------------------------------------------------------ the window

	/** The ground of an overlay: Classic's flat sheet; in Glassy there is none, its cards lie on the soft world. */
	public static void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (Theme.classic()) Glass.window(g, x, y, w, h);
	}

	/** Quiet words: grey on Classic's sheet, lighter on clear glass. */
	public static int quiet(int classic) {
		return Theme.classic() ? classic : 0xFFD5DBE5;
	}

	// ------------------------------------------------------------------------------------------------ the header

	private static final float BIG = 1.75f, SMALL = 0.9f;
	/** How long the light takes that runs over a title once when its window opens; how long ago that was (set in every frame, see {@link Overlay#beginFrame}). */
	private static final float GLINT_MS = 750;
	static long open = Long.MAX_VALUE;

	/** The header: the picture on a field of light, the title big, a quiet line under it - or, for a moment, what just happens ({@code news}). */
	public static void header(GuiGraphicsExtractor g, Font font, int x, int y, int w, ItemStack icon, String title, String sub, boolean news) {
		boolean classic = Theme.classic();
		int tx = x + 10, ty = y + 8, side = 24;
		int down = sub == null || sub.isEmpty() ? 5 : 0; // the title alone stands beside the middle of the picture
		Glass.begin();
		try {
			if (classic) Glass.flat(g, tx, ty, side, side, Ui.R_CONTROL, Theme.F_HOT, 0, 1f);
			else {
				int rgb = accent();
				look(g, "field", tx, ty, side, side, 1, rgb, 0, () -> {
					Glass.pane(g, 0, 0, side, side, 7, 1f, false);
				});
			}
		} finally {
			Glass.end(g);
		}
		if (icon != null) dev.skyglass.gui.ItemPictures.item(g, icon, tx + 4, ty + 4);
		int max = Math.max(40, w - 52);
		String cut = Glass.ellipsize(font, title, Math.round(max / BIG));
		if (classic) Glass.textScaled(g, font, cut, x + 42, y + 9 + down, BIG, 0xFFFFFFFF);
		else {
			g.pose().pushMatrix();
			g.pose().translate(x + 42, y + 7 + down);
			g.pose().scale(BIG, BIG);
			if (open < GLINT_MS) g.text(font, Lux.glint(cut, accent(), open / GLINT_MS), 0, 0, 0xFFFFFFFF, false);
			else g.text(font, cut, 0, 0, 0xFFFFFFFF, false);
			g.pose().popMatrix();
		}
		if (sub != null && !sub.isEmpty()) Glass.textScaled(g, font, Glass.ellipsize(font, sub, Math.round(max / SMALL)), x + 42, y + (classic ? 24 : 25), classic ? 1 : SMALL, news || !classic ? 0xFFFFFFFF : 0xC8C9D3E3);
	}

	/** The room the header's words take, from the window's left edge: to the right of it there are controls. */
	public static final int WORDS = 176;

	/** Where the controls in a header stand. */
	public static int controlY(int y) {
		return y + (HEAD - CONTROL) / 2 + 1;
	}

	// ------------------------------------------------------------------------------------------------ cards and what is in them

	/** A card inside the window; {@code selected}: it shines, and under the mouse it does a little - in {@code color} (0: the accent). */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, boolean selected, int color) {
		int mark = (color != 0 ? color : accent()) & 0xFFFFFF;
		if (Theme.classic()) {
			Glass.flatCard(g, x, y, w, h, hover, selected, mark);
			return;
		}
		float lit = selected ? 1 : hover > 0.01f ? hover : 0;
		look(g, "card", x, y, w, h, lit, lit > 0 ? mark : 0, selected ? 1 : 0, () -> {
			if (selected) Lux.halo(g, 0, 0, w, h, CARD_R, 6, mark, 0.12f);
			Glass.pane(g, 0, 0, w, h, CARD_R, 1f, false);
			if (lit == 0) return;
			Lux.spot(g, 0, 0, w, h, CARD_R, w * 0.24f, 0, w * 0.9f, Math.min(h, selected ? 96 : 64), Lux.first(mark), (selected ? 0.25f : 0.16f) * lit);
			Lux.rim(g, 0, 0, w, h, CARD_R, selected ? 1.5f : 1f, mark, (selected ? 0.85f : 0.55f) * lit, (selected ? 0.5f : 0.2f) * lit);
		});
		if (selected && Lux.flows()) Lux.flow(g, x, y, w, h, CARD_R, mark, 0.2f); // the moving light, where one is
	}

	/** Where something is that nobody has seen yet, or nothing at all: only a breath of a card. */
	public static void blank(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		if (Theme.classic()) {
			Glass.flatCard(g, x, y, w, h, hover, false, accent());
			return;
		}
		int mark = accent();
		float lit = hover > 0.01f ? hover : 0;
		look(g, "blank", x, y, w, h, lit, lit > 0 ? mark : 0, 0, () -> {
			Glass.pane(g, 0, 0, w, h, CARD_R, 0.62f, false);
			if (lit == 0) return;
			Lux.spot(g, 0, 0, w, h, CARD_R, w / 2f, 0, w * 0.8f, Math.min(h, 80), Lux.first(mark), 0.15f * lit);
			Lux.rim(g, 0, 0, w, h, CARD_R, 1f, mark, 0.7f * lit, 0.22f * lit);
		});
	}

	private record Stage(int w, int h, int feet, int rgb, float pixel) {
	}

	/** The light somebody stands in on a card: it comes from the floor and is brightest at their feet ({@code feet}: how far down those are). */
	public static void stage(GuiGraphicsExtractor g, int x, int y, int w, int h, int feet, int rgb) {
		if (Theme.classic()) return;
		Glass.kept(g, new Stage(w, h, feet, rgb, Glass.hp()), x, y, () -> {
			int one = Lux.first(rgb);
			Lux.spot(g, 0, 0, w, h, CARD_R, w / 2f, h, w * 0.86f, h * 0.66f, one, 0.30f);
			Lux.spot(g, 0, 0, w, h, CARD_R, w / 2f, feet, w * 0.5f, Math.max(7, w * 0.15f), Glass.lighten(one, 0.35f), 0.42f);
		});
	}

	private record Beam(int w, int h, int side, int rgb, float pixel) {
	}

	/** The light of an item at the left end of a row, {@code side} wide: it falls along the row, and a bright line stands at its beginning. */
	public static void beam(GuiGraphicsExtractor g, int x, int y, int w, int h, int side, int rgb) {
		if (Theme.classic()) {
			Glass.round(g, x + 3, y + 6, 2, h - 12, 1, 0xFF000000 | rgb);
			return;
		}
		Glass.kept(g, new Beam(w, h, side, rgb, Glass.hp()), x, y, () -> {
			int one = Lux.first(rgb), c = 0xFF000000 | Glass.lighten(one, 0.2f);
			Lux.spot(g, 0, 0, w, h, CARD_R, side / 2f, h / 2f, w * 0.72f, h * 1.5f, one, 0.20f);
			Lux.spot(g, 0, 0, w, h, CARD_R, side / 2f, h / 2f, side * 0.8f, side * 0.8f, Glass.lighten(one, 0.2f), 0.24f);
			Lux.halo(g, 2.5f, 7, 2, h - 14, 1, 4, rgb, 0.22f);
			Glass.shape(g, 2.5f, 7, 2, h - 14, 1, (px, py) -> c);
		});
	}

	private record Foot(int w, java.util.List<Integer> colors, boolean classic, float pixel) {
	}

	/** At the foot of a card: a line with a part for each piece, in the colour of its rarity (-1: none). */
	public static void foot(GuiGraphicsExtractor g, int x, int y, int w, java.util.List<Integer> colors) {
		int n = colors.size();
		if (n == 0) return;
		boolean classic = Theme.classic();
		Glass.kept(g, new Foot(w, colors, classic, Glass.hp()), x, y, () -> {
			float gap = 2, part = (w - (n - 1) * gap) / n;
			for (int i = 0; i < n; i++) {
				int rgb = colors.get(i);
				if (rgb < 0) continue;
				float px = i * (part + gap);
				int c = 0xFF000000 | (classic ? rgb : Lux.first(rgb));
				if (!classic) Lux.halo(g, px, 0, part, 2, 1, 3, rgb, 0.2f);
				Glass.shape(g, px, 0, part, 2, 1, (qx, qy) -> c);
			}
		});
	}

	/** A slot set into the glass: a dark hollow, the accent in it while the mouse is on it. */
	public static void slot(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		if (Theme.classic()) {
			Glass.flatSlot(g, x, y, w, h, hover);
			return;
		}
		look(g, "well", x, y, w, h, 0, 0, 0, () -> Lux.well(g, 0, 0, w, h, wellR(w, h)));
		lit(g, x, y, w, h, hover);
	}

	private record Wells(int rows, int cellW, int cell, int split, boolean classic, float pixel) {
	}

	/** The hollows of a whole grid of nine columns, built once: {@code split} pixels between its last row and the ones above (0: none). */
	public static void wells(GuiGraphicsExtractor g, int x, int y, int rows, int cellW, int cell, int split) {
		Glass.kept(g, new Wells(rows, cellW, cell, split, Theme.classic(), Glass.hp()), x, y, () -> {
			for (int i = 0; i < rows * 9; i++) slot(g, i % 9 * cellW, i / 9 * cell + (i / 9 == rows - 1 ? split : 0), cellW - 1, cell - 1, 0);
		});
	}

	private record Places(java.util.List<Integer> places, int columns, int cell, boolean classic, float pixel) {
	}

	/** Hollows at some places of a grid ({@code places}: counted along its rows), built once. */
	public static void wells(GuiGraphicsExtractor g, int x, int y, java.util.List<Integer> places, int columns, int cell) {
		Glass.kept(g, new Places(places, columns, cell, Theme.classic(), Glass.hp()), x, y, () -> {
			for (int i : places) slot(g, i % columns * cell, i / columns * cell, cell - 1, cell - 1, 0);
		});
	}

	/** The accent in a slot the mouse is on, over its hollow. */
	public static void lit(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		if (hover <= 0.01f) return;
		if (Theme.classic()) Glass.flatSlot(g, x, y, w, h, hover);
		else {
			int rgb = accent();
			look(g, "lit", x, y, w, h, hover, rgb, 0, () -> Lux.lit(g, 0, 0, w, h, wellR(w, h), rgb, hover));
		}
	}

	/** Around what the search found. */
	public static void found(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		mark(g, x, y, w, h, accent());
	}

	/** Around one slot of many: light in this colour. */
	public static void mark(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb) {
		if (Theme.classic()) {
			Glass.outline(g, x - 1, y - 1, w + 2, h + 2, 3, 0xFF000000 | rgb);
			return;
		}
		look(g, "mark", x, y, w, h, 1, rgb, 0, () -> {
			Lux.halo(g, 0, 0, w, h, wellR(w, h), 5, rgb, 0.40f);
			Lux.rim(g, 0, 0, w, h, wellR(w, h), 2f, rgb, 1f, 0.8f);
		});
	}

	/** Over what it did not. */
	public static void veil(GuiGraphicsExtractor g, float x, float y, float w, float h, float r) {
		look(g, "veil", x, y, w, h, 0, 0, r, () -> Glass.small(g, 0, 0, w, h, r, 1, 1, (px, py) -> 0xA806090F));
	}

	private static float wellR(int w, int h) {
		return Math.min(WELL_R + (Math.min(w, h) > 24 ? 2 : 0), Math.min(w, h) / 3f);
	}

	/** The rarity of what lies in a slot, as light (Classic: as the coloured box it is everywhere); nothing without one, or with "Rarity colors" off. */
	public static void prize(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int w, int h) {
		int rgb = Rarity.colorOf(stack);
		if (rgb < 0) return;
		if (Theme.classic()) {
			Rarity.paint(g, stack, x, y, w, h);
			return;
		}
		shine(g, x, y, w, h, rgb, Math.min(1, GlassConfig.get().rarityOpacity * 1.6f));
	}

	/** Light of a colour from the foot of a slot, for what has no rarity but is worth a look. */
	public static void shine(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, float strength) {
		look(g, "prize", x, y, w, h, 1, rgb, strength, () -> Lux.prize(g, 0, 0, w, h, wellR(w, h), rgb, strength));
	}

	// ------------------------------------------------------------------------------------------------ controls

	/** A button; {@code active}: what one came for. Under the mouse it lights up. */
	public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean active, float hover) {
		boolean classic = Theme.classic();
		float r = h / 2f, lit = active ? 1 : hover > 0.01f ? hover : 0;
		int rgb = accent();
		if (classic) Controls.plate(g, x, y, w, h, active ? Glass.argb(0xFF, rgb) : Theme.F_CTRL, hover, 1f);
		else look(g, "button", x, y, w, h, lit, lit > 0 ? rgb : 0, 0, () -> {
			int over = Glass.lerp(0x00FFFFFF, 0x34FFFFFF, lit), full = 0xFF000000 | Lux.first(rgb);
			if (!active) Glass.pane(g, 0, 0, w, h, r, 1f, false);
			if (active || lit > 0) Glass.shape(g, 0, 0, w, h, r, (px, py) -> active ? full : over);
		});
		if (label != null && !label.isEmpty()) g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, classic ? active ? Theme.ink(accent()) : 0xFFFFFFFF : active ? ink(1) : 0xFFFFFFFF, false);
	}

	/** The colour of words on a button that lights up. */
	public static int ink(float lit) {
		return Glass.lerp(0xFFE4E9F2, Theme.ink(Lux.first(accent())), lit);
	}

	/** How wide the tabs are. */
	public static int tabsW(Font font, String[] names) {
		int w = 4;
		for (String n : names) w += font.width(n) + 16;
		return w;
	}

	/**
	 * Tabs next to each other in one hollow, the chosen one lit; {@code at} glides from one to the next (0 .. n-1). Returns the tab under the mouse, -1 for none.
	 */
	public static int tabs(GuiGraphicsExtractor g, Font font, int x, int y, String[] names, float at, int mouseX, int mouseY) {
		boolean classic = Theme.classic();
		int n = names.length, w = tabsW(font, names), over = -1, h = CONTROL;
		int[] left = new int[n + 1];
		left[0] = x + 2;
		for (int i = 0; i < n; i++) {
			left[i + 1] = left[i] + font.width(names[i]) + 16;
			if (Glass.inside(mouseX, mouseY, left[i], y, left[i + 1] - left[i], h)) over = i;
		}
		int a = Math.max(0, Math.min(n - 1, (int) at)), b = Math.min(n - 1, a + 1);
		float t = at - a, sx = left[a] + (left[b] - left[a]) * t, sw = left[a + 1] - left[a] + (left[b + 1] - left[b] - left[a + 1] + left[a]) * t;
		Glass.begin();
		try {
			if (classic) {
				Glass.flat(g, x, y, w, h, Ui.R_CONTROL, Theme.F_FIELD, Theme.F_LINE, 1f);
				Glass.flat(g, sx, y + 2, sw, h - 4, Ui.R_CONTROL - 1.5f, Theme.F_CTRL_HOT, 0, 1f);
			} else {
				int rgb = accent();
				look(g, "hollow", x, y, w, h, 0, 0, 0, () -> {
					Glass.pane(g, 0, 0, w, h, h / 2f, 1f, false);
				});
				gloss(g, sx, y + 2, sw, h - 4, (h - 4) / 2f, rgb, t == 0);
			}
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < n; i++) {
			float on = Math.max(0, 1 - Math.abs(at - i));
			int c = classic ? on > 0.5f ? 0xFFFFFFFF : i == over ? 0xFFD3D8E0 : Ui.SECONDARY : Glass.lerp(i == over ? 0xFFFFFFFF : 0xFFE4E9F2, Theme.ink(Lux.first(accent())), on);
			g.text(font, names[i], left[i] + 8, y + (h - 8) / 2, c, false);
		}
		return over;
	}

	/** The search field with its magnifier; text and cursor are the caller's, from {@code x + 17}. */
	public static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover) {
		Glass.begin();
		try {
			if (Theme.classic()) Controls.input(g, x, y, w, h, focused, hover, 1f);
			else {
				float r = h / 2f, lit = focused ? 1 : hover > 0.01f ? hover * 0.6f : 0;
				int rgb = accent();
				look(g, "input", x, y, w, h, lit, lit > 0 ? rgb : 0, 0, () -> {
					Glass.pane(g, 0, 0, w, h, r, 1f, false);
					if (lit > 0) Lux.rim(g, 0, 0, w, h, r, 1f, rgb, lit, 0.5f * lit);
				});
			}
			float cx = x + 8.5f, cy = y + h / 2f - 0.8f;
			int ink = focused || !Theme.classic() ? 0xF0FFFFFF : 0xB0C9D3E3;
			Glass.ring(g, cx, cy, 2.1f, 3.1f, ink);
			Glass.quad(g, cx + 1.5f, cy + 2.4f, ink, cx + 2.4f, cy + 1.5f, ink, cx + 5f, cy + 4.1f, ink, cx + 4.1f, cy + 5f, ink);
		} finally {
			Glass.end(g);
		}
	}

	/** A small glossy plate with its glow; {@code still}: it does not glide just now. */
	private static void gloss(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, boolean still) {
		look(g, "gloss", x, y, w, h, still ? 1 : 0.5f, rgb, r, () -> {
			int full = 0xFF000000 | Lux.first(rgb);
			Glass.shape(g, 0, 0, w, h, r, (px, py) -> full);
		});
	}

	private static final float LABEL = 0.7f;

	/** How wide a label is. */
	public static int labelW(Font font, String text) {
		return Math.round(font.width(text) * LABEL) + 9;
	}

	/** A small glossy label ("LIVE", "EQUIPPED") nine pixels high. */
	public static void label(GuiGraphicsExtractor g, Font font, String text, float x, float y, int rgb) {
		int w = labelW(font, text);
		boolean classic = Theme.classic();
		Glass.begin();
		try {
			if (classic) Glass.flat(g, x, y, w, 9, 3, 0xFF000000 | rgb, 0, 1f);
			else gloss(g, x, y, w, 9, 3.5f, rgb, true);
		} finally {
			Glass.end(g);
		}
		g.pose().pushMatrix();
		g.pose().translate(x + 4.5f, y + 1.7f);
		g.pose().scale(LABEL, LABEL);
		g.text(font, text, 0, 0, Theme.ink(classic ? rgb : Lux.first(rgb)), false);
		g.pose().popMatrix();
	}

	/** The scroll bar: a faint track and the thumb in the accent, a little wider while the mouse is on it or pulls it ({@code lit}). */
	static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int thumbY, int thumbH, boolean lit) {
		int w = lit ? 5 : 3, tx = lit ? x - 1 : x;
		Glass.begin();
		try {
			Glass.round(g, x, y, 3, h, 1, Theme.classic() ? Theme.F_CARD : 0x40000000);
			if (Theme.classic()) Glass.round(g, tx, thumbY, w, thumbH, lit ? 2 : 1, lit ? 0xFF7B8492 : 0xFF5A616D);
			else {
				int rgb = accent(), one = Lux.first(rgb), two = Lux.second(rgb);
				look(g, "thumb", tx, thumbY, w, thumbH, 1, rgb, 0, () -> {
					Lux.halo(g, 0, 0, w, thumbH, w / 2f, 5, rgb, lit ? 0.6f : 0.4f);
					Glass.shape(g, 0, 0, w, thumbH, w / 2f, (px, py) -> Glass.lerp(0xFF000000 | one, 0xFF000000 | two, py / thumbH));
				});
			}
		} finally {
			Glass.end(g);
		}
	}

	/** A title inside a card, in white or - quiet - in grey. */
	public static FormattedCharSequence words(String text, boolean lit, int rgb) {
		return lit && !Theme.classic() ? Lux.title(text, rgb) : net.minecraft.network.chat.Component.literal(text).getVisualOrderText();
	}
}
