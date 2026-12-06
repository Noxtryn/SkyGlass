package dev.skyglass.ui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * A HUD card in the system look (docs/REDESIGN.md, phase 3): every card has the same frame, a header with its symbol and title in
 * its colour, an optional big number, rows (item picture, label, value, a grey extra, a thin bar) and grey lines at the foot - so all
 * cards read alike and only the content differs.
 * <p>
 * A feature builds its widget when its data changes, at most once a second, and calls {@link #layout} then: that measures and cuts
 * every text. {@link #show} draws it each frame without working anything out: the glass, the bars and the symbol as one batch, then
 * the item pictures, then the text.
 */
public final class Widget {
	private static final int PAD = 8, ROW = 11, BAR_ROW = 15, BIG_ROW = 15, CHIP_H = 14, RULE_H = 7, GRAPH_H = 19, GRAPH_CELLS = 4;
	/** The title with the scale under it. */
	private static final int HEAD = 24;

	/** A pill of a {@link #chips} row (2.2): a picture, a word, a value; the chosen one in the accent colour. */
	public record Chip(ItemStack icon, String label, String value, boolean active) {
	}

	/** 6.12.2026: a picture of SkyGlass's own (the farming icons, garden/FarmIcons) - drawn at x, y, {@code size} GUI pixels square. */
	public interface Pic {
		void draw(GuiGraphicsExtractor g, float x, float y, float size);

		/** The game's own item for the same thing: what Classic shows in its place (null: nothing). */
		default ItemStack item() {
			return null;
		}
	}

	/** One line of a widget. {@code frac} below 0: no bar. */
	private static final class Row {
		final ItemStack icon;
		/** A picture of SkyGlass's own in the place of an item's (6.12.2026). */
		Pic pic;
		final String label, value, extra;
		final int labelColor, barColor;
		final float frac;
		/** The value's colour (1.59.35: a grey "+ 4 others"). */
		int valueColor = Ui.LABEL;
		String labelFit = "";
		int valueW, extraW;
		/** 0 a line, 1 a row of chips, 2 a fine line across, 3 a chart. */
		int kind;
		/** A chart's columns, 0..1 each. */
		float[] parts;
		List<Chip> chips = List.of();
		/** The chips laid out: x, y (from the row's top), width per chip; and the rows of chips. */
		int[][] chipAt = new int[0][];
		int chipLines = 1;
		boolean big;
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
			this.big = icon != null && frac < 0; // 2.3: every item picture as big as the text (not on a line with a bar)
		}

		int h() {
			if (kind == 1) return chipLines * (CHIP_H + 3) + 2;
			if (kind == 2) return RULE_H;
			if (kind == 3) return GRAPH_H;
			return frac >= 0 ? BAR_ROW : big() ? BIG_ROW : ROW;
		}

		/** Whether the line starts with a picture (an item's or one of SkyGlass's own). */
		boolean pictured() {
			return icon != null || pic != null;
		}

		/** A picture as big as the text is tall: every picture on a line without a bar. */
		boolean big() {
			return pic != null ? frac < 0 : big && icon != null;
		}

		/** How far the label (and a bar) moves to the right for the picture; SkyGlass's own ones stand in one column, on lines with a bar too. */
		int indent() {
			return !pictured() ? 0 : pic != null || big() ? 15 : 11;
		}
	}

	public final String id;
	public final Symbols.Glyph symbol;
	public final int tint;
	public final String title;
	public final int width;
	private String trailing = "", hero = "", unit = "", caption = "";
	private int trailingColor = Ui.SECONDARY, heroColor = Ui.LABEL;
	/** 6.12.2026: a picture of SkyGlass's own in the header, in the place of the symbol. */
	private Pic picture;
	private final List<Row> rows = new ArrayList<>();
	private final List<String> foot = new ArrayList<>();
	private List<String> footFit = List.of();
	private String titleFit = "", heroFit = "", captionFit = "";
	private int trailingW, heroW, height;
	/** Twice the text's size; smaller when the number would not fit. */
	private float heroScale = 2f;
	/** A short light around the whole card (3.2: a goal reached, a rare drop): when, and in which colour. */
	private long flashAt;
	private int flashRgb;
	private boolean anyLit;
	private static final long LIT_MS = 4000, FLASH_MS = 1500;

	private Widget(String id, Symbols.Glyph symbol, int tint, String title, int width) {
		this.id = id;
		this.symbol = symbol;
		this.tint = tint & 0xFFFFFF;
		this.title = title;
		this.width = width;
	}

	/** A new widget for the HUD element {@code id} (see HudLayout), in the colour {@code tint} (0xRRGGBB). */
	public static Widget of(String id, Symbols.Glyph symbol, int tint, String title, int width) {
		return new Widget(id, symbol, tint, title, width);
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
		Row r = new Row(icon, label, labelColor, value, extra, -1, 0);
		r.valueColor = valueColor;
		r.big = true;
		rows.add(r);
		return this;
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

	/** (2.2) A row of pills (wraps when they do not fit). */
	public Widget chips(List<Chip> c) {
		if (c == null || c.isEmpty()) return this;
		Row r = new Row(null, "", 0, "", "", -1, 0);
		r.kind = 1;
		r.chips = List.copyOf(c);
		rows.add(r);
		return this;
	}

	/** (2.2) A fine line across the card, between parts of it. */
	public Widget rule() {
		Row r = new Row(null, "", 0, "", "", -1, 0);
		r.kind = 2;
		rows.add(r);
		return this;
	}

	/** 6.12.2026: a small chart across the card - a column of cells per part (0..1), the last one the newest and the brightest. Classic leaves it out. */
	public Widget graph(float[] parts, int rgb) {
		if (parts == null || parts.length == 0) return this;
		Row r = new Row(null, "", 0, "", "", -1, rgb & 0xFFFFFF);
		r.kind = 3;
		r.parts = parts.clone();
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
		boolean was = Letters.begin();
		try {
			return measure(font);
		} finally {
			Letters.end(was);
		}
	}

	private Widget measure(Font font) {
		int inner = width - 2 * PAD;
		anyLit = false;
		for (Row r : rows) anyLit |= r.litAt > 0;
		trailingW = trailing.isEmpty() ? 0 : font.width(trailing);
		titleFit = Texts.fit(font, title, inner - 13 - (trailingW > 0 ? trailingW + 6 : 0));
		classic = Theme.classic();
		if (classic) return plain(font);
		int h = HEAD;
		if (!hero.isEmpty()) {
			int unitW = unit.isEmpty() ? 0 : font.width(unit) + 3;
			// too long: smaller, and never without its last digits (6.12.2026: 1,240,800 crops an hour read "1,240,8" on the farming card)
			int room = inner - unitW;
			heroScale = heroScale(font.width(hero), room);
			heroFit = Texts.fit(font, hero, Math.round(room / heroScale));
			heroW = Math.round(font.width(heroFit) * heroScale);
			h += 19;
			if (!caption.isEmpty()) {
				captionFit = Texts.fit(font, caption, inner);
				h += 10;
			}
			h += 4; // a little air under the title's line
		}
		for (Row r : rows) {
			if (r.kind == 1) { // the pills, left to right, a new line when the next does not fit
				r.chipAt = new int[r.chips.size()][];
				int cx = 0, line = 0;
				for (int i = 0; i < r.chips.size(); i++) {
					Chip c = r.chips.get(i);
					int cw = 4 + (c.icon() != null ? 12 : 0) + font.width(c.label()) + (c.value().isEmpty() ? 0 : 4 + font.width(c.value())) + 5;
					if (cx > 0 && cx + cw > inner) {
						cx = 0;
						line++;
					}
					r.chipAt[i] = new int[] {cx, line * (CHIP_H + 3), Math.min(cw, inner)};
					cx += cw + 3;
				}
				r.chipLines = line + 1;
				h += r.h();
				continue;
			}
			if (r.kind >= 2) {
				h += r.h();
				continue;
			}
			r.valueW = r.value.isEmpty() ? 0 : font.width(r.value);
			r.extraW = r.extra.isEmpty() ? 0 : font.width(r.extra);
			int room = inner - r.indent() - (r.valueW > 0 ? r.valueW + 6 : 0) - (r.extraW > 0 ? r.extraW + 6 : 0);
			r.labelFit = Texts.fit(font, r.label, Math.max(12, room));
			h += r.h();
		}
		List<String> lines = new ArrayList<>();
		for (String f : foot) {
			if (!f.contains(" · ")) {
				lines.addAll(Texts.wrap(font, f, inner));
				continue;
			}
			String cur = ""; // "a · b · c": as many parts as fit on a line, then the next line (never in the middle of a part)
			for (String p : f.split(" · ")) {
				String next = cur.isEmpty() ? p : cur + " · " + p;
				if (!cur.isEmpty() && font.width(next) > inner) {
					lines.add(Texts.fit(font, cur, inner));
					cur = p;
				} else cur = next;
			}
			if (!cur.isEmpty()) lines.add(Texts.fit(font, cur, inner));
		}
		footFit = lines.size() > 3 ? List.copyOf(lines.subList(0, 3)) : lines;
		if (!footFit.isEmpty()) h += 5 + footFit.size() * 10;
		height = h + 3;
		return this;
	}

	/** The size of the big number that is {@code width} wide in the text's own size, with {@code room} for it: 2, less when it is too long, 1 at least. */
	static float heroScale(int width, int room) {
		return width * 2 <= room ? 2f : Math.max(1f, room / (float) width);
	}

	public int height() {
		return height;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private static int radius() {
		int c = GlassConfig.get().cornerRadius;
		return c <= 0 ? 0 : Math.min(14, c + 2); // 2.3: square when the corners are set to 0, as on the website; 6.12.2026: a little tighter
	}

	/** Draws the widget with its HUD element (moved and scaled where the player put it in the HUD editor). */
	public void show(GuiGraphicsExtractor g, Font font, int x, int y) {
		if (classic != Theme.classic()) layout(font); // the theme was changed since it was laid out
		if (classic) { // as wide as its longest line: at the right edge of the screen it keeps to that edge
			if (x + width > g.guiWidth() - 24) x += width - plainW;
			HudLayout.begin(g, id, x, y, plainW, height);
			try {
				drawPlain(g, font, x, y);
			} finally {
				HudLayout.end(g);
			}
			return;
		}
		HudLayout.begin(g, id, x, y, width, height);
		try {
			draw(g, font, x, y);
		} finally {
			HudLayout.end(g);
		}
	}

	/** Where the body of a card begins that draws its own under {@link #head}. */
	public static int headHeight() {
		return Theme.classic() ? 15 : HEAD;
	}

	/** The head every card has, for one that draws its own body (a map, a list of dots): its symbol and white title over the scale; Classic: the title bold in its colour. */
	public static void head(GuiGraphicsExtractor g, Font font, Symbols.Glyph symbol, int tint, String title, String trailing, int x, int y, int w) {
		if (Theme.classic()) {
			var t = bold(title);
			g.text(font, t, x + 4, y + 4, 0xFF000000 | Theme.titleColor(tint), true);
			if (!trailing.isEmpty()) g.text(font, trailing, x + 8 + font.width(t), y + 4, Theme.C_LABEL, true);
			return;
		}
		Glass.begin();
		try {
			Symbols.draw(g, symbol, x + PAD, y + 6, 0xFF000000 | Theme.titleColor(tint));
			Glass.scale(g, x + PAD, y + 18.5f, w - 2 * PAD, tint, 1f);
		} finally {
			Glass.end(g);
		}
		g.text(font, title, x + PAD + 13, y + 7, Ui.LABEL, false);
		if (!trailing.isEmpty()) g.text(font, trailing, x + w - PAD - font.width(trailing), y + 7, Ui.SECONDARY, false);
	}

	// ------------------------------------------------------------------------------------------------ Classic (6.12.2026)

	/** A line of Classic: an item, then texts one after the other, each in its colour. */
	private static final class Line {
		ItemStack icon;
		final List<String> texts = new ArrayList<>();
		final List<Integer> colors = new ArrayList<>();
		boolean bold;
		int h = 10;

		Line add(String s, int argb) {
			if (s != null && !s.isEmpty()) {
				texts.add(s);
				colors.add(argb);
			}
			return this;
		}

		int width(Font font) {
			int w = icon == null ? 0 : 10;
			for (int i = 0; i < texts.size(); i++) w += bold && i == 0 ? font.width(bold(texts.get(i))) : font.width(texts.get(i));
			return w;
		}
	}

	private static net.minecraft.network.chat.Component bold(String s) {
		return net.minecraft.network.chat.Component.literal(s).withStyle(net.minecraft.network.chat.Style.EMPTY.withBold(true));
	}

	/** Laid out for Classic (then {@link #lines} are drawn, not the rows). */
	private boolean classic;
	private List<Line> lines = List.of();
	private int plainW;

	/**
	 * Classic's card: the title bold in its colour, then plain lines - "Time left: 43s" - from the left, as wide as they are. No picture of
	 * SkyGlass's own, no bar: the number says it.
	 */
	private Widget plain(Font font) {
		List<Line> out = new ArrayList<>();
		Line head = new Line().add(title, 0xFF000000 | Theme.titleColor(tint));
		head.bold = true;
		if (!trailing.isEmpty()) head.add(" " + trailing, trailingColor == Ui.SECONDARY ? Theme.C_LABEL : trailingColor);
		out.add(head);
		if (!hero.isEmpty()) {
			out.add(new Line().add(hero, heroColor == Ui.LABEL ? Theme.C_VALUE : heroColor).add(unit.isEmpty() ? "" : " " + unit, Theme.C_LABEL));
			if (!caption.isEmpty()) out.add(new Line().add(caption, Theme.C_LABEL));
		}
		for (Row r : rows) {
			if (r.kind == 3) continue; // the numbers say it
			Line l = new Line();
			if (r.kind == 2) l.h = 4;
			else if (r.kind == 1) {
				for (Chip c : r.chips) {
					l.add((l.texts.isEmpty() ? "" : "  ") + c.label(), c.active() ? Theme.C_GOLD : Theme.C_DIM);
					if (!c.value().isEmpty()) l.add(" " + c.value(), c.active() ? Theme.C_VALUE : Theme.C_DIM);
				}
			} else {
				l.icon = r.icon != null ? r.icon : r.pic != null ? r.pic.item() : null;
				boolean says = !r.value.isEmpty() || !r.extra.isEmpty();
				l.add(r.label + (says && !r.label.isEmpty() && !r.label.endsWith(":") ? ": " : ""), r.labelColor != Ui.LABEL && r.labelColor != Ui.FIELD ? r.labelColor : says ? Theme.C_LABEL : 0xFFFFFFFF);
				l.add(r.value, r.valueColor == Ui.LABEL || r.valueColor == 0xFFE4EAF4 ? Theme.C_VALUE : r.valueColor);
				l.add(r.extra.isEmpty() ? "" : (r.value.isEmpty() ? "" : " ") + r.extra, Theme.C_DIM);
			}
			out.add(l);
		}
		for (String f : foot) for (String part : Texts.wrap(font, f, Math.max(width, 150))) out.add(new Line().add(part, Theme.C_LABEL));
		int w = 0, h = 0;
		for (Line l : out) {
			w = Math.max(w, l.width(font));
			h += l.h;
		}
		lines = out;
		plainW = w + 8;
		height = h + 6;
		return this;
	}

	private void drawPlain(GuiGraphicsExtractor g, Font font, int x, int y) {
		Glass.surface(g, x, y, plainW, height, 0, 1f, 0); // on the HUD: nothing, or a flat field
		long now = flashAt > 0 ? System.currentTimeMillis() : 0;
		int ly = y + 4;
		for (Line l : lines) {
			int cx = x + 4;
			if (l.icon != null) {
				g.pose().pushMatrix();
				g.pose().translate(cx - 0.5f, ly - 0.5f);
				g.pose().scale(0.5f, 0.5f);
				g.item(l.icon, 0, 0);
				g.pose().popMatrix();
				cx += 10;
			}
			for (int i = 0; i < l.texts.size(); i++) {
				if (l.bold && i == 0) {
					var t = bold(l.texts.get(0));
					g.text(font, t, cx, ly, now > 0 && now >= flashAt && now - flashAt < FLASH_MS ? 0xFFFFFFFF : l.colors.get(0), true);
					cx += font.width(t);
				} else {
					g.text(font, l.texts.get(i), cx, ly, l.colors.get(i), true);
					cx += font.width(l.texts.get(i));
				}
			}
			ly += l.h;
		}
	}

	// ------------------------------------------------------------------------------------------------ Glassy

	/** Draws the widget at x, y (no HUD element around it). */
	public void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
		boolean was = Letters.begin();
		try {
			if (classic != Theme.classic()) measure(font);
			if (classic) drawPlain(g, font, x, y);
			else drawGlass(g, font, x, y);
		} finally {
			Letters.end(was);
		}
	}

	private void drawGlass(GuiGraphicsExtractor g, Font font, int x, int y) {
		int w = width;
		int head = 0xFF000000 | Theme.titleColor(tint);
		int heroY = y + HEAD + 1, rowsY = hero.isEmpty() ? y + HEAD : heroY + 19 + (captionFit.isEmpty() ? 0 : 10) + 3;
		Glass.begin();
		try {
			GlassKit.pane(g, x, y, w, height, radius());
			long now = flashAt > 0 || anyLit ? System.currentTimeMillis() : 0;
			boolean fx = now > 0 && !dev.skyglass.gui.Fx.none();
			if (fx && flashAt > 0) {
				float f = 1f - Ui.clamp01((now - flashAt) / (float) FLASH_MS);
				if (f > 0.01f && now >= flashAt) Glass.outline(g, x, y, w, height, radius(), Glass.argb(Math.round(235 * f), flashRgb));
			}
			if (picture == null) Symbols.draw(g, symbol, x + PAD, y + 6, head);
			Glass.scale(g, x + PAD, y + 18.5f, w - 2 * PAD, tint, 1f); // the title's line in the card's colour
			int ry = rowsY;
			for (Row r : rows) {
				if (fx && r.litAt > 0 && now >= r.litAt) {
					float lit = 1f - Ui.clamp01((now - r.litAt) / (float) LIT_MS);
					if (lit > 0.01f) Glass.round(g, x + 3, ry - 1, w - 6, r.h(), 4, Glass.argb(Math.round(0x4C * lit), r.labelColor & 0xFFFFFF));
				}
				if (r.kind == 1) {
					int accent = Ui.accent();
					for (int i = 0; i < r.chips.size(); i++) {
						int[] at = r.chipAt[i];
						boolean on = r.chips.get(i).active();
						Glass.round(g, x + PAD + at[0], ry + at[1], at[2], CHIP_H, 4, on ? Ui.argb(0x52, accent) : 0x16FFFFFF, on ? Ui.argb(0x30, accent) : 0x0CFFFFFF);
						Glass.outline(g, x + PAD + at[0], ry + at[1], at[2], CHIP_H, 4, on ? Ui.argb(0xC8, accent) : 0x22FFFFFF);
					}
				} else if (r.kind == 2) {
					float hair = Ui.hair();
					int line = 0x1EFFFFFF, cy = ry + RULE_H / 2;
					Glass.quad(g, x + PAD, cy, line, x + PAD, cy + hair, line, x + w - PAD, cy + hair, line, x + w - PAD, cy, line);
				}
				if (r.kind == 3) { // a column of cells per part, lit from below
					float step = (w - 2f * PAD) / r.parts.length;
					for (int i = 0; i < r.parts.length; i++) {
						boolean last = i == r.parts.length - 1;
						int lit = r.parts[i] <= 0 ? 0 : Math.max(1, Math.round(Ui.clamp01(r.parts[i]) * GRAPH_CELLS));
						int on = 0xFF000000 | (last ? Glass.lighten(r.barColor, 0.5f) : Glass.lerp(0xFF000000 | r.barColor, 0xFF000000, 0.45f * (1f - (i + 1f) / r.parts.length)) & 0xFFFFFF);
						float bx = x + PAD + i * step, bw = Math.max(1f, step - 1f);
						for (int k = 0; k < GRAPH_CELLS; k++) {
							float by = ry + 1 + (GRAPH_CELLS - 1 - k) * 3.5f;
							int c = k < lit ? on : 0x14FFFFFF;
							Glass.quad(g, bx, by, c, bx, by + 2.5f, c, bx + bw, by + 2.5f, c, bx + bw, by, c);
						}
					}
				}
				if (r.frac >= 0) { // a row of small cells under the line
					int bx = x + PAD + r.indent();
					Glass.meter(g, bx, ry + 10, x + w - PAD - bx, 2.5f, r.frac, r.barColor, 1f);
				}
				ry += r.h();
			}
			if (!footFit.isEmpty()) {
				float hair = Ui.hair();
				int line = 0x1CFFFFFF;
				Glass.quad(g, x + PAD, ry + 1, line, x + PAD, ry + 1 + hair, line, x + w - PAD, ry + 1 + hair, line, x + w - PAD, ry + 1, line);
			}
		} finally {
			Glass.end(g);
		}
		int ry = rowsY;
		if (picture != null) picture.draw(g, x + PAD - 1, y + 5, 11);
		for (Row r : rows) { // the item pictures after the glass, before the text
			if (r.pic != null) r.pic.draw(g, r.big() ? x + PAD - 1 : x + PAD, r.big() ? ry : ry - 1, r.big() ? 12 : 10);
			else if (r.kind == 1) {
				for (int i = 0; i < r.chips.size(); i++) {
					ItemStack ic = r.chips.get(i).icon();
					if (ic == null) continue;
					int[] at = r.chipAt[i];
					g.pose().pushMatrix();
					g.pose().translate(x + PAD + at[0] + 4, ry + at[1] + 2);
					g.pose().scale(0.625f, 0.625f);
					g.item(ic, 0, 0);
					g.pose().popMatrix();
				}
			} else if (r.icon != null && r.big) {
				g.pose().pushMatrix();
				g.pose().translate(x + PAD - 1, ry);
				g.pose().scale(0.75f, 0.75f);
				g.item(r.icon, 0, 0);
				g.pose().popMatrix();
			} else if (r.icon != null) {
				g.pose().pushMatrix();
				g.pose().translate(x + PAD - 1, ry - 1);
				g.pose().scale(0.5f, 0.5f);
				g.item(r.icon, 0, 0);
				g.pose().popMatrix();
			}
			ry += r.h();
		}
		g.text(font, titleFit, x + PAD + 13, y + 7, Ui.LABEL, false); // the colour is in its picture and the line under it
		if (trailingW > 0) g.text(font, trailing, x + w - PAD - trailingW, y + 7, trailingColor, false);
		if (!heroFit.isEmpty()) {
			g.pose().pushMatrix();
			g.pose().translate(x + PAD, heroY + 7 * (2 - heroScale)); // a smaller one stands on the same line
			g.pose().scale(heroScale, heroScale);
			g.text(font, heroFit, 0, 0, heroColor, false);
			g.pose().popMatrix();
			if (!unit.isEmpty()) g.text(font, unit, x + PAD + heroW + 3, heroY + 8, Ui.SECONDARY, false);
			if (!captionFit.isEmpty()) g.text(font, captionFit, x + PAD, heroY + 19, Ui.SECONDARY, false);
		}
		ry = rowsY;
		for (Row r : rows) {
			if (r.kind == 1) {
				for (int i = 0; i < r.chips.size(); i++) {
					Chip c = r.chips.get(i);
					int[] at = r.chipAt[i];
					int tx = x + PAD + at[0] + 4 + (c.icon() != null ? 12 : 0), ty = ry + at[1] + 3;
					g.text(font, c.label(), tx, ty, c.active() ? Ui.LABEL : 0xFFD6D9E0, false);
					if (!c.value().isEmpty()) g.text(font, c.value(), tx + font.width(c.label()) + 4, ty, Ui.SECONDARY, false);
				}
				ry += r.h();
				continue;
			}
			if (r.kind >= 2) {
				ry += r.h();
				continue;
			}
			int ty = r.big() ? ry + 2 : ry;
			int lx = x + PAD + r.indent();
			g.text(font, r.labelFit, lx, ty, r.labelColor, false);
			int vx = x + w - PAD - r.valueW;
			if (r.valueW > 0) g.text(font, r.value, vx, ty, r.valueColor, false);
			if (r.extraW > 0) g.text(font, r.extra, vx - (r.valueW > 0 ? 6 : 0) - r.extraW, ty, Ui.SECONDARY, false);
			ry += r.h();
		}
		for (int i = 0; i < footFit.size(); i++) g.text(font, footFit.get(i), x + PAD, ry + 5 + i * 10, Ui.SECONDARY, false);
	}
}
