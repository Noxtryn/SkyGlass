package dev.skyglass.ui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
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
	private static final int PAD = 8, ROW = 11, BAR_ROW = 15, BIG_ROW = 15, CHIP_H = 14, RULE_H = 7;

	/** A pill of a {@link #chips} row (2.2): a picture, a word, a value; the chosen one in the accent colour. */
	public record Chip(ItemStack icon, String label, String value, boolean active) {
	}

	/** One line of a widget. {@code frac} below 0: no bar. */
	private static final class Row {
		final ItemStack icon;
		final String label, value, extra;
		final int labelColor, barColor;
		final float frac;
		/** The value's colour (1.59.35: a grey "+ 4 others"). */
		int valueColor = Ui.LABEL;
		String labelFit = "";
		int valueW, extraW;
		/** 0 a line, 1 a row of chips, 2 a fine line across. */
		int kind;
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
			return frac >= 0 ? BAR_ROW : big && icon != null ? BIG_ROW : ROW;
		}
	}

	public final String id;
	public final Symbols.Glyph symbol;
	public final int tint;
	public final String title;
	public final int width;
	private String trailing = "", hero = "", unit = "", caption = "";
	private int trailingColor = Ui.SECONDARY, heroColor = Ui.LABEL;
	private final List<Row> rows = new ArrayList<>();
	private final List<String> foot = new ArrayList<>();
	private List<String> footFit = List.of();
	private String titleFit = "", heroFit = "", captionFit = "";
	private int trailingW, heroW, height;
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
		return row(null, label, Ui.LABEL, value, "");
	}

	public Widget row(String label, String value, String extra) {
		return row(null, label, Ui.LABEL, value, extra);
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
		return bar(null, label, Ui.LABEL, value, "", frac, 0);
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

	/** A grey line at the foot (long ones wrap). */
	public Widget foot(String line) {
		if (line != null && !line.isEmpty()) foot.add(line);
		return this;
	}

	public boolean isEmpty() {
		return rows.isEmpty() && hero.isEmpty() && foot.isEmpty();
	}

	/** Measures and cuts every text to the room it has (call once after building, not every frame). */
	public Widget layout(Font font) {
		int inner = width - 2 * PAD;
		anyLit = false;
		for (Row r : rows) anyLit |= r.litAt > 0;
		trailingW = trailing.isEmpty() ? 0 : font.width(trailing);
		titleFit = Texts.fit(font, title, inner - 13 - (trailingW > 0 ? trailingW + 6 : 0));
		int h = 21;
		if (!hero.isEmpty()) {
			int unitW = unit.isEmpty() ? 0 : font.width(unit) + 3;
			heroFit = hero;
			while (font.width(heroFit) * 2 > inner - unitW && heroFit.length() > 1) heroFit = heroFit.substring(0, heroFit.length() - 1);
			heroW = font.width(heroFit) * 2;
			h += 19;
			if (!caption.isEmpty()) {
				captionFit = Texts.fit(font, caption, inner);
				h += 10;
			}
			h += 3;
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
			if (r.kind == 2) {
				h += r.h();
				continue;
			}
			r.valueW = r.value.isEmpty() ? 0 : font.width(r.value);
			r.extraW = r.extra.isEmpty() ? 0 : font.width(r.extra);
			int room = inner - (r.icon != null ? r.big ? 15 : 11 : 0) - (r.valueW > 0 ? r.valueW + 6 : 0) - (r.extraW > 0 ? r.extraW + 6 : 0);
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

	public int height() {
		return height;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private static int radius() {
		int c = GlassConfig.get().cornerRadius;
		return c <= 0 ? 0 : Math.min(16, c + 4); // 2.3: square when the corners are set to 0, as on the website
	}

	/** Draws the widget with its HUD element (moved and scaled where the player put it in the HUD editor). */
	public void show(GuiGraphicsExtractor g, Font font, int x, int y) {
		HudLayout.begin(g, id, x, y, width, height);
		try {
			draw(g, font, x, y);
		} finally {
			HudLayout.end(g);
		}
	}

	/** Draws the widget at x, y (no HUD element around it). */
	public void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
		int w = width;
		int head = 0xFF000000 | Theme.titleColor(tint);
		int heroY = y + 20, rowsY = heroY + (hero.isEmpty() ? 0 : 19 + (captionFit.isEmpty() ? 0 : 10) + 3);
		Glass.begin();
		try {
			GlassKit.pane(g, x, y, w, height, radius());
			long now = flashAt > 0 || anyLit ? System.currentTimeMillis() : 0;
			boolean fx = now > 0 && !dev.skyglass.gui.Fx.none();
			if (fx && flashAt > 0) {
				float f = 1f - Ui.clamp01((now - flashAt) / (float) FLASH_MS);
				if (f > 0.01f && now >= flashAt) Glass.outline(g, x, y, w, height, radius(), Glass.argb(Math.round(235 * f), flashRgb));
			}
			Symbols.draw(g, symbol, x + PAD, y + 6, head);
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
						Glass.round(g, x + PAD + at[0], ry + at[1], at[2], CHIP_H, CHIP_H / 2, on ? Ui.argb(0x52, accent) : 0x16FFFFFF, on ? Ui.argb(0x30, accent) : 0x0CFFFFFF);
						Glass.outline(g, x + PAD + at[0], ry + at[1], at[2], CHIP_H, CHIP_H / 2, on ? Ui.argb(0xC8, accent) : 0x22FFFFFF);
					}
				} else if (r.kind == 2) {
					float hair = Ui.hair();
					int line = 0x1EFFFFFF, cy = ry + RULE_H / 2;
					Glass.quad(g, x + PAD, cy, line, x + PAD, cy + hair, line, x + w - PAD, cy + hair, line, x + w - PAD, cy, line);
				}
				if (r.frac >= 0) { // a thin track and its fill under the line
					int bx = x + PAD + (r.icon != null ? 11 : 0), bw = x + w - PAD - bx;
					Glass.round(g, bx, ry + 10, bw, 2, 1, 0x26FFFFFF);
					int fw = Math.round(bw * r.frac);
					if (fw > 0) Glass.round(g, bx, ry + 10, Math.max(2, fw), 2, 1, Ui.argb(0xE6, r.barColor));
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
		for (Row r : rows) { // the item pictures after the glass, before the text
			if (r.kind == 1) {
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
		g.text(font, titleFit, x + PAD + 13, y + 7, head, false);
		if (trailingW > 0) g.text(font, trailing, x + w - PAD - trailingW, y + 7, trailingColor, false);
		if (!heroFit.isEmpty()) {
			g.pose().pushMatrix();
			g.pose().translate(x + PAD, heroY);
			g.pose().scale(2f, 2f);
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
			if (r.kind == 2) {
				ry += r.h();
				continue;
			}
			int ty = r.big && r.icon != null ? ry + 2 : ry;
			int lx = x + PAD + (r.icon != null ? r.big ? 15 : 11 : 0);
			g.text(font, r.labelFit, lx, ty, r.labelColor, false);
			int vx = x + w - PAD - r.valueW;
			if (r.valueW > 0) g.text(font, r.value, vx, ty, r.valueColor, false);
			if (r.extraW > 0) g.text(font, r.extra, vx - (r.valueW > 0 ? 6 : 0) - r.extraW, ty, Ui.SECONDARY, false);
			ry += r.h();
		}
		for (int i = 0; i < footFit.size(); i++) g.text(font, footFit.get(i), x + PAD, ry + 5 + i * 10, Ui.SECONDARY, false);
	}
}
