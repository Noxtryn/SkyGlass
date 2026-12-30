package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Signs;
import dev.skyglass.gui.Theme;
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

/** Measured once per data snapshot. The same columns and baselines serve both themes. */
final class BoardPanel {
	private static final int PAD_X = 9, PAD_Y = 7, MARGIN = 6, HEAD = 16, BAND = 14;
	private static final int LABEL = 0xC6D1DF, VALUE = 0xF5F8FF, QUIET = Bands.DIM;
	private final int width, accent;
	private final boolean classic;

	private static final Anim ANIM = new Anim();
	private static final Map<String, Pop> POPS = new HashMap<>();
	private static BoardPanel laid;

	/** A number and by how much it changed last. */
	private static final class Pop {
		double last = Double.NaN, delta;
		long at;
		String label;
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
		if (laid == null || laid.rows != rows || laid.gw != gw || laid.gh != gh || laid.classic != Theme.classic()) laid = new BoardPanel(font, cfg, rows, gw, gh, now);
		if (!laid.lines.isEmpty()) laid.paint(g, font, s, now);
	}

	// ------------------------------------------------------------------------------------------------ what is drawn

	/** A piece of writing: where, how big, in which colour. */
	private record Ink(String s, float x, float y, float scale, int rgb) {
		void draw(GuiGraphicsExtractor g, Font font, int argb) {
			argb = Bands.glassInk(argb);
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
		/** A number that flashes when it changes; what came or went is told between these two, at that height. */
		Ink value;
		Pop pop;
		float popFrom, popTo, popY;
		float a;

		Line(String key) {
			this.key = key;
		}

		Line word(String s, float x, float y, float scale, int rgb) {
			if (!s.isEmpty()) words.add(new Ink(s, x, y, scale, rgb));
			return this;
		}
	}

	private final List<BoardLayout.Row> rows;
	private record Group(int x, int y, int w, int h, int color, int sign) {}
	private final List<Group> groups = new ArrayList<>();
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
				if (classic) Glass.flat(g, x, y, w, h, 3, 0xCB090D14, 0x35FFFFFF, open);
				else for (Group group : groups)
					dev.skyglass.gui.GlassKit.pane(g, group.x, group.y, group.w, group.h, radius, open, group.color);
				int rule = Glass.mulAlpha(0x1EFFFFFF, open);
				if (classic) for (int c = 1; c < columns; c++) Bands.box(g, x + c * width, y + under, Ui.hair(), h - under - PAD_Y, rule, rule);
				for (Line l : lines) {
					l.a = Math.min(open, ANIM.toward(l.key, true));
					if (l.shape != null) l.shape.draw(g, l.a);
				}
			} finally {
				Glass.end(g);
			}
			if (!groups.isEmpty()) {
				Signs.begin();
				for (Group group : groups) Signs.draw(group.sign, group.x + PAD_X - 2, group.y + 3, 11, Bands.col(Bands.bandName(group.color), open));
				Signs.end(g);
			}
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
		String t = l.pop.label;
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
		classic = Theme.classic();
		accent = classic ? 0xF4D788 : Glass.lighten(cfg.accent, 0.36f);
		width = Math.max(64, Math.min(gw - 2 * MARGIN, cfg.boardCompact ? 144 : cfg.boardMode == 1 ? 170 : 188));
		List<BoardOverlay.Card> cards = new ArrayList<>();
		for (var card : BoardOverlay.cards(rows, cfg)) {
			List<BoardLayout.Row> clean = new ArrayList<>();
			for (var raw : card.rows()) {
				var r = BoardTypography.clean(raw);
				if (r.kind() == BoardLayout.Kind.TEXT && r.a().isBlank()) continue;
				// Keep long objective and boss names readable at the same size as the rest of the board.
				if (r.kind() == BoardLayout.Kind.TEXT && !r.key().equals("footer") && font.width(r.a()) > width - 2 * PAD_X) {
					String first = font.plainSubstrByWidth(r.a(), width - 2 * PAD_X);
					int split = first.lastIndexOf(' ');
					if (split <= 0) split = first.length();
					if (split > 0) {
						clean.add(BoardLayout.text(r.key(), r.a().substring(0, split), r.color()));
						r = BoardLayout.text(r.key() + ":continued", r.a().substring(split).strip(), r.color());
					}
				}
				clean.add(r);
			}
			if (!clean.isEmpty()) cards.add(new BoardOverlay.Card(card.title(), clean));
		}
		boolean head = !cards.isEmpty() && !cards.get(0).rows().isEmpty() && cards.get(0).rows().get(0).kind() == BoardLayout.Kind.HEAD;
		int spacing = classic ? 6 : 10;
		under = PAD_Y + (head ? HEAD + spacing : 0);

