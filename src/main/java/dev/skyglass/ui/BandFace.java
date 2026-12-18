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

/** Both themes use the same measured columns, with their own fonts and panel finish. */
final class BandFace {
	private static final int ROW = 12, PICTURE_ROW = 13, BAR_ROW = 18, RULE = 5, GRAPH = 19, GRAPH_CELLS = 4, FOOT = 10, PAD = Bands.PAD;
	private static final long LIT_MS = 4000, FLASH_MS = Widget.FLASH_MS;

	private record Ink(String s, float x, float y, float scale, int argb) {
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
		column = pictured ? 15 : 0; // the names stand in one column, whatever their lines begin with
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
		int titleWidth = Math.min(font.width(card.title), inner * 2 / 3);
		String trailing = Texts.fit(font, card.trailing, Math.max(0, inner - titleWidth - 6));
		int tw = font.width(trailing);
		word(Texts.fit(font, card.title, inner - (tw > 0 ? tw + 6 : 0)), PAD, 6, 1f, Bands.col(Bands.bandName(card.tint), 1f));
		word(trailing, w - PAD - tw, 6, 1f, card.trailingColor == Ui.SECONDARY ? 0xFF000000 | Bands.NOTE : card.trailingColor);
	}

	private int hero(Font font, int y) {
		int unitW = card.unit.isEmpty() ? 0 : font.width(card.unit) + 4, room = inner - unitW;
		// too long: smaller, and never without its last digits
		float sc = Widget.heroScale(font.width(card.hero), room);
		String s = Texts.fit(font, card.hero, Math.round(room / sc));
		word(s, PAD, y + 7 * (2 - sc), sc, card.heroColor);
		if (unitW > 0) word(card.unit, PAD + font.width(s) * sc + 4, y + 7, 1f, 0xFF000000 | Bands.DIM);
		y += 18;
		if (!card.caption.isEmpty()) {
			word(Texts.fit(font, card.caption, inner), PAD, y, 1f, Ui.SECONDARY);
			y += 10;
		}
		return y + 1;
	}

	private int band(Font font, Widget.Row r, int y) {
		int hue = Bands.bandName(r.barColor);
		float sc = dev.skyglass.gui.Theme.plain() ? 1f : Bands.BAND_TEXT;
		String note = Texts.fit(font, r.value, (int) (inner / (2 * sc)));
		float nw = font.width(note) * sc;
		String label = Texts.fit(font, r.label.toUpperCase(Locale.ROOT), (int) ((inner - (nw > 0 ? nw + 6 : 0)) / sc));
		word(label, PAD, y + 3, sc, Bands.col(hue, 1f));
		float start = PAD + font.width(label) * sc + 6;
		float end = w - PAD - (nw > 0 ? nw + 6 : 0);
		shapes.add(g -> Bands.rule(g, start, y + 6, end - start, hue, 1f));
		word(note, w - PAD - nw, y + 3, sc, r.valueColor == Ui.LABEL ? 0xFF000000 | Bands.NOTE : r.valueColor);
		return y + Bands.BAND + Bands.AIR;
	}

	private int line(Font font, Widget.Row r, int category, int y) {
		boolean bar = r.frac >= 0, picture = r.pictured();
		int down = bar && picture ? 1 : 0; // beside pictures a little more air over a line with a bar, so that all lines are equally far apart
		int h = bar ? BAR_ROW + down : picture ? PICTURE_ROW : ROW, ty = picture && !bar ? y + 3 : y + 1 + down, tx = PAD + (picture ? column : 0), room = w - PAD - tx;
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
		if (r.pic != null && dev.skyglass.gui.Theme.plain() && r.pic.item() != null)
			pictures.add(new Picture(r.pic.item(), null, PAD - 0.5f, y + 0.5f, 12));
		else if (r.pic != null) pictures.add(new Picture(null, r.pic, bar ? PAD + 0.5f : PAD - 0.5f, bar ? y + 1 : y + 0.5f, bar ? 10 : 12));
		else if (r.icon != null) pictures.add(new Picture(r.icon, null, PAD - 0.5f, y + 0.5f, 12));

		String value = Texts.fit(font, r.value, r.label.isEmpty() ? room : room * 2 / 3);
		int vw = font.width(value), vx = w - PAD - vw;
		int available = room - (vw == 0 ? 0 : vw + 7);
		float sc = dev.skyglass.gui.Theme.plain() ? 1f : 0.84f;
		int noteWidth = r.extra.isEmpty() ? 0 : 6 + (int) Math.ceil(font.width(r.extra) * sc);
		// Keep item, quantity and proceeds together where a small reduction in label size suffices.
		int lw = font.width(r.label);
		float labelScale = picture && sc < 1f && lw > 0 && available - noteWidth >= lw * 0.86f
				? Math.min(1f, (available - noteWidth) / (float) lw) : 1f;
		String label = Texts.fit(font, r.label, (int) (available / labelScale));
		boolean below = noteWidth > 0 && Math.round(font.width(label) * labelScale) + noteWidth > available;
		word(label, tx, ty + (1f - labelScale) * 4, labelScale, r.labelColor == Ui.FIELD || r.labelColor == Widget.QUIET ? 0xFFC6D1DF : r.labelColor);
		word(value, vx, ty, 1f, r.valueColor == Ui.LABEL && r.signRgb >= 0 ? Bands.col(Bands.bandName(sign), 1f) : r.valueColor);
		if (!r.extra.isEmpty()) {
			String extra = Texts.fit(font, r.extra, (int) (room / sc));
			int edge = below ? w - PAD : tx + available;
			int color = r.extra.startsWith("+") ? 0x8CD5BA : r.extra.startsWith("-") ? 0xFFA49E : Bands.DIM;
			word(extra, edge - font.width(extra) * sc, ty + (below ? 10 : 0), sc, r.extraColor == Ui.SECONDARY ? Bands.col(color, 1f) : r.extraColor);
		}
		int more = below ? 10 : 0;
		if (bar) shapes.add(g -> Bands.meter(g, tx, y + 12 + down + more, room, r.frac, r.barColor == 0 ? Glass.progress(r.frac) : r.barColor, 1f));
		return y + h + more;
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
				if (i.scale() == 1f) g.text(font, i.s(), Math.round(i.x()), Math.round(i.y()), i.argb(), dev.skyglass.gui.Theme.textShadow());
				else Glass.textScaled(g, font, i.s(), i.x(), i.y(), i.scale(), i.argb());
			}
		} finally {
			g.pose().popMatrix();
		}
	}
}
