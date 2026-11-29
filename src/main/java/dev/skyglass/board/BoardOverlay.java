package dev.skyglass.board;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The glass scoreboard: replaces vanilla's sidebar while it is on a SkyBlock board (or always, by setting). Every category is its own
 * rounded card with a border in its own colour; the cards all have the same width and the text always the same size. The rows are the ones
 * {@link BoardLayout} picks. Numbers that change pop a "+250" / "-40" next to them and flash briefly.
 */
public final class BoardOverlay {
	private BoardOverlay() {
	}

	private static final Anim anim = new Anim();
	private static final Map<String, Pop> pops = new HashMap<>();
	private static boolean warned;

	private static final class Pop {
		double last = Double.NaN;
		double delta;
		long at;
	}

	private static List<BoardLayout.Row> rowsCache;
	private static long rowsAt;
	private static BoardState rowsState;

	/** Forget animation state (after switching demos, or when the board went away). */
	public static void reset() {
		rowsCache = null;
		anim.clear();
		pops.clear();
	}

	/** Draws the glass board; false means "not now" and vanilla draws its own sidebar. */
	public static boolean render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.boardEnabled) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return false;
		try {
			BoardState st = BoardReader.state();
			if (st == null || (cfg.boardOnlySkyblock && !st.skyblock && !BoardReader.isDemo())) {
				anim.clear();
				return false;
			}
			Mayor.Info mayor = cfg.boardMayor > 0 ? Mayor.get(BoardReader.onHypixel() && st.skyblock) : null;
			// the rows are worked out a few times a second (the data changes four times a second at most); drawing stays every frame
			long now = System.currentTimeMillis();
			if (rowsCache == null || now - rowsAt > 150 || rowsState != st) {
				rowsCache = BoardLayout.build(st, BoardReader.tab(), mayor, cfg);
				rowsAt = now;
				rowsState = st;
			}
			draw(g, mc.font, cfg, rowsCache);
			return true;
		} catch (Throwable t) {
			dev.skyglass.debug.DebugLog.error("board.BoardOverlay:70", t);
			if (!warned) {
				warned = true;
				SkyGlass.LOGGER.warn("Glass scoreboard failed, falling back to vanilla", t);
			}
			return false;
		}
	}

	/** The width of every card, in GUI units: it never changes with the content (long lines are shortened), so the board always looks the same. */
	private static int W = 164;
	private static final int PAD_X = 7;
	private static final int PAD_Y = 5;
	private static final int GAP = 4;
	private static final int MARGIN = 6;

	/** One category: a title (null for the top card with the server name), its colour and its rows. */
	private record Card(String title, int rgb, List<BoardLayout.Row> rows) {
		int height() {
			int h = PAD_Y * 2 + (title == null ? 0 : 14);
			for (BoardLayout.Row r : rows) h += r.height();
			return h;
		}
	}

	/** Cuts the rows at each labelled heading: the top rows (server name, date, place) form the first card, every heading starts the next. */
	private static List<Card> cards(List<BoardLayout.Row> rows, GlassConfig cfg) {
		List<Card> out = new ArrayList<>();
		List<BoardLayout.Row> cur = new ArrayList<>();
		String title = null;
		List<BoardLayout.Row> footer = new ArrayList<>();
		for (BoardLayout.Row r : rows) {
			if (r.key().equals("footer")) {
				footer.add(r);
				continue;
			}
			if (r.kind() == BoardLayout.Kind.SEP && !r.a().isEmpty() && !r.a().equalsIgnoreCase("Tuning")) {
				if (!cur.isEmpty()) out.add(new Card(title, title == null ? cfg.accent : BoardTheme.color(title), cur));
				cur = new ArrayList<>();
				title = r.a();
				continue;
			}
			if (r.kind() == BoardLayout.Kind.SEP && r.a().isEmpty() && cur.isEmpty()) continue; // a divider needs something above it
			cur.add(r);
		}
		if (!cur.isEmpty()) out.add(new Card(title, title == null ? cfg.accent : BoardTheme.color(title), cur));
		if (!footer.isEmpty() && cfg.boardMode == 0) out.add(new Card(null, 0x8A94A6, footer));
		return distinct(cfg.boardMode == 2 ? compact(out) : cfg.boardMode == 1 ? balanced(out) : out);
	}

	/** No two cards on the board share a colour: a card whose hue is too close to an earlier one is turned away from it. Greys (other, footer) stay. */
	private static List<Card> distinct(List<Card> in) {
		List<Card> out = new ArrayList<>();
		List<Float> hues = new ArrayList<>();
		for (Card c : in) {
			int rgb = c.rgb();
			float[] hsb = java.awt.Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
			if (hsb[1] > 0.2f) {
				float hue = hsb[0];
				for (int tries = 0; tries < 12 && near(hue, hues); tries++) hue = (hue + 0.09f) % 1f;
				hues.add(hue);
				rgb = java.awt.Color.HSBtoRGB(hue, hsb[1], hsb[2]) & 0xFFFFFF;
			}
			out.add(new Card(c.title(), rgb, c.rows()));
		}
		return out;
	}

	private static boolean near(float hue, List<Float> others) {
		for (float o : others) {
			float d = Math.abs(hue - o);
			if (Math.min(d, 1f - d) < 0.07f) return true;
		}
		return false;
	}

	/**
	 * The compact board, modelled on a custom scoreboard: few lines, the good ones. One card holds the server / date / place and the wallet
	 * (purse, bits, ...) under a fine divider; then the one or two cards of what you are doing right now (mining, slayer, garden, dungeon, ...)
	 * with their main lines, and a slim card for a running event. Everything else (island, perks, account, mayor, session, forge, tab widgets,
	 * commissions - the commission HUD has those) is left out; the full board in the settings still shows it all.
	 */
	private static List<Card> compact(List<Card> all) {
		// the cards of an activity; everything else (island, perks, account, mayor, session, forge, tab widgets, ...) is not on the slim board
		java.util.Set<String> activity = java.util.Set.of("mining", "powder", "slayer", "garden", "foraging", "fishing", "combat", "rift", "the end", "spider's den",
				"kuudra", "crimson isle", "dungeon hub", "dungeon", "dungeons", "alerts");
		Card head = null;
		Card wallet = null;
		List<Card> rest = new ArrayList<>();
		Card events = null;
		for (Card c : all) {
			String t = c.title() == null ? "" : c.title().toLowerCase(Locale.ROOT);
			if (c.title() == null) head = c;
			else if (t.equals("wallet")) wallet = c;
			else if (t.equals("events")) events = c;
			else if (activity.contains(t)) rest.add(c);
		}
		List<Card> out = new ArrayList<>();
		if (head != null || wallet != null) {
			List<BoardLayout.Row> rows = new ArrayList<>();
			int hasHead = 0;
			if (head != null) for (BoardLayout.Row r : head.rows()) if (hasHead++ < 3 && !(r.kind() == BoardLayout.Kind.SEP && r.a().isEmpty())) rows.add(r);
			if (wallet != null) {
				int n = 0;
				if (!rows.isEmpty()) rows.add(BoardLayout.sep(""));
				for (BoardLayout.Row r : wallet.rows()) {
					if (r.kind() == BoardLayout.Kind.SEP || n >= 3) continue;
					rows.add(withoutHint(r));
					n++;
				}
			}
			out.add(new Card(null, head != null ? head.rgb() : wallet.rgb(), rows));
		}
		int taken = 0;
		for (Card c : rest) {
			if (taken >= 2) break;
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : c.rows()) {
				if (r.kind() == BoardLayout.Kind.SEP) continue;
				if (rows.size() < 4) rows.add(withoutHint(r));
			}
			if (!rows.isEmpty()) {
				out.add(new Card(c.title(), c.rgb(), rows));
				taken++;
			}
		}
		if (events != null) {
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : events.rows()) if (r.kind() != BoardLayout.Kind.SEP && rows.size() < 2) rows.add(withoutHint(r));
			if (!rows.isEmpty()) out.add(new Card(events.title(), events.rgb(), rows));
		}
		return out;
	}

	/**
	 * The balanced board (the default), between the full and the compact one: the server / date / place card with the wallet under it (no
	 * empty values like "0 / 0"), the one or two cards of what you are doing with all their lines (up to six), and the extras that matter
	 * while playing - forge, perks (cookie, power), events, mayor, alerts - each kept short. Island, session, bestiary, collection, daily
	 * quests and other tab widgets and the footer are left out; the full style still has them all.
	 */
	private static List<Card> balanced(List<Card> all) {
		java.util.Set<String> activity = java.util.Set.of("mining", "powder", "slayer", "garden", "foraging", "fishing", "combat", "rift", "the end", "spider's den",
				"kuudra", "crimson isle", "dungeon hub", "dungeon", "dungeons");
		java.util.Map<String, Integer> extras = new java.util.LinkedHashMap<>();
		extras.put("forge", 4);
		extras.put("perks", 2);
		extras.put("events", 3);
		extras.put("mayor", 2);
		extras.put("alerts", 3);
		Card head = null;
		Card wallet = null;
		List<Card> acts = new ArrayList<>();
		java.util.Map<String, Card> extra = new java.util.HashMap<>();
		for (Card c : all) {
			String t = c.title() == null ? "" : c.title().toLowerCase(Locale.ROOT);
			if (c.title() == null) head = c;
			else if (t.equals("wallet")) wallet = c;
			else if (activity.contains(t)) acts.add(c);
			else if (extras.containsKey(t)) extra.put(t, c);
		}
		List<Card> out = new ArrayList<>();
		if (head != null || wallet != null) {
			List<BoardLayout.Row> rows = new ArrayList<>();
			if (head != null) for (BoardLayout.Row r : head.rows()) if (rows.size() < 3 && !(r.kind() == BoardLayout.Kind.SEP && r.a().isEmpty())) rows.add(r);
			if (wallet != null) {
				int n = 0;
				boolean sep = false;
				for (BoardLayout.Row r : wallet.rows()) {
					if (r.kind() == BoardLayout.Kind.SEP || n >= 3) continue;
					if (r.kind() == BoardLayout.Kind.KV && r.b().strip().matches("0( ?/ ?0)?")) continue; // nothing to show
					if (!sep && !rows.isEmpty()) {
						rows.add(BoardLayout.sep(""));
						sep = true;
					}
					rows.add(r);
					n++;
				}
			}
			out.add(new Card(null, head != null ? head.rgb() : wallet.rgb(), rows));
		}
		int taken = 0;
		for (Card c : acts) {
			if (taken >= 2) break;
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : c.rows()) if (rows.size() < 6 && !(r.kind() == BoardLayout.Kind.SEP && r.a().isEmpty())) rows.add(r);
			if (!rows.isEmpty()) {
				out.add(new Card(c.title(), c.rgb(), rows));
				taken++;
			}
		}
		for (java.util.Map.Entry<String, Integer> e : extras.entrySet()) {
			Card c = extra.get(e.getKey());
			if (c == null) continue;
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : c.rows()) if (r.kind() != BoardLayout.Kind.SEP && rows.size() < e.getValue()) rows.add(r);
			if (!rows.isEmpty()) out.add(new Card(c.title(), c.rgb(), rows));
		}
		return out;
	}

	/** Hints such as "last seen" or "cd 4m" take room the short card does not have; dimmed values already say it. */
	private static BoardLayout.Row withoutHint(BoardLayout.Row r) {
		return r.kind() == BoardLayout.Kind.KV && !r.gain().isEmpty() ? new BoardLayout.Row(r.kind(), r.key(), r.a(), r.b(), r.color(), r.frac(), r.num(), "") : r;
	}

	private static void draw(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<BoardLayout.Row> rows) {
		anim.frame();
		long now = System.currentTimeMillis();
		float open = anim.toward("board", true);
		float s = cfg.boardScale * (cfg.boardCompact ? 0.8f : 1f); // the one size setting: it never changes with what is on the board
		W = cfg.boardCompact ? 150 : 148;
		int gw = Math.round(g.guiWidth() / s);
		int gh = Math.round(g.guiHeight() / s);
		boolean slim = cfg.boardCompact;
		// slim: one column that never reaches the top or the bottom of the screen (the chat sits below it)
		int maxH = slim ? Math.round(gh * 0.52f) : Math.round(gh * 0.80f); // never from the top to the bottom of the screen: a taller board continues in a second column
		// nothing is dropped when the board is tall: it just continues in another column (as many as the screen is wide enough for)
		int maxCols = slim ? 1 : Math.max(1, Math.min(4, (gw - 2 * MARGIN + GAP) / (W + GAP)));

		// cards go top to bottom; when a column is full the next card starts a new one (up to three), the last cards are dropped after that
		List<Card> cards = cards(rows, cfg);
		List<List<Card>> cols = new ArrayList<>();
		List<Integer> colH = new ArrayList<>();
		List<Card> col = new ArrayList<>();
		int h = 0;
		for (Card c : cards) {
			int ch = c.height();
			if (!col.isEmpty() && h + GAP + ch > maxH) {
				cols.add(col);
				colH.add(h);
				if (cols.size() >= maxCols) {
					col = null;
					break;
				}
				col = new ArrayList<>();
				h = 0;
			}
			if (!col.isEmpty()) h += GAP;
			col.add(c);
			h += ch;
		}
		if (col != null && !col.isEmpty()) {
			cols.add(col);
			colH.add(h);
		}
		int tallest = 0;
		for (int ch : colH) tallest = Math.max(tallest, ch);

		boolean right = cfg.boardAnchor <= 1;
		boolean middle = cfg.boardAnchor % 2 == 0;
		int y0 = middle ? Math.max(MARGIN, (Math.round(gh * (slim ? 0.9f : 1f)) - tallest) / 2) : MARGIN + 4;

		int totalW = cols.size() * W + Math.max(0, cols.size() - 1) * GAP;
		int bx = right ? gw - MARGIN - totalW : MARGIN;
		dev.skyglass.hud.HudLayout.begin(g, "board", bx * s, y0 * s, totalW * s, tallest * s);
		g.pose().pushMatrix();
		try {
			g.pose().scale(s, s);
			for (int ci = 0; ci < cols.size(); ci++) {
				int x = right ? gw - MARGIN - W - ci * (W + GAP) : MARGIN + ci * (W + GAP);
				int y = y0;
				for (Card c : cols.get(ci)) {
					float ca = Math.min(open, anim.toward("c:" + (c.title() == null ? "head" : c.title()), true));
					drawCard(g, font, cfg, c, x, y, ca, now);
					y += c.height() + GAP;
				}
			}
		} finally {
			g.pose().popMatrix();
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	/** One category card: glass body, a border in the category's colour, the category as a small pill, then its rows. */
	private static void drawCard(GuiGraphicsExtractor g, Font font, GlassConfig cfg, Card c, int x, int y, float open, long now) {
		int h = c.height();
		int rr = cfg.cornerRadius;
		int rgb = c.rgb();
		int a = Math.round(255 * Math.min(0.85f, 0.16f + dev.skyglass.gui.Theme.opacity() * 0.7f) * open); // see-through glass: the world shows through the coloured cards
		// every card in its category's colour, as the theme draws it (tinted glass, a gold-framed night-blue card, a line, a block)
		dev.skyglass.gui.Theme.colorCard(g, x, y, W, h, rr, rgb, open, a);

		int lx = x + PAD_X;
		int rx = x + W - PAD_X;
		int iw = W - PAD_X * 2;
		int cy = y + PAD_Y;
		if (c.title() != null) {
			String t = Glass.ellipsize(font, c.title(), iw - 14);
			int tw = font.width(t);
			dev.skyglass.gui.Theme.titlePill(g, lx - 2, cy, tw + 10, 11, rgb, open);
			Glass.text(g, font, t, lx + 3, cy + 2, col(dev.skyglass.gui.Theme.titleColor(rgb), open));
			if (lx + tw + 12 < rx) g.fill(lx + tw + 12, cy + 5, rx, cy + 6, Glass.mulAlpha(Glass.argb(0x38, rgb), open));
			cy += 14;
		}
		for (BoardLayout.Row r : c.rows()) {
			float ra = Math.min(open, anim.toward("r:" + r.key(), true));
			drawRow(g, font, cfg, r, lx, rx, iw, cy, ra, now);
			cy += r.height();
		}
	}

	private static void fitText(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxW, int color) {
		int w = font.width(s);
		if (w <= maxW) {
			Glass.text(g, font, s, x, y, color);
			return;
		}
		float sc = Math.max(0.78f, maxW / (float) w);
		String t = sc * w > maxW ? Glass.ellipsize(font, s, Math.round(maxW / sc)) : s;
		Glass.textScaled(g, font, t, x, y + Math.round(9 * (1f - sc) / 2f), sc, color);
	}

	private static int col(int rgb, float a) {
		return Glass.mulAlpha(0xFF000000 | (rgb & 0xFFFFFF), a);
	}

	private static void drawRow(GuiGraphicsExtractor g, Font font, GlassConfig cfg, BoardLayout.Row r, int lx, int rx, int iw, int cy, float ra, long now) {
		int dim = 0xB8C4D6;
		switch (r.kind()) {
			case HEAD -> {
				Glass.round(g, lx, cy + 2, 3, 10, 1, col(cfg.accent, ra));
				Glass.text(g, font, Glass.ellipsize(font, r.a(), iw - 12), lx + 7, cy + 3, col(0xFFFFFF, ra));
				if (!r.b().isEmpty()) Glass.text(g, font, r.b(), rx - font.width(r.b()), cy + 3, Glass.mulAlpha(Glass.argb(0xA0, dim), ra));
				g.fill(lx, cy + 13, rx, cy + 14, Glass.mulAlpha(0x22FFFFFF, ra));
			}
			case DATE -> {
				if (!r.a().isEmpty()) {
					// the time keeps its room; a long date ("Late Autumn 14th") loses its Early / Mid / Late first, then is shortened
					int avail = iw - font.width(r.b()) - 6;
					String d = r.a();
					if (font.width(d) > avail) d = d.replaceFirst("^(Early|Mid|Late) ", "");
					Glass.text(g, font, Glass.ellipsize(font, d, avail), lx, cy + 1, Glass.mulAlpha(Glass.argb(0xC8, dim), ra));
				}
				if (!r.b().isEmpty()) Glass.text(g, font, r.b(), rx - font.width(r.b()), cy + 1, col(0xFFE7B0, ra));
			}
			case LOC -> Glass.text(g, font, Glass.ellipsize(font, r.a(), iw), lx, cy + 2, col(Glass.lighten(cfg.accent, 0.35f), ra));
			case SEP -> {
				if (r.a().isEmpty()) {
					g.fill(lx, cy + 2, rx, cy + 3, Glass.mulAlpha(0x1CFFFFFF, ra));
				} else {
					Glass.text(g, font, r.a(), lx, cy + 1, Glass.mulAlpha(Glass.argb(0x98, dim), ra));
					g.fill(lx + font.width(r.a()) + 4, cy + 5, rx, cy + 6, Glass.mulAlpha(0x1CFFFFFF, ra));
				}
			}
			case KV -> drawKv(g, font, cfg, r, lx, rx, iw, cy, ra, now);
			case TEXT -> fitText(g, font, r.a(), lx, cy + 1, iw, col(r.color(), ra));
			case BAR -> {
				Glass.text(g, font, Glass.ellipsize(font, r.a(), iw - font.width(r.b()) - 8), lx, cy + 1, Glass.mulAlpha(Glass.argb(0xD0, dim), ra));
				Glass.text(g, font, r.b(), rx - font.width(r.b()), cy + 1, col(0xFFFFFF, ra));
				Glass.round(g, lx, cy + 11, iw, 4, 2, Glass.mulAlpha(0x2EFFFFFF, ra));
				int fw = Math.max(4, Math.round(iw * r.frac()));
				Glass.round(g, lx, cy + 11, fw, 4, 2, col(Glass.lighten(r.color(), 0.18f), ra), col(r.color(), ra));
			}
		}
	}

	private static void drawKv(GuiGraphicsExtractor g, Font font, GlassConfig cfg, BoardLayout.Row r, int lx, int rx, int iw, int cy, float ra, long now) {
		int hw = r.gain().isEmpty() ? 0 : font.width(r.gain()) + 6;
		// a line that is too wide gets a little smaller (down to 78 %) before anything is cut off
		int need = font.width(r.a()) + font.width(r.b()) + 8 + hw;
		float sc = need <= iw ? 1f : Math.max(0.78f, iw / (float) need);
		if (sc < 1f) {
			int vc2 = r.color();
			int ty = cy + 1 + Math.round(9 * (1f - sc) / 2f);
			float kw = font.width(r.a()) * sc;
			String v2 = r.b();
			float vw2 = font.width(v2) * sc;
			float room = iw - kw - 5 - hw * sc;
			if (vw2 > room) {
				v2 = Glass.ellipsize(font, v2, Math.round(room / sc));
				vw2 = font.width(v2) * sc;
			}
			Glass.textScaled(g, font, r.a(), lx, ty, sc, Glass.mulAlpha(Glass.argb(0xC8, 0xB8C4D6), ra));
			Glass.textScaled(g, font, v2, rx - vw2, ty, sc, col(vc2, ra));
			if (hw > 0) Glass.textScaled(g, font, r.gain(), rx - vw2 - (hw - 6) * sc - 6 * sc, ty, sc, Glass.mulAlpha(Glass.argb(0x9A, 0x8A94A6), ra));
			return;
		}
		Glass.text(g, font, r.a(), lx, cy + 1, Glass.mulAlpha(Glass.argb(0xC8, 0xB8C4D6), ra));
		String value = Glass.ellipsize(font, r.b(), iw - font.width(r.a()) - 8 - hw);
		int vw = font.width(value);
		int vc = r.color();
		Pop p = null;
		if (cfg.boardGains && !Double.isNaN(r.num()) && (r.key().startsWith("stat:") || r.key().startsWith("ess:"))) {
			p = pops.computeIfAbsent(r.key(), k -> new Pop());
			if (!Double.isNaN(p.last) && r.num() != p.last) {
				double d = r.num() - p.last;
				p.delta = (now - p.at < 1500 && Math.signum(p.delta) == Math.signum(d)) ? p.delta + d : d;
				p.at = now;
			}
			p.last = r.num();
			long age = now - p.at;
			if (p.at > 0 && age < 450) vc = Glass.lerp(0xFF000000 | vc, 0xFFFFFFFF, (1f - age / 450f) * 0.85f) & 0xFFFFFF;
		}
		Glass.text(g, font, value, rx - vw, cy + 1, col(vc, ra));
		if (hw > 0) Glass.text(g, font, r.gain(), rx - vw - hw, cy + 1, Glass.mulAlpha(Glass.argb(0x9A, 0x8A94A6), ra));
		if (p != null && p.at > 0 && p.delta != 0) {
			long age = now - p.at;
			if (age < 2200) {
				float t = age / 2200f;
				String txt = (p.delta > 0 ? "+" : "-") + String.format(Locale.ROOT, "%,d", Math.round(Math.abs(p.delta)));
				int px = rx - vw - hw - 5 - font.width(txt);
				if (px > lx + font.width(r.a()) + 4) {
					int rise = Math.round(2.5f * Anim.easeOut(Math.min(1f, age / 300f)));
					Glass.text(g, font, txt, px, cy + 1 - rise, Glass.mulAlpha(0xFF000000 | (p.delta > 0 ? 0x6BE68A : 0xFF6A5C), ra * (1f - t * t)));
				}
			}
		}
	}
}
