package dev.skyglass.ui;

import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * A card as Glassy draws it, in the look of the scoreboard (7.12.2026, asked for): its head in its colour, a band over every category, every
 * line with its symbol or picture and all names in one column ({@link Bands}, {@link Signs}). Classic has it beside its menus, flat.
 * <p>
 * It is laid out when the card is built; a frame only draws it: all shapes as one element, all symbols as another, then the pictures and the
 * words. Everything is measured from the card's own corner.
 */
final class BandFace {
	private static final int ROW = 11, PICTURE_ROW = 13, BAR_ROW = 17, RULE = 5, GRAPH = 19, GRAPH_CELLS = 4, FOOT = 10, PAD = Bands.PAD;
	private static final long LIT_MS = 4000, FLASH_MS = Widget.FLASH_MS;

	private record Ink(String s, float x, float y, float scale, int argb) {
	}

	private record Mark(int sign, float x, float y, float size, int rgb) {
	}

	private record Picture(ItemStack item, Widget.Pic pic, float x, float y, float size) {
	}

	/** A line on which something came in: it glows for a few seconds. */
	private record Lit(long at, int rgb, int y, int h) {
	}

	private interface Shape {
		void draw(GuiGraphicsExtractor g);
	}

	private final Widget card;
	private final int w, inner, column;
	private final List<Shape> shapes = new ArrayList<>();
	private final List<Mark> marks = new ArrayList<>();
	private final List<Picture> pictures = new ArrayList<>();
	private final List<Ink> words = new ArrayList<>();
	private final List<Lit> lit = new ArrayList<>();
	final int height;

	BandFace(Widget card, Font font) {
		this.card = card;
		w = card.width;
		inner = w - 2 * PAD;
		boolean pictured = false;
		for (Widget.Row r : card.rows) pictured |= r.pictured();
		column = pictured ? 15 : Bands.SIGN; // the names stand in one column, whatever their lines begin with
		head(font);
		int y = Bands.HEAD + 1 + Bands.GAP;
		if (!card.hero.isEmpty()) y = hero(font, y);
		int category = card.tint;
		boolean first = card.hero.isEmpty();
		for (Widget.Row r : card.rows) {
			switch (r.kind) {
				case Widget.BAND -> {
					category = r.barColor;
					y = band(font, r, first ? y : y + Bands.GAP);
				}
				case Widget.RULE -> {
					int at = y + 2, c = Glass.argb(0x40, category);
					shapes.add(g -> Bands.hairline(g, PAD, at, inner, c, 1f));
					y += RULE;
				}
				case Widget.GRAPH -> {
					int at = y + 1;
					shapes.add(g -> graph(g, r, at));
					y += GRAPH;
				}
				default -> y = line(font, r, category, y);
			}
			first = false;
		}
		height = foot(font, y) + 5;
	}

	// ------------------------------------------------------------------------------------------------ laying out

	private void word(String s, float x, float y, float scale, int argb) {
		if (!s.isEmpty()) words.add(new Ink(s, x, y, scale, argb));
	}

	private void head(Font font) {
		shapes.add(g -> Bands.head(g, 0, 0, w, Widget.radius(), card.tint, 1f));
		if (card.picture != null) pictures.add(new Picture(null, card.picture, PAD - 1, 4.5f, 11));
		else marks.add(new Mark(card.sign, PAD - 0.5f, 5.5f, 9, 0xFFFFFF));
		int tw = card.trailing.isEmpty() ? 0 : font.width(card.trailing);
		word(Texts.fit(font, card.title, inner - 12 - (tw > 0 ? tw + 6 : 0)), PAD + 12, 6, 1f, 0xFFFFFFFF);
		word(card.trailing, w - PAD - tw, 6, 1f, card.trailingColor == Ui.SECONDARY ? 0xFF000000 | Bands.NOTE : card.trailingColor);
	}