		// the categories go top to bottom; a full column goes on in the next one, below the head
		int tallest = Math.round(gh * (cfg.boardCompact ? 0.68f : 0.88f)); // never from the top to the bottom of the screen
		int most = cfg.boardCompact ? 1 : Math.max(1, Math.min(4, (gw - 2 * MARGIN) / width));
		// Split very long lists at row boundaries, repeating their heading in the next column.
		int total = PAD_Y * 2 - spacing;
		for (var card : cards) total += height(font, card) + spacing;
		if (total <= gh - 2 * MARGIN - 4) tallest = Math.max(tallest, total);
		int limit = tallest - under - PAD_Y;
		List<BoardOverlay.Card> chunks = new ArrayList<>();
		for (var card : cards) {
			int band = card.title() == null ? 0 : BAND;
			int used = band, start = 0;
			for (int i = 0; i < card.rows().size(); i++) {
				int line = height(font, card.rows().get(i));
				if (i > start && used + line > limit) {
					chunks.add(new BoardOverlay.Card(card.title(), card.rows().subList(start, i)));
					used = band;
					start = i;
				}
				used += line;
			}
			chunks.add(new BoardOverlay.Card(card.title(), card.rows().subList(start, card.rows().size())));
		}
		cards = chunks;
		int[] heights = cards.stream().mapToInt(c -> height(font, c)).toArray();
		tallest = BoardTypography.balance(heights, tallest, most, PAD_Y, under, spacing);
		int[][] at = new int[cards.size()][];
		int col = 0, cy = PAD_Y;
		for (int i = 0; i < at.length; i++) {
			int ch = heights[i], gap = i == 0 ? 0 : spacing;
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
		w = columns * width;
		x = cfg.boardAnchor <= 1 ? gw - MARGIN - w : MARGIN;
		y = cfg.boardAnchor % 2 == 0 ? Math.max(MARGIN, (Math.round(gh * (cfg.boardCompact ? 0.9f : 1f)) - h) / 2) : MARGIN + 4;

		for (int i = 0; i < at.length && at[i] != null; i++) category(font, cfg, cards.get(i), x + at[i][0] * width, y + at[i][1], i > 0, now);
		if (ANIM.size() > 300) { // some keys carry the words of their line
			Set<String> keys = new HashSet<>();
			keys.add("board");
			for (Line l : lines) keys.add(l.key);
			ANIM.keep(keys);
		}
	}

	private BoardTypography.Columns columns(Font font, BoardLayout.Row r) {
		return BoardTypography.fit(width - PAD_X * 2, font.width(r.a()), font.width(r.gain()), font.width(r.b()));
	}

	private int height(Font font, BoardLayout.Row r) {
		return switch (r.kind()) {
			case HEAD -> HEAD;
			case SEP -> r.a().isEmpty() ? 6 : 13;
			case BAR -> 18;
			case KV -> 12 + (columns(font, r).below() ? 10 : 0);
			default -> 12;
		};
	}

	private int height(Font font, BoardOverlay.Card c) {
		int h = c.title() == null ? 0 : BAND;
		for (var r : c.rows()) h += height(font, r);
		return h;
	}

	private Line line(String key) {
		Line l = new Line(key);
		lines.add(l);
		return l;
	}

	private void category(Font font, GlassConfig cfg, BoardOverlay.Card c, int x, int y, boolean below, long now) {
		int cy = y, left = x + PAD_X, right = x + width - PAD_X;
		if (!classic) {
			int color = c.title() == null ? accent : BoardTheme.color(c.title());
			groups.add(new Group(x + 2, y - 4, width - 4, height(font, c) + 7, color, c.title() == null ? Signs.NONE : BoardIcons.ofSection(c.title())));
		}
		if (c.title() != null) {
			Line l = line("c:" + c.title());
			int offset = classic ? 0 : 14;
			String name = Glass.ellipsize(font, classic ? BoardTypography.clean(c.title()).toUpperCase(Locale.ROOT) : BoardTypography.clean(c.title()), right - left - offset);
			float scale = classic ? 1f : 0.88f;
			int hue = Bands.bandName(BoardTheme.color(c.title()));
			l.word(name, left + offset, cy + 1, scale, hue);
			int from = left + Math.round(font.width(name) * scale) + 7;
			l.shape = (g, a) -> {
				Bands.rule(g, from, y + 5, right - from, hue, a);
			};
			cy += BAND;
		} else if (below) {
			line("c:footer").shape = (g, a) -> Bands.hairline(g, left, y - 4, right - left, 0x28FFFFFF, a);
		}
		for (var r : c.rows()) {
			row(font, cfg, r, left, right, cy, now);
			cy += height(font, r);
		}
	}

