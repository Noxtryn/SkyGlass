package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The scoreboard in Glassy: one glass panel without gaps (2.3, asked for) under the server's name. 7.12.2026 (asked for: clearer, more
 * colours, more structure): each category opens with a band in its own colour from edge to edge, with its symbol and name, and every line
 * has a symbol ({@link Signs}) in the colour of its value, so one finds it without reading; the purse is the biggest number. A board
 * too tall for one column goes on in a second one under the same head. Numbers that change pop a "+250" / "-40" next to them and flash.
 * <p>
 * Where everything stands is worked out when the rows change, a few times a second; a frame only draws it: all shapes as one element, all
 * symbols as another, then the words.
 */
final class BoardPanel {
	/** The width of a column never changes with the content (long lines are shortened), so the board always looks the same. */
	private static final int W = 158;
	private static final int PAD_X = Bands.PAD, PAD_Y = 5, MARGIN = 6, HEAD = Bands.HEAD, BAND = Bands.BAND, BAND_AIR = Bands.AIR, GAP = Bands.GAP, SIGN = Bands.SIGN;

	private static final Anim ANIM = new Anim();
	private static final Map<String, Pop> POPS = new HashMap<>();
	private static BoardPanel laid;

	/** A number and by how much it changed last. */
	private static final class Pop {
		double last = Double.NaN, delta;
		long at;
	}

	/** It fades in anew the next time it is drawn. */
	static void closed() {
		ANIM.clear();
	}

	static void reset() {
		laid = null;
		ANIM.clear();
		POPS.clear();
	}

	static void draw(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<BoardLayout.Row> rows) {
		ANIM.frame();
		long now = System.currentTimeMillis();
		float s = cfg.boardScale * (cfg.boardCompact ? 0.8f : 1f); // the one size setting: it never changes with what is on the board
		int gw = Math.round(g.guiWidth() / s), gh = Math.round(g.guiHeight() / s);
		if (laid == null || laid.rows != rows || laid.gw != gw || laid.gh != gh) laid = new BoardPanel(font, cfg, rows, gw, gh, now);
		if (!laid.lines.isEmpty()) laid.paint(g, font, s, now);
	}

	// ------------------------------------------------------------------------------------------------ what is drawn

	/** A piece of writing: where, how big, in which colour. */
	private record Ink(String s, float x, float y, float scale, int rgb) {
		void draw(GuiGraphicsExtractor g, Font font, int argb) {
			if (scale == 1f) Glass.text(g, font, s, (int) x, (int) y, argb);
			else Glass.textScaled(g, font, s, x, y, scale, argb);
		}
	}

	private interface Shape {
		void draw(GuiGraphicsExtractor g, float a);
	}

	/** A line of the board or a category's band, ready to be drawn. */
	private static final class Line {
		/** What it fades in by: the same line keeps it, whatever it says. */
		final String key;
		final List<Ink> words = new ArrayList<>(3);
		Shape shape;
		int icon = -1, iconRgb;
		float iconX, iconY;
		/** A number that flashes when it changes; what came or went is told between these two, at that height. */
		Ink value;
		Pop pop;
		float popFrom, popTo, popY;
		float a;

		Line(String key) {
			this.key = key;
		}

		void sign(int icon, float x, float y, int rgb) {
			this.icon = icon;
			iconX = x;
			iconY = y;
			iconRgb = rgb;
		}

		Line word(String s, float x, float y, float scale, int rgb) {
			if (!s.isEmpty()) words.add(new Ink(s, x, y, scale, rgb));
			return this;
		}
	}

	private final List<BoardLayout.Row> rows;
	private final List<Line> lines = new ArrayList<>();
	private final int gw, gh;
	/** How round the panel is, and how far down a second column begins. */
	private final int radius, under;
	private int x, y, w, h, columns = 1;