	/** The big number - with a symbol before it when that says what it is, else with its unit after it - and a grey line under it. */
	private int hero(Font font, int y) {
		boolean signed = card.heroSign >= 0;
		int left = signed ? 18 : 0, unitW = signed || card.unit.isEmpty() ? 0 : font.width(card.unit) + 4, room = inner - left - unitW;
		// too long: smaller, and never without its last digits
		float sc = Widget.heroScale(font.width(card.hero), room);
		String s = Texts.fit(font, card.hero, Math.round(room / sc));
		if (signed) marks.add(new Mark(card.heroSign, PAD, y + 1, 14, card.heroColor & 0xFFFFFF));
		word(s, PAD + left, y + 7 * (2 - sc), sc, card.heroColor);
		if (unitW > 0) word(card.unit, PAD + font.width(s) * sc + 4, y + 7, 1f, 0xFF000000 | Bands.DIM);
		y += 18;
		if (!card.caption.isEmpty()) {
			word(Texts.fit(font, card.caption, inner), PAD, y, 1f, Ui.SECONDARY);
			y += 10;
		}
		return y + 1;
	}

	private int band(Font font, Widget.Row r, int y) {
		int rgb = r.barColor;
		shapes.add(g -> Bands.band(g, 1, y, w - 2, rgb, 1f));
		marks.add(new Mark(r.sign, PAD + (column - Bands.SIGN) / 2f - 0.5f, y + 2.5f, 8, Bands.bandSign(rgb)));
		float nw = r.value.isEmpty() ? 0 : font.width(r.value) * Bands.BAND_TEXT;
		word(Texts.fit(font, r.label.toUpperCase(Locale.ROOT), Math.round((inner - column - (nw > 0 ? nw + 6 : 0)) / Bands.BAND_TEXT)), PAD + column, y + 3.2f, Bands.BAND_TEXT,
				0xFF000000 | Bands.bandName(rgb));
		word(r.value, w - PAD - nw, y + 3.2f, Bands.BAND_TEXT, r.valueColor == Ui.LABEL ? 0xFF000000 | Bands.NOTE : r.valueColor);
		return y + Bands.BAND + Bands.AIR;
	}

	private int line(Font font, Widget.Row r, int category, int y) {
		boolean bar = r.frac >= 0, picture = r.pictured();
		int down = bar && picture ? 1 : 0; // beside pictures a little more air over a line with a bar, so that all lines are equally far apart
		int h = bar ? BAR_ROW + down : picture ? PICTURE_ROW : ROW, ty = picture && !bar ? y + 3 : y + 1 + down, tx = PAD + column, room = inner - column;
		// its symbol has the colour of its value, else of its name, else of its category
		int sign = r.signRgb >= 0 ? r.signRgb : r.labelColor == Ui.SECONDARY ? Ui.SECONDARY & 0xFFFFFF
				: !Bands.pale(r.valueColor) ? r.valueColor & 0xFFFFFF : !Bands.pale(r.labelColor) ? r.labelColor & 0xFFFFFF : category;
		if (r.share > 0 || r.shareRgb >= 0) {
			boolean filled = r.shareRgb >= 0;
			int c = filled ? r.shareRgb : r.labelColor & 0xFFFFFF;
			float sw = (w - 2) * Math.min(1f, r.share);
			shapes.add(g -> {
				if (filled) Bands.box(g, 1, y, w - 2, h - 1, 0x0CFFFFFF, 0x0CFFFFFF);
				Bands.box(g, 1, y, sw, filled ? h - 1 : h, Glass.argb(filled ? 0x66 : 0x2E, c), Glass.argb(filled ? 0x3C : 0x12, c));
			});
		}
		if (r.litAt > 0) lit.add(new Lit(r.litAt, Bands.pale(r.labelColor) ? sign : r.labelColor & 0xFFFFFF, y, h));
		if (r.pic != null) pictures.add(new Picture(null, r.pic, bar ? PAD + 0.5f : PAD - 0.5f, bar ? y + 1 : y + 0.5f, bar ? 10 : 12));
		else if (r.icon != null) pictures.add(new Picture(r.icon, null, PAD - 0.5f, y + 0.5f, 12));
		else marks.add(new Mark(r.sign, PAD + (column - Bands.SIGN) / 2f, ty, 8, sign));

		int lw = font.width(r.label), vw = r.value.isEmpty() ? 0 : font.width(r.value), ew = r.extra.isEmpty() ? 0 : font.width(r.extra), need = lw + (vw > 0 ? vw + 6 : 0) + (ew > 0 ? ew + 6 : 0);
		float sc = need <= room ? 1f : Math.max(0.82f, room / (float) need), wy = ty + (1f - sc) * 4; // a little smaller before anything is cut off
		String label = need * sc <= room + 0.5f ? r.label : Texts.fit(font, r.label, Math.max(12, Math.round(room / sc) - (need - lw)));
		word(label, tx, wy, sc, r.labelColor == Ui.FIELD || r.labelColor == Widget.QUIET ? 0xFF000000 | Bands.nameColor(sign) : r.labelColor);
		float vx = w - PAD - vw * sc;
		word(r.value, vx, wy, sc, r.valueColor);
		word(r.extra, vx - (vw > 0 ? 6 * sc : 0) - ew * sc, wy, sc, r.extraColor == Ui.SECONDARY ? 0xFF000000 | (r.shareRgb >= 0 ? 0xC2CAD8 : Bands.DIM) : r.extraColor); // lighter on a filled line
		if (bar) shapes.add(g -> Glass.meter(g, tx, y + 11 + down, room, 3f, r.frac, r.barColor, 1f));
		return y + h;
	}

