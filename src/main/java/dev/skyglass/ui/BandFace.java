package dev.skyglass.ui;

import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Both themes use the same measured columns, with their own fonts and panel finish. */
final class BandFace {
	private static final int ROW = 12, PICTURE_ROW = 13, BAR_ROW = 18, RULE = 5, GRAPH = 19, GRAPH_CELLS = 4, CURVE = 16, FOOT = 10, PAD = Bands.PAD;
	private static final long LIT_MS = 4000, FLASH_MS = Widget.FLASH_MS;

	private record Ink(String s, float x, float y, float scale, int argb, Roll roll) {
	}

	private record Picture(ItemStack item, Widget.Pic pic, float x, float y, float size) {
	}

	/** A line on which something came in: it glows for a few seconds. */
	private record Lit(long at, int rgb, int y, int h) {
	}

	private interface Shape {
		void draw(GuiGraphicsExtractor g);
	}

	private record Panel(int top, int height, int tint) {}
	private record Mark(int sign, int x, int y, int tint) {}
	private final List<Panel> panels = new ArrayList<>();
	private final List<Mark> marks = new ArrayList<>();
	private final Widget card;
	private final int w, inner, column, itemValueWidth;
	private final List<Shape> shapes = new ArrayList<>();
	private final List<Picture> pictures = new ArrayList<>();
	private final List<Ink> words = new ArrayList<>();
	private final List<Lit> lit = new ArrayList<>();
	private final List<Spring> springs = new ArrayList<>();
	private final java.util.Set<String> names = new java.util.HashSet<>();
	private final Live live;
	private final long born = System.currentTimeMillis();
	final int height;