	private void paint(GuiGraphicsExtractor g, Font font, float s, long now) {
		float open = ANIM.toward("board", true);
		HudLayout.begin(g, "board", x * s, y * s, w * s, h * s);
		g.pose().pushMatrix();
		try {
			g.pose().scale(s, s);
			Glass.begin();
			try {
				Glass.surface(g, x, y, w, h, radius, open, 0);
				int rule = Glass.mulAlpha(0x1EFFFFFF, open);
				for (int c = 1; c < columns; c++) Bands.box(g, x + c * W, y + under, Ui.hair(), h - under - PAD_Y, rule, rule);
				for (Line l : lines) {
					l.a = Math.min(open, ANIM.toward(l.key, true));
					if (l.shape != null) l.shape.draw(g, l.a);
				}
			} finally {
				Glass.end(g);
			}
			Signs.begin();
			for (Line l : lines) if (l.icon >= 0) Signs.draw(l.icon, l.iconX, l.iconY, 8, Bands.col(l.iconRgb, l.a));
			Signs.end(g);
			for (Line l : lines) {
				for (Ink i : l.words) i.draw(g, font, Bands.col(i.rgb(), l.a));
				if (l.value != null) number(g, font, l, now);
			}
		} finally {
			g.pose().popMatrix();
			HudLayout.end(g);
		}
	}

	/** The value, white for a moment after it changed, and "+250" beside it for two seconds. */
	private static void number(GuiGraphicsExtractor g, Font font, Line l, long now) {
		long age = l.pop == null || l.pop.at == 0 ? Long.MAX_VALUE : now - l.pop.at;
		int rgb = l.value.rgb();
		if (age < 450) rgb = Glass.lerp(0xFF000000 | rgb, 0xFFFFFFFF, (1f - age / 450f) * 0.85f);
		l.value.draw(g, font, Bands.col(rgb, l.a));
		if (age >= 2200 || l.pop.delta == 0) return;
		String t = (l.pop.delta > 0 ? "+" : "-") + String.format(Locale.ROOT, "%,d", Math.round(Math.abs(l.pop.delta)));
		float px = l.popTo - font.width(t), f = age / 2200f;
		if (px <= l.popFrom) return;
		Glass.text(g, font, t, Math.round(px), Math.round(l.popY - 2.5f * Anim.easeOut(Math.min(1f, age / 300f))), Bands.col(l.pop.delta > 0 ? 0x6BE68A : 0xFF6A5C, l.a * (1f - f * f)));
	}

	// ------------------------------------------------------------------------------------------------ where it stands

	private BoardPanel(Font font, GlassConfig cfg, List<BoardLayout.Row> rows, int gw, int gh, long now) {
		this.rows = rows;
		this.gw = gw;
		this.gh = gh;
		radius = cfg.cornerRadius <= 0 ? 0 : Math.min(14, cfg.cornerRadius + 2); // as every card
		List<BoardOverlay.Card> cards = BoardOverlay.cards(rows, cfg);
		boolean head = !cards.isEmpty() && !cards.get(0).rows().isEmpty() && cards.get(0).rows().get(0).kind() == BoardLayout.Kind.HEAD;
		under = PAD_Y + (head ? HEAD + GAP : 0);

		// the categories go top to bottom; a full column goes on in the next one, below the head
		int tallest = Math.round(gh * (cfg.boardCompact ? 0.52f : 0.80f)); // never from the top to the bottom of the screen
		int most = cfg.boardCompact ? 1 : Math.max(1, Math.min(4, (gw - 2 * MARGIN) / W));
		int[][] at = new int[cards.size()][];
		int col = 0, cy = PAD_Y;
		for (int i = 0; i < at.length; i++) {
			int ch = height(cards.get(i)), gap = i == 0 ? 0 : GAP;
			if (i > 0 && cy + gap + ch + PAD_Y > tallest) {
				if (++col >= most) break;
				cy = under;
				gap = 0;
			}
			at[i] = new int[] {col, cy + gap};
			cy += gap + ch;
			h = Math.max(h, cy + PAD_Y);
			columns = col + 1;
		}
		w = columns * W;
		x = cfg.boardAnchor <= 1 ? gw - MARGIN - w : MARGIN;
		y = cfg.boardAnchor % 2 == 0 ? Math.max(MARGIN, (Math.round(gh * (cfg.boardCompact ? 0.9f : 1f)) - h) / 2) : MARGIN + 4;

		for (int i = 0; i < at.length && at[i] != null; i++) category(font, cfg, cards.get(i), x + at[i][0] * W, y + at[i][1], i > 0, now);
		if (ANIM.size() > 300) { // some keys carry the words of their line
			Set<String> keys = new HashSet<>();
			keys.add("board");
			for (Line l : lines) keys.add(l.key);
			ANIM.keep(keys);
		}
	}

