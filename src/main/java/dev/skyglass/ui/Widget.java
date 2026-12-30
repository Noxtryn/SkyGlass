package dev.skyglass.ui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Shared HUD and menu cards. Measure using the same font that will draw each theme. */
public final class Widget {
	/** 6.12.2026: a picture of SkyGlass's own (the farming icons, garden/FarmIcons) - drawn at x, y, {@code size} GUI pixels square. */
	public interface Pic {
		void draw(GuiGraphicsExtractor g, float x, float y, float size);

		/** The game's own item for the same thing: what Classic shows in its place (null: nothing). */
		default ItemStack item() {
			return null;
		}
	}

	/** One line of a widget. {@code frac} below 0: no bar. */
	static final class Row {
		final ItemStack icon;
		/** A picture of SkyGlass's own in the place of an item's (6.12.2026). */
		Pic pic;
		final String label, value, extra;
		final int labelColor, barColor;
		final float frac;
		/** The value's colour (1.59.35: a grey "+ 4 others"). */
		int valueColor = Ui.LABEL;
		/** 0 a line, {@link #RULE} a fine line across, {@link #GRAPH} a chart, {@link #BAND} a category's band: its name (and a note as the value) in {@code barColor}. */
		int kind;
		/** The symbol before the name ({@link Signs}; a dot without one) and its colour (-1: the value's, the name's or the category's). */
		int sign = Signs.DOT, signRgb = -1;
		int extraColor = Ui.SECONDARY;
		/** How much of the whole this line is (0..1): shown below the item in Glassy and behind it in Classic. */
		float share;
		int shareRgb = -1;
		/** A chart's columns, 0..1 each. */
		float[] parts;
		/** When something came in on this line (3.2): it glows in its label's colour for a few seconds. 0 = never. */
		long litAt;

		Row(ItemStack icon, String label, int labelColor, String value, String extra, float frac, int barColor) {
			this.icon = icon;
			this.label = label == null ? "" : label;
			this.labelColor = labelColor;
			this.value = value == null ? "" : value;
			this.extra = extra == null ? "" : extra;
			this.frac = frac;
			this.barColor = barColor;
		}

		/** Whether the line starts with a picture (an item's or one of SkyGlass's own). */
		boolean pictured() {
			return icon != null || pic != null;
		}
	}

	public final String id;
	public final int tint;
	public final String title;
	public final int width;
	/** The kinds of a row that are no line. */
	static final int RULE = 2, GRAPH = 3, BAND = 4, CURVE = 5;
	/** The grey-blue names of lines that say how the grind goes; with bands they take a breath of their symbol's colour, as {@link Ui#FIELD} does. */
	static final int QUIET = 0xFFC9D3E3;
	String trailing = "", hero = "", unit = "", caption = "";
	int trailingColor = Ui.SECONDARY, heroColor = Ui.LABEL;
	/** 6.12.2026: a picture of SkyGlass's own in the header, in the place of the symbol. */
	Pic picture;
	/** The head's symbol and the one before the big number ({@link Signs}). */
	final int sign;
	int heroSign = Signs.NONE;
	private BandFace face;
	final List<Row> rows = new ArrayList<>();
	final List<String> foot = new ArrayList<>();
	private int height;
	/** A short light around the whole card (3.2: a goal reached, a rare drop): when, and in which colour. */
	long flashAt;
	int flashRgb;
	static final long FLASH_MS = 1500;

	private Widget(String id, int sign, int tint, String title, int width) {
		this.id = id;
		this.sign = sign;
		this.tint = tint & 0xFFFFFF;
		this.title = title;
		this.width = width;
	}

	/**
	 * A new widget for the HUD element {@code id} (see HudLayout): the symbol in its head ({@link Signs}; none where it has a {@link #picture}) and its
	 * colour (0xRRGGBB; {@link Hues} for what belongs to a part of SkyBlock).
	 */
	public static Widget of(String id, int sign, int tint, String title, int width) {
		return new Widget(id, sign, tint, title, width);
	}

	// ------------------------------------------------------------------------------------------------ building

	/** 6.12.2026: a picture of SkyGlass's own in the header (the crop you farm), in the place of the symbol. */
	public Widget picture(Pic p) {
		picture = p;
		return this;
	}