	private void row(Font font, GlassConfig cfg, BoardLayout.Row r, int lx, int rx, int cy, long now) {
		int iw = rx - lx;
		Line l = line("r:" + r.key());
		switch (r.kind()) {
			case HEAD -> {
				int right = classic ? x + w - PAD_X : rx;
				String code = Glass.ellipsize(font, r.b(), (right - lx) / 3);
				String title = Glass.ellipsize(font, r.a(), right - lx - font.width(code) - 6);
				l.word(title, lx, cy + 1, 1f, accent)
					.word(code, right - font.width(code), cy + 1, 1f, QUIET);
				l.shape = (g, a) -> Bands.hairline(g, lx, cy + 13, right - lx, Glass.argb(0x70, accent), a);
			}
			case LOC -> l.word(Glass.ellipsize(font, r.b(), iw), lx, cy + 1, 1f, 0x82EBC3);
			case SEP -> {
				if (r.a().isEmpty() && cy == y + PAD_Y + HEAD) break;
				if (r.a().isEmpty()) l.shape = (g, a) -> Bands.hairline(g, lx, cy + 2, iw, 0x25FFFFFF, a);
				else l.word(Glass.ellipsize(font, r.a(), iw), lx, cy + 2, 0.9f, QUIET);
			}
			case TEXT -> {
				boolean foot = r.key().equals("footer");
				float sc = foot ? 0.85f : 1f;
				String t = Glass.ellipsize(font, r.a(), (int) (iw / sc));
				l.word(t, foot ? lx + (iw - font.width(t) * sc) / 2 : lx, cy + 1, sc, foot ? QUIET : tone(r));
			}
			case DATE, BAR, KV -> {
				value(font, cfg, l, r, lx, rx, cy + 1, now);
				if (r.kind() == BoardLayout.Kind.BAR)
					l.shape = (g, a) -> {
						if (a == 1f) Bands.stillMeter(g, lx, cy + 12, iw, r.frac(), tone(r));
						else Bands.meter(g, lx, cy + 12, iw, r.frac(), tone(r), a);
					};
			}
		}
	}

	/** Preserve the resource colours used elsewhere in SkyGlass, lifting dark server colours for contrast. */
	private static int tone(BoardLayout.Row r) {
		if (r.kind() == BoardLayout.Kind.DATE) return 0xFFE0A1;
		int rgb = r.color() & 0xFFFFFF;
		if (rgb == 0x8A94A6) return QUIET;
		if (rgb == 0 || rgb == 0xFFFFFF) return VALUE;
		int brightness = ((rgb >> 16) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10;
		return Glass.lighten(rgb, Math.max(0.1f, (158f - brightness) / (255f - brightness)));
	}

	private void value(Font font, GlassConfig cfg, Line l, BoardLayout.Row r, int lx, int rx, int ty, long now) {
		var fit = columns(font, r);
		String label = Glass.ellipsize(font, r.a(), fit.label());
		String value = Glass.ellipsize(font, r.b(), fit.value());
		int vx = rx - font.width(value);
		l.word(label, lx, ty, 1f, LABEL);
		float end = vx;
		if (!r.gain().isEmpty()) {
			float sc = BoardTypography.HINT;
			String note = Glass.ellipsize(font, r.gain(), (int) ((rx - lx) / sc));
			// Reserve a common right column even when neighbouring numbers differ in length.
			int minEdge = lx + font.width(label) + BoardTypography.GAP + (int) Math.ceil(font.width(note) * sc);
			int edge = fit.below() ? rx : Math.min(vx - BoardTypography.GAP, Math.max(minEdge, rx - 58));
			float start = edge - font.width(note) * sc;
			int hint = note.startsWith("+") ? 0x8CD5BA : note.startsWith("-") ? 0xFFA49E : QUIET;
			l.word(note, start, ty + (fit.below() ? 11 : 1), sc, hint);
			if (!fit.below()) end = start;
		}
		l.value = new Ink(value, vx, ty, 1f, tone(r));
		if (!cfg.boardGains || Double.isNaN(r.num()) || !r.key().startsWith("stat:") && !r.key().startsWith("ess:")) return;
		Pop p = POPS.computeIfAbsent(r.key(), k -> new Pop());
		if (!Double.isNaN(p.last) && r.num() != p.last) {
			double d = r.num() - p.last;
			p.delta = now - p.at < 1500 && Math.signum(p.delta) == Math.signum(d) ? p.delta + d : d;
			p.label = (p.delta > 0 ? "+" : "-") + String.format(Locale.ROOT, "%,d", Math.round(Math.abs(p.delta)));
			p.at = now;
		}
		p.last = r.num();
		l.pop = p;
		l.popFrom = lx + font.width(label) + 4;
		l.popTo = end - 5;
		l.popY = ty;
	}
}