	private static int height(BoardOverlay.Card c) {
		int h = c.title() == null ? 0 : BAND + BAND_AIR;
		for (BoardLayout.Row r : c.rows()) h += r.height();
		return h;
	}

	private Line line(String key) {
		Line l = new Line(key);
		lines.add(l);
		return l;
	}

	/** One category: its band with its symbol and name, then its rows. What has no name (the footer) has a fine line over it. */
	private void category(Font font, GlassConfig cfg, BoardOverlay.Card c, int x, int y, boolean below, long now) {
		int rgb = c.rgb(), cy = y;
		if (c.title() != null) {
			Line l = line("c:" + c.title());
			l.shape = (g, a) -> Bands.band(g, x + 1, y, W - 2, rgb, a);
			l.sign(BoardIcons.ofSection(c.title()), x + PAD_X - 0.5f, cy + 2.5f, Bands.bandSign(rgb));
			l.word(Glass.ellipsize(font, c.title().toUpperCase(Locale.ROOT), Math.round((W - 2 * PAD_X - SIGN) / Bands.BAND_TEXT)), x + PAD_X + SIGN, cy + 3.2f, Bands.BAND_TEXT, Bands.bandName(rgb));
			cy += BAND + BAND_AIR;
		} else if (below) {
			line("c:footer").shape = (g, a) -> Bands.hairline(g, x + PAD_X, y - GAP / 2, W - 2 * PAD_X, 0x1CFFFFFF, a);
		}
		for (BoardLayout.Row r : c.rows()) {
			row(font, cfg, r, rgb, x + PAD_X, cy, now);
			cy += r.height();
		}
	}