	/** 6.12.2026: the line added last starts with a picture of SkyGlass's own. */
	public Widget pic(Pic p) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).pic = p;
		return this;
	}

	/** A category: a band in its own colour with its symbol and name - what follows belongs to it. Classic: a little air. */
	public Widget band(int sign, String name, int rgb) {
		return band(sign, name, rgb, "");
	}

	/** The same with a note at its right end ("26 kinds"). */
	public Widget band(int sign, String name, int rgb, String note) {
		Row r = new Row(null, name, 0, note, "", -1, rgb & 0xFFFFFF);
		r.kind = BAND;
		r.sign = sign;
		rows.add(r);
		return this;
	}

	/** The line added last has this symbol, in the colour of its value (or its name, or its category). */
	public Widget sign(int sign) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).sign = sign;
		return this;
	}

	/** The same in a colour of its own (0xRRGGBB). */
	public Widget sign(int sign, int rgb) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).signRgb = rgb & 0xFFFFFF;
		return sign(sign);
	}

	/** The line added last is this much of the whole (0..1): it is tinted so far in its name's colour. */
	public Widget share(double part) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).share = (float) part;
		return this;
	}

	/** The line added last is filled so far (0..1) in this colour: a bar without a line of its own, for long lists. */
	public Widget fill(double part, int rgb) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).shareRgb = rgb & 0xFFFFFF;
		return share(part);
	}

	/** The grey extra of the line added last in a colour of its own. */
	public Widget extraColor(int argb) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).extraColor = argb;
		return this;
	}

	/** Grey text right of the title: a total, a timer, "Session". */
	public Widget trailing(String t) {
		trailing = t == null ? "" : t;
		return this;
	}

	public Widget trailing(String t, int argb) {
		trailingColor = argb;
		return trailing(t);
	}

	/** The big number under the header ("2,376") and a grey unit after it ("kills/h"). */
	public Widget hero(String value, String unit) {
		hero = value == null ? "" : value;
		this.unit = unit == null ? "" : unit;
		return this;
	}

	/** A symbol before the big number that says what it is, in the place of the unit (Classic keeps the unit). */
	public Widget heroSign(int sign) {
		heroSign = sign;
		return this;
	}

	/** The big number in a colour of its own (1.59.35: the powder card's pink); white without it. */
	public Widget heroColor(int argb) {
		heroColor = argb;
		return this;
	}

	/** A grey line under the big number. */
	public Widget caption(String s) {
		caption = s == null ? "" : s;
		return this;
	}

	public Widget row(String label, String value) {
		return row(null, label, Ui.FIELD, value, "");
	}

	public Widget row(String label, String value, String extra) {
		return row(null, label, Ui.FIELD, value, extra);
	}

	/** A line: an item picture (or null), the label in its colour, the value on the right and a grey extra left of the value. */
	public Widget row(ItemStack icon, String label, int labelColor, String value, String extra) {
		rows.add(new Row(icon, label, labelColor, value, extra, -1, 0));
		return this;
	}

	/** The same line with the value in its own colour (1.59.35: the grey "+ 4 others" at the foot of a list). */
	public Widget row(ItemStack icon, String label, int labelColor, String value, String extra, int valueColor) {
		Row r = new Row(icon, label, labelColor, value, extra, -1, 0);
		r.valueColor = valueColor;
		rows.add(r);
		return this;
	}

	/** A line with a thin bar under it, filled to {@code frac} in {@code barRgb} (0 = the widget's colour). */
	public Widget bar(ItemStack icon, String label, int labelColor, String value, String extra, float frac, int barRgb) {
		rows.add(new Row(icon, label, labelColor, value, extra, Ui.clamp01(frac), barRgb == 0 ? tint : barRgb & 0xFFFFFF));
		return this;
	}

	public Widget bar(String label, String value, float frac) {
		return bar(null, label, Ui.FIELD, value, "", frac, 0);
	}

	/**
	 * (2.2) A line with a sharp item picture as big as the text is tall (12 pixels) in front of the label - for lists of items, where
	 * the picture says what it is at a glance.
	 */
	public Widget item(ItemStack icon, String label, int labelColor, String value, String extra, int valueColor) {
		return row(icon, label, labelColor, value, extra, valueColor);
	}

	/**
	 * (3.2) The line added last glows in its label's colour, fading over four seconds from {@code at} - "this just came in". Nothing with
	 * Effects: Off. Cheap: one more shape in the card's batch while it fades.
	 */
	public Widget lit(long at) {
		if (!rows.isEmpty()) rows.get(rows.size() - 1).litAt = at;
		return this;
	}

	/** (3.2) The card's edge lights up in {@code rgb} for a moment from {@code at} (a goal, a rare drop). Nothing with Effects: Off. */
	public Widget flash(long at, int rgb) {
		flashAt = at;
		flashRgb = rgb & 0xFFFFFF;
		return this;
	}

	/** (2.2) A fine line across the card, between parts of it. */
	public Widget rule() {
		Row r = new Row(null, "", 0, "", "", -1, 0);
		r.kind = RULE;
		rows.add(r);
		return this;
	}

	/** 6.12.2026: a small chart across the card - a column of cells per part (0..1), the last one the newest and the brightest. Classic leaves it out. */
	public Widget graph(float[] parts, int rgb) {
		if (parts == null || parts.length == 0) return this;
		Row r = new Row(null, "", 0, "", "", -1, rgb & 0xFFFFFF);
		r.kind = GRAPH;
		r.parts = parts.clone();
		rows.add(r);
		return this;
	}

	/** 27.12.2026: how something went, as a line with light under it, across the card - the values 0..1, the newest at the right. */
	public Widget curve(float[] values, int rgb) {
		if (values == null || values.length < 2) return this;
		Row r = new Row(null, "", 0, "", "", -1, rgb & 0xFFFFFF);
		r.kind = CURVE;
		r.parts = values.clone();
		rows.add(r);
		return this;
	}

	/** A grey line at the foot (long ones wrap). */
	public Widget foot(String line) {
		if (line != null && !line.isEmpty()) foot.add(line);
		return this;
	}

	public boolean isEmpty() {
		return rows.isEmpty() && hero.isEmpty() && foot.isEmpty();
	}

	/** Measures and cuts every text to the room it has (call once after building, not every frame) - in the letters it is drawn in, wherever it is built. */
	public Widget layout(Font font) {
		return measure(font, Theme.classic());
	}

	/** {@code asPlain}: as Classic's HUD has it - lines of text in the game's letters; a card beside a menu is none of those (6.12.2026). */
	private Widget measure(Font font, boolean asPlain) {
		int was = asPlain ? Letters.beginGame() : Letters.beginCard();
		try {
			return cut(font, asPlain);
		} finally {
			Letters.end(was);
		}
	}

	/** A category that stayed empty has no band, and a fine line stands between two things only. */
	private void tidy() {
		for (int i = rows.size() - 1; i >= 0; i--) {
			int kind = rows.get(i).kind, next = i + 1 < rows.size() ? rows.get(i + 1).kind : RULE, before = i > 0 ? rows.get(i - 1).kind : BAND;
			if (kind == BAND && (next == BAND || next == RULE) || kind == RULE && (next == RULE || next == BAND || before == BAND)) rows.remove(i);
		}
	}

	private Widget cut(Font font, boolean asPlain) {
		tidy();
		plain = asPlain;
		face = new BandFace(this, font);
		height = face.height;
		return this;
	}

	/** The grey lines at the foot as they fit: "a · b · c" with as many parts on a line as there is room for (never in the middle of one), three lines at most. */
	static List<String> footLines(Font font, List<String> foot, int inner) {
		List<String> lines = new ArrayList<>();
		for (String f : foot) {
			if (!f.contains(" · ")) {
				lines.addAll(Texts.wrap(font, f, inner));
				continue;
			}
			String cur = "";
			for (String p : f.split(" · ")) {
				String next = cur.isEmpty() ? p : cur + " · " + p;
				if (!cur.isEmpty() && font.width(next) > inner) {
					lines.add(Texts.fit(font, cur, inner));
					cur = p;
				} else cur = next;
			}
			if (!cur.isEmpty()) lines.add(Texts.fit(font, cur, inner));
		}
		return lines.size() > 3 ? List.copyOf(lines.subList(0, 3)) : lines;
	}

	/** The size of the big number that is {@code width} wide in the text's own size, with {@code room} for it: 2, less when it is too long, 1 at least. */
	static float heroScale(int width, int room) {
		return width * 2 <= room ? 2f : Math.max(1f, room / (float) width);
	}

	public int height() {
		return height;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	static int radius() {
		int c = GlassConfig.get().cornerRadius;
		return c <= 0 ? 0 : Math.min(14, c + 2); // 2.3: square when the corners are set to 0, as on the website; 6.12.2026: a little tighter
	}

	/** Draws the widget with its HUD element (moved and scaled where the player put it in the HUD editor). */
	public void show(GuiGraphicsExtractor g, Font font, int x, int y) {
		if (plain != Theme.classic()) measure(font, Theme.classic()); // the theme was changed since it was laid out
		HudLayout.begin(g, id, x, y, width, height);
		try {
			paint(g, font, x, y);
		} finally {
			HudLayout.end(g);
		}
	}

	private boolean plain;

	public void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
		if (plain != Theme.plain()) measure(font, Theme.plain());
		paint(g, font, x, y);
	}

	private void paint(GuiGraphicsExtractor g, Font font, int x, int y) {
		int was = plain ? Letters.beginGame() : Letters.beginCard();
		try {
			face.draw(g, font, x, y);
		} finally {
			Letters.end(was);
		}
	}
}