	/** A column of cells per part, lit from below, the last one the newest and the brightest. */
	private void graph(GuiGraphicsExtractor g, Widget.Row r, float y) {
		float step = inner / (float) r.parts.length;
		for (int i = 0; i < r.parts.length; i++) {
			boolean last = i == r.parts.length - 1;
			int on = r.parts[i] <= 0 ? 0 : Math.max(1, Math.round(Ui.clamp01(r.parts[i]) * GRAPH_CELLS));
			int c = 0xFF000000 | (last ? Glass.lighten(r.barColor, 0.5f) : Glass.lerp(0xFF000000 | r.barColor, 0xFF000000, 0.45f * (1f - (i + 1f) / r.parts.length)) & 0xFFFFFF);
			for (int k = 0; k < GRAPH_CELLS; k++) Bands.box(g, PAD + i * step, y + (GRAPH_CELLS - 1 - k) * 3.5f, Math.max(1f, step - 1f), 2.5f, k < on ? c : 0x14FFFFFF, k < on ? c : 0x14FFFFFF);
		}
	}

	/** The grey lines at the foot: "a · b · c" with as many parts on a line as fit, three lines at most. */
	private int foot(Font font, int y) {
		List<String> lines = Widget.footLines(font, card.foot, inner);
		if (lines.isEmpty()) return y;
		int at = y + 2;
		shapes.add(g -> Bands.hairline(g, PAD, at, inner, 0x1CFFFFFF, 1f));
		y += 5;
		for (String s : lines) {
			word(s, PAD, y, 1f, Ui.SECONDARY);
			y += FOOT;
		}
		return y;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
		long now = card.flashAt > 0 || !lit.isEmpty() ? System.currentTimeMillis() : 0;
		boolean fx = now > 0 && !Fx.none();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, 0, 0, w, height, Widget.radius());
				for (Lit l : lit) {
					float f = fx && now >= l.at() ? 1f - Ui.clamp01((now - l.at()) / (float) LIT_MS) : 0f;
					if (f > 0.01f) Bands.box(g, 1, l.y(), w - 2, l.h(), Glass.argb(Math.round(0x66 * f), l.rgb()), Glass.argb(Math.round(0x18 * f), l.rgb()));
				}
				for (Shape s : shapes) s.draw(g);
				float f = fx && card.flashAt > 0 && now >= card.flashAt ? 1f - Ui.clamp01((now - card.flashAt) / (float) FLASH_MS) : 0f;
				if (f > 0.01f) Glass.outline(g, 0, 0, w, height, Widget.radius(), Glass.argb(Math.round(235 * f), card.flashRgb));
			} finally {
				Glass.end(g);
			}
			Signs.begin();
			for (Mark m : marks) Signs.draw(m.sign(), m.x(), m.y(), m.size(), 0xFF000000 | m.rgb());
			Signs.end(g);
			for (Picture p : pictures) {
				if (p.pic() != null) p.pic().draw(g, p.x(), p.y(), p.size());
				else {
					g.pose().pushMatrix();
					g.pose().translate(p.x(), p.y());
					g.pose().scale(p.size() / 16f, p.size() / 16f);
					g.item(p.item(), 0, 0);
					g.pose().popMatrix();
				}
			}
			for (Ink i : words) {
				if (i.scale() == 1f) g.text(font, i.s(), Math.round(i.x()), Math.round(i.y()), i.argb(), false);
				else Glass.textScaled(g, font, i.s(), i.x(), i.y(), i.scale(), i.argb());
			}
		} finally {
			g.pose().popMatrix();
		}
	}
}