	BandFace(Widget card, Font font) {
		this.card = card;
		live = Live.of(card.id);
		w = card.width;
		inner = w - 2 * PAD;
		boolean pictured = false;
		int widest = 0;
		for (Widget.Row r : card.rows) {
			pictured |= r.pictured();
			if (r.pictured() && r.share > 0) widest = Math.max(widest, font.width(r.value));
		}
		itemValueWidth = dev.skyglass.gui.Theme.classic() ? 0 : Math.min(widest, inner / 3);
		column = pictured ? 15 : 0; // the names stand in one column, whatever their lines begin with
		head(font);
		int y = Bands.HEAD + 1 + Bands.GAP;
		if (!card.hero.isEmpty()) y = hero(font, y);
		int category = card.tint, panelTop = 0;
		boolean first = card.hero.isEmpty();
		for (Widget.Row r : card.rows) {
			switch (r.kind) {
				case Widget.BAND -> {
					if (!Theme.classic() && !first) {
						panels.add(new Panel(panelTop, y + 4 - panelTop, category));
						panelTop = y + 8;
						y = panelTop + 1;
					}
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
				case Widget.CURVE -> {
					int at = y + 2;
					shapes.add(g -> curve(g, r, at));
					y += CURVE + 5;
				}
				default -> y = line(font, r, category, y);
			}
			first = false;
		}
		height = foot(font, y) + 5;
		panels.add(new Panel(panelTop, height - panelTop, category));
	}

	// ------------------------------------------------------------------------------------------------ laying out

	private void word(String s, float x, float y, float scale, int argb) {
		if (!s.isEmpty()) words.add(new Ink(s, x, y, scale, argb, null));
	}

	/** A value: its digits roll when it changes. */
	private void number(String line, String s, float x, float y, float scale, int argb) {
		if (!s.isEmpty()) words.add(new Ink(s, x, y, scale, argb, live.roll(line, s, born)));
	}

	/** A length that glides to its new value. */
	private Spring glide(String line, float v) {
		Spring s = live.spring(line, Math.max(0f, v), born);
		springs.add(s);
		return s;
	}

	/** The name a line is known by; two that are called the same are told apart by their order. */
	private String known(String label) {
		String k = label;
		for (int i = 2; !names.add(k); i++) k = label + '#' + i;
		return k;
	}

	private void head(Font font) {
		shapes.add(g -> Bands.head(g, 0, 0, w, Widget.radius(), card.tint, 1f));
		boolean icon = !Theme.classic() && (card.sign >= 0 || card.picture != null) && inner >= 70;
		int offset = icon ? 16 : 0;
		if (icon) {
			if (card.picture != null) pictures.add(new Picture(null, card.picture, PAD, 4, 12));
			else marks.add(new Mark(card.sign, PAD, 4, card.tint));
		}
		float sc = Theme.classic() ? 1f : 0.86f;
		int room = inner - offset, titleWidth = Math.min(font.width(card.title), room * 2 / 3);
		String trailing = Texts.fit(font, card.trailing, Math.max(0, (int) ((room - titleWidth - 10) / sc)));
		int tw = Math.round(font.width(trailing) * sc);
		word(Texts.fit(font, card.title, room - (tw > 0 ? tw + 10 : 0)), PAD + offset, 6, 1f, Bands.col(Bands.bandName(card.tint), 1f));
		if (!Theme.classic() && tw > 0) shapes.add(g -> Glass.round(g, w - PAD - tw - 4, 4, tw + 8, 12, 6, 0x30111A28));
		number("@tail", trailing, w - PAD - tw, 6, sc, card.trailingColor == Ui.SECONDARY ? 0xFF000000 | Bands.NOTE : card.trailingColor);
	}

	private int hero(Font font, int y) {
		int unitW = card.unit.isEmpty() ? 0 : font.width(card.unit) + 4, room = inner - unitW;
		// too long: smaller, and never without its last digits
		float sc = Widget.heroScale(font.width(card.hero), room);
		String s = Texts.fit(font, card.hero, Math.round(room / sc));
		number("@hero", s, PAD, y + 7 * (2 - sc), sc, card.heroColor);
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
		int inset = !Theme.classic() && r.sign >= 0 ? 14 : 0;
		if (inset > 0) marks.add(new Mark(r.sign, PAD, y, r.barColor));
		String label = Texts.fit(font, Theme.classic() ? r.label.toUpperCase(Locale.ROOT) : r.label, (int) ((inner - inset - (nw > 0 ? nw + 6 : 0)) / sc));
		word(label, PAD + inset, y + 3, sc, Bands.col(hue, 1f));
		float start = PAD + font.width(label) * sc + 6;
		float end = w - PAD - (nw > 0 ? nw + 6 : 0);
		shapes.add(g -> {
			Bands.rule(g, start, y + 6, end - start, hue, 1f);
		});
		word(note, w - PAD - nw, y + 3, sc, r.valueColor == Ui.LABEL ? 0xFF000000 | Bands.NOTE : ink(r.valueColor));
		return y + Bands.BAND + Bands.AIR;
	}

	private static int ink(int color) {
		if (dev.skyglass.gui.Theme.classic() || Bands.pale(color)) return color;
		return Glass.lerp(color, 0xFFFFFFFF, 0.4f);
	}

	private int line(Font font, Widget.Row r, int category, int y) {
		boolean bar = r.frac >= 0, picture = r.pictured();
		int down = bar && picture ? 1 : 0; // beside pictures a little more air over a line with a bar, so that all lines are equally far apart
		String known = known(r.label);
		int h = bar ? BAR_ROW + down : picture ? PICTURE_ROW : ROW, ty = picture && !bar ? y + 3 : y + 1 + down, tx = PAD + (picture ? column : 0), room = w - PAD - tx;
		// its symbol has the colour of its value, else of its name, else of its category
		int sign = r.signRgb >= 0 ? r.signRgb : r.labelColor == Ui.SECONDARY ? Ui.SECONDARY & 0xFFFFFF
				: !Bands.pale(r.valueColor) ? r.valueColor & 0xFFFFFF : !Bands.pale(r.labelColor) ? r.labelColor & 0xFFFFFF : category;
		if (r.share > 0 || r.shareRgb >= 0) {
			boolean filled = r.shareRgb >= 0;
			int c = filled ? r.shareRgb : r.labelColor & 0xFFFFFF;
			Spring part = glide("s" + known, Math.min(1f, r.share));
			shapes.add(g -> {
				float share = part.value(), sw = (w - 2) * share;
				if (dev.skyglass.gui.Theme.classic()) {
					if (filled) Bands.box(g, 1, y, w - 2, h - 1, 0x0CFFFFFF, 0x0CFFFFFF);
					Bands.box(g, 1, y, sw, filled ? h - 1 : h, Glass.argb(filled ? 0x66 : 0x2E, c), Glass.argb(filled ? 0x3C : 0x12, c));
					return;
				}
				// Keep the share below the text, with the same origin as the item name.
				float len = room * Ui.clamp01(share);
				if (len > 0) Bands.box(g, tx, y + h - 1, len, 1, Glass.argb(0xBF, c), Glass.argb(0x70, c));
			});
		}
		if (r.litAt > 0) lit.add(new Lit(r.litAt, Bands.pale(r.labelColor) ? sign : r.labelColor & 0xFFFFFF, y, h));
		if (r.pic != null && dev.skyglass.gui.Theme.plain() && r.pic.item() != null)
			pictures.add(new Picture(r.pic.item(), null, PAD - 0.5f, y + 0.5f, 12));
		else if (r.pic != null) pictures.add(new Picture(null, r.pic, bar ? PAD + 0.5f : PAD - 0.5f, bar ? y + 1 : y + 0.5f, bar ? 10 : 12));
		else if (r.icon != null) pictures.add(new Picture(r.icon, null, PAD - 0.5f, y + 0.5f, 12));

		String value = Texts.fit(font, r.value, r.label.isEmpty() ? room : room * 2 / 3);
		int vw = font.width(value), vx = w - PAD - vw;
		int reserved = picture && r.share > 0 ? Math.max(vw, itemValueWidth) : vw;
		int available = room - (reserved == 0 ? 0 : reserved + 7);
		float sc = dev.skyglass.gui.Theme.plain() ? 1f : 0.84f;
		int noteWidth = r.extra.isEmpty() ? 0 : 6 + (int) Math.ceil(font.width(r.extra) * sc);
		// an item, how many and what they are worth keep to one line: its name gets smaller first, then it is cut
		int lw = font.width(r.label);
		boolean together = picture && noteWidth < available - 24;
		int nameRoom = together ? available - noteWidth : available;
		float labelScale = picture && sc < 1f && lw > nameRoom ? Math.max(0.8f, nameRoom / (float) lw) : 1f;
		String label = Texts.fit(font, r.label, (int) (nameRoom / labelScale));
		boolean below = !together && noteWidth > 0 && Math.round(font.width(label) * labelScale) + noteWidth > available;
		word(label, tx, ty + (1f - labelScale) * 4, labelScale, r.labelColor == Ui.FIELD || r.labelColor == Widget.QUIET ? 0xFFD4DDEB : ink(r.labelColor));
		number(known, value, vx, ty, 1f, r.valueColor == Ui.LABEL && r.signRgb >= 0 ? Bands.col(Bands.bandName(sign), 1f) : ink(r.valueColor));
		if (!r.extra.isEmpty()) {
			String extra = Texts.fit(font, r.extra, (int) (room / sc));
			int edge = below ? w - PAD : tx + available;
			int color = r.extra.startsWith("+") ? 0x8CD5BA : r.extra.startsWith("-") ? 0xFFA49E : Bands.DIM;
			word(extra, edge - font.width(extra) * sc, ty + (below ? 10 : 0), sc, r.extraColor == Ui.SECONDARY ? Bands.col(color, 1f) : r.extraColor);
		}
		int more = below ? 10 : 0;
		if (bar) {
			Spring full = glide(known, r.frac);
			shapes.add(g -> meter(g, tx, y + 12 + down + more, room, full, r.barColor));
		}
		return y + h + more;
	}

	static void meter(GuiGraphicsExtractor g, float x, float y, float width, Spring full, int color) {
		float fraction = full.value();
		int ink = color == 0 ? Glass.progress(fraction) : color;
		if (full.settled()) Bands.stillMeter(g, x, y, width, fraction, ink);
		else Bands.meter(g, x, y, width, fraction, ink, 1f);
	}

	/** The line itself, the light under it, and a point where it is now. */
	private void curve(GuiGraphicsExtractor g, Widget.Row r, float y) {
		int n = r.parts.length, rgb = Bands.readable(r.barColor), steps = Math.min(48, (n - 1) * 4);
		float px = PAD, py = 0, last = inner - 3;
		boolean still = dev.skyglass.gui.Theme.classic();
		for (int i = 0; i <= steps; i++) {
			float at = i / (float) steps * (n - 1);
			int k = Math.min(n - 2, (int) at);
			float t = at - k;
			t = t * t * (3 - 2 * t); // round at every value, never beyond one
			float x = PAD + last * i / steps, v = y + CURVE - 1 - (CURVE - 3) * Ui.clamp01(r.parts[k] + (r.parts[k + 1] - r.parts[k]) * t);
			if (i > 0) {
				int glow = Glass.argb(still ? 0x30 : 0x4C, rgb), none = Glass.argb(0, rgb), a = Glass.argb(0x70 + 0x8F * (i - 1) / steps, rgb), b = Glass.argb(0x70 + 0x8F * i / steps, rgb);
				Glass.quad(g, px, py, glow, px, y + CURVE, none, x, y + CURVE, none, x, v, glow);
				Glass.quad(g, px, py - 0.6f, a, px, py + 0.6f, a, x, v + 0.6f, b, x, v - 0.6f, b);
			}
			px = x;
			py = v;
		}
		int c = 0xFF000000 | Glass.lighten(rgb, 0.45f);
		if (still) Bands.box(g, px - 1, py - 1, 2, 2, c, c);
		else {
			float cx = px, cy = py;
			Glass.shape(g, cx - 3.5f, cy - 3.5f, 7, 7, 3.5f, (ax, ay) -> Glass.argb(0x40, rgb));
			Glass.shape(g, cx - 1.75f, cy - 1.75f, 3.5f, 3.5f, 1.75f, (ax, ay) -> c);
		}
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
		long time = System.currentTimeMillis();
		float dt = live.frame(time);
		for (Spring s : springs) s.update(dt);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		try {
			Glass.begin();
			try {
				for (Panel p : panels) GlassKit.pane(g, 0, p.top, w, p.height, Widget.radius(), 1f, p.tint);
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
			if (!marks.isEmpty()) {
				Signs.begin();
				for (Mark m : marks) Signs.draw(m.sign, m.x, m.y, 12, Bands.col(Bands.bandName(m.tint), 1f));
				Signs.end(g);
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
				if (i.roll() != null && i.roll().rolling(time) && i.roll().text().equals(i.s())) {
					g.pose().pushMatrix();
					g.pose().translate(i.scale() == 1f ? Math.round(i.x()) : i.x(), i.scale() == 1f ? Math.round(i.y()) : i.y());
					g.pose().scale(i.scale(), i.scale());
					i.roll().draw(g, font, 0, 0, Bands.glassInk(i.argb()), dev.skyglass.gui.Theme.textShadow(), time);
					g.pose().popMatrix();
				} else if (i.scale() == 1f) g.text(font, i.s(), Math.round(i.x()), Math.round(i.y()), Bands.glassInk(i.argb()), dev.skyglass.gui.Theme.textShadow());
				else Glass.textScaled(g, font, i.s(), i.x(), i.y(), i.scale(), Bands.glassInk(i.argb()));
			}
		} finally {
			g.pose().popMatrix();
		}
	}
}