	private void row(Font font, GlassConfig cfg, BoardLayout.Row r, int category, int lx, int cy, long now) {
		int iw = W - 2 * PAD_X, rx = lx + iw, tx = lx + SIGN, tw = iw - SIGN;
		int sign = Bands.signColor(r.color(), category);
		Line l = line("r:" + r.key());
		switch (r.kind()) {
			case HEAD -> {
				int accent = cfg.accent & 0xFFFFFF, right = x + w - PAD_X; // the lobby stands at the panel's end, also over two columns
				l.shape = (g, a) -> Bands.head(g, x, y, w, radius, accent, a);
				l.word(Glass.ellipsize(font, r.a(), iw - 12), lx + 1, cy + 1, 1f, 0xFFFFFF).word(r.b(), right - font.width(r.b()), cy + 1, 1f, Bands.NOTE);
			}
			case DATE -> {
				boolean night = r.b().indexOf('☽') >= 0;
				String time = r.b().replaceAll("[☽☀☼]", "").strip(); // the sun or the moon is the line's symbol
				l.sign(night ? Signs.MOON : Signs.SUN, lx, cy + 1, night ? 0x9FB8FF : 0xFFD76B);
				// the time keeps its room; a long date ("Late Autumn 14th") loses its Early / Mid / Late first, then is shortened
				int room = tw - font.width(time) - 6;
				String date = font.width(r.a()) <= room ? r.a() : r.a().replaceFirst("^(Early|Mid|Late) ", "");
				l.word(Glass.ellipsize(font, date, room), tx, cy + 1, 1f, Bands.nameColor(0xFFD76B)).word(time, rx - font.width(time), cy + 1, 1f, 0xFFE7B0);
			}
			case LOC -> {
				l.sign(Signs.PIN, lx, cy + 1, cfg.accent);
				l.word(Glass.ellipsize(font, r.b(), tw), tx, cy + 1, 1f, Glass.lighten(cfg.accent, 0.35f));
			}
			case SEP -> {
				String name = r.a().toUpperCase(Locale.ROOT);
				int from = name.isEmpty() ? lx : lx + Math.round(font.width(name) * 0.75f) + 4, ly = cy + (name.isEmpty() ? 2 : 6);
				l.shape = (g, a) -> Bands.hairline(g, from, ly, rx - from, Glass.argb(0x40, category), a);
				l.word(name, lx, cy + 2.5f, 0.75f, Glass.lighten(category, 0.25f));
			}
			case TEXT -> {
				boolean foot = r.key().equals("footer");
				if (!foot) l.sign(BoardIcons.of(r.key()), lx, cy + 1, sign);
				String t = r.a().startsWith("• ") ? r.a().substring(2) : r.a();
				int room = foot ? iw : tw, need = font.width(t);
				float sc = need <= room ? 1f : Math.max(0.78f, room / (float) need); // a little smaller before anything is cut off
				if (need * sc > room + 0.5f) t = Glass.ellipsize(font, t, Math.round(room / sc));
				l.word(t, foot ? lx : tx, cy + 1 + Math.round(9 * (1f - sc) / 2f), sc, r.color());
			}
			case BAR -> {
				l.sign(BoardIcons.of(r.key()), lx, cy + 1, sign);
				l.word(Glass.ellipsize(font, r.a(), tw - font.width(r.b()) - 8), tx, cy + 1, 1f, Bands.nameColor(sign)).word(r.b(), rx - font.width(r.b()), cy + 1, 1f, Glass.lighten(sign, 0.45f));
				l.shape = (g, a) -> Glass.meter(g, tx, cy + 11, tw, 3f, r.frac(), r.color(), a);
			}
			case KV -> {
				boolean main = r.height() > 11; // the purse
				l.sign(BoardIcons.of(r.key()), lx, main ? cy + 2.5f : cy + 1, sign);
				value(font, cfg, l, r, sign, tx, rx, main ? cy + 3 : cy + 1, main, now);
			}
		}
	}

	/** A name, a hint and the value at the right end; a line that is too wide gets a little smaller (down to 78 %) before anything is cut off. */
	private static void value(Font font, GlassConfig cfg, Line l, BoardLayout.Row r, int sign, int lx, int rx, int ty, boolean main, long now) {
		int iw = rx - lx, kw = font.width(r.a()), hw = r.gain().isEmpty() ? 0 : font.width(r.gain()) + 6, need = kw + font.width(r.b()) + 8 + hw;
		float sc = need <= iw ? 1f : Math.max(0.78f, iw / (float) need), y = ty + Math.round(9 * (1f - sc) / 2f);
		String v = Glass.ellipsize(font, r.b(), (int) (iw / sc) - 8 - kw - hw);
		// the purse's number is the biggest of the board, as far as there is room
		float big = main && sc == 1f ? Math.max(1f, Math.min(1.25f, (iw - kw - 8 - hw) / (float) Math.max(1, font.width(v)))) : sc;
		float vx = rx - font.width(v) * big;
		l.word(r.a(), lx, y, sc, Bands.nameColor(sign)).word(r.gain(), sc == 1f ? Math.round(vx - hw) : vx - hw * sc, y, sc, Bands.DIM);
		l.value = new Ink(v, vx, big > 1f ? y - 8 * (big - 1f) : y, big, r.color());
		if (!cfg.boardGains || Double.isNaN(r.num()) || !r.key().startsWith("stat:") && !r.key().startsWith("ess:")) return;
		Pop p = POPS.computeIfAbsent(r.key(), k -> new Pop());
		if (!Double.isNaN(p.last) && r.num() != p.last) {
			double d = r.num() - p.last;
			p.delta = now - p.at < 1500 && Math.signum(p.delta) == Math.signum(d) ? p.delta + d : d;
			p.at = now;
		}
		p.last = r.num();
		l.pop = p;
		l.popFrom = lx + kw * sc + 4;
		l.popTo = vx - hw * sc - 5;
		l.popY = ty;
	}
}
