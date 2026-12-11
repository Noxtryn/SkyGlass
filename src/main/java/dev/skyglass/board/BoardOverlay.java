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
 * The scoreboard: replaces vanilla's sidebar while it is on a SkyBlock board (or always, by setting). The rows are the ones
 * {@link BoardLayout} picks; here they are put into categories, as many as the chosen style has (Full, Balanced, Compact). In Glassy
 * {@link BoardPanel} draws them; in Classic ({@link #drawPlain}) it is a custom scoreboard (11.12.2026): one rounded field, the title in
 * the middle, plain lines such as "Purse: 59,439,100", the categories apart by an empty line.
 */
public final class BoardOverlay {
	private BoardOverlay() {
	}

	private static boolean warned;

	private static List<BoardLayout.Row> rowsCache;
	private static long rowsAt;
	private static BoardState rowsState;

	/** Forget animation state (after switching demos, or when the board went away). */
	public static void reset() {
		rowsCache = null;
		BoardPanel.reset();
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
				BoardPanel.closed();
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
			paint(g, mc.font, cfg, rowsCache);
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

	/** The rows in the theme in use (look/LookTest paints them without the game). */
	static void paint(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<BoardLayout.Row> rows) {
		dev.skyglass.gui.Theme.hud = true;
		try {
			if (dev.skyglass.gui.Theme.classic()) drawPlain(g, font, cfg, rows);
			else BoardPanel.draw(g, font, cfg, rows);
		} finally {
			dev.skyglass.gui.Theme.hud = false;
		}
	}

	/** One category: a title (null for the top card with the server name), its colour and its rows. */
	record Card(String title, int rgb, List<BoardLayout.Row> rows) {
	}

	/** Cuts the rows at each labelled heading: the top rows (server name, date, place) form the first card, every heading starts the next. */
	static List<Card> cards(List<BoardLayout.Row> rows, GlassConfig cfg) {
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

	/**
	 * No two categories on the board share a colour ({@link BoardTheme#spread}): the ones every board knows keep theirs, one that only a tab
	 * widget names gives way. The head has the accent, whatever it is.
	 */
	private static List<Card> distinct(List<Card> in) {
		List<Integer> order = new ArrayList<>();
		for (boolean known : new boolean[] {true, false}) {
			for (int i = 0; i < in.size(); i++) if (in.get(i).title() != null && BoardTheme.known(in.get(i).title()) == known) order.add(i);
		}
		int[] rgb = order.stream().mapToInt(i -> in.get(i).rgb()).toArray();
		BoardTheme.spread(rgb);
		List<Card> out = new ArrayList<>(in);
		for (int k = 0; k < rgb.length; k++) {
			Card c = in.get(order.get(k));
			out.set(order.get(k), new Card(c.title(), rgb[k], c.rows()));
		}
		return out;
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

	// ------------------------------------------------------------------------------------------------ Classic

	/**
	 * A line of the plain board; {@code text} null: a gap. {@code center}: the title, the lobby line and the footer stand in the middle.
	 * (11.12.2026, the owner's wish: Classic's board in the way of a custom scoreboard - one rounded field with a fine edge, the title in
	 * the middle, plain "Purse: 59,439,100" lines in the game's colours, groups only apart by an empty line, the footer at the bottom.)
	 */
	private record Plain(net.minecraft.network.chat.Component text, int h, boolean center) {
	}

	private static List<BoardLayout.Row> plainFor;
	private static final int MARGIN = 6, PAD = 4, LINE = 10;
	private static List<Plain> plain = List.of();
	private static int plainW;

	private static net.minecraft.network.chat.MutableComponent part(String s, int rgb) {
		return net.minecraft.network.chat.Component.literal(s).withColor(rgb & 0xFFFFFF);
	}

	/** A colour as strong as the game's own; a grey hint stays grey, a nearly white value is white. */
	private static int strong(int rgb) {
		int hi = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255)), lo = Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255));
		return hi - lo >= 40 ? dev.skyglass.gui.Theme.vivid(rgb) : hi > 200 ? 0xFFFFFF : 0x9C9C9C;
	}

	/** The rows as plain lines: title and lobby in the middle, every category after an empty line, "label: value (what came in)". */
	private static List<Plain> plain(List<Card> cards) {
		List<Plain> out = new ArrayList<>();
		for (Card c : cards) {
			boolean footer = !c.rows().isEmpty() && c.rows().get(0).key().equals("footer");
			if (!out.isEmpty()) out.add(new Plain(null, LINE - 3, false));
			for (BoardLayout.Row r : c.rows()) {
				switch (r.kind()) {
					case HEAD -> {
						out.add(new Plain(part(r.a(), 0xFFFF55).withStyle(net.minecraft.ChatFormatting.BOLD), LINE + 2, true));
						if (!r.b().isEmpty()) out.add(new Plain(part(r.b(), 0x8C8C8C), LINE, true));
					}
					case DATE -> out.add(new Plain(part(r.a() + (r.a().isEmpty() ? "" : " "), 0xFFFFFF).append(part(r.b(), 0xC9C9C9)), LINE, false));
					case LOC -> out.add(new Plain(part(r.a(), 0x55FF55), LINE, false));
					case SEP -> {
						if (r.a().isEmpty() && !out.isEmpty() && out.get(out.size() - 1).text() != null) out.add(new Plain(null, LINE - 3, false));
					}
					case KV -> out.add(new Plain(part(r.a() + ": ", 0xFFFFFF).append(part(r.b(), strong(r.color())))
							.append(r.gain().isEmpty() ? net.minecraft.network.chat.Component.empty() : part(" (" + r.gain() + ")", 0x8C8C8C)), LINE, false));
					case TEXT -> out.add(new Plain(part(r.a(), footer ? 0xFFFF55 : strong(r.color())), LINE, footer));
					case BAR -> out.add(new Plain(part(r.a() + (r.b().isEmpty() ? "" : ": "), 0xFFFFFF).append(part(r.b(), strong(r.color()))), LINE, false));
				}
			}
		}
		while (!out.isEmpty() && out.get(out.size() - 1).text() == null) out.remove(out.size() - 1);
		return out;
	}

	/** The board in Classic: one rounded, see-through field with a fine edge in the accent, as wide as its longest line. */
	private static void drawPlain(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<BoardLayout.Row> rows) {
		float s = cfg.boardScale * (cfg.boardCompact ? 0.8f : 1f);
		int gw = Math.round(g.guiWidth() / s), gh = Math.round(g.guiHeight() / s);
		if (plainFor != rows) {
			plainFor = rows;
			List<Plain> all = plain(cards(rows, cfg));
			int h = 0, w = 70;
			plain = new ArrayList<>();
			for (Plain p : all) { // never from the top to the bottom of the screen
				if (h + p.h() > gh * 0.86f) break;
				plain.add(p);
				h += p.h();
				if (p.text() != null) w = Math.max(w, font.width(p.text()));
			}
			plainW = Math.min(w, gw / 3);
		}
		if (plain.isEmpty()) return;
		int h = PAD * 2 - 1;
		for (Plain p : plain) h += p.h();
		int w = plainW + PAD * 2;
		int x = cfg.boardAnchor <= 1 ? gw - w - 2 : 2, y = cfg.boardAnchor % 2 == 0 ? Math.max(MARGIN, (gh - h) / 2) : MARGIN + 4;
		dev.skyglass.hud.HudLayout.begin(g, "board", x * s, y * s, w * s, h * s);
		g.pose().pushMatrix();
		try {
			g.pose().scale(s, s);
			Glass.flat(g, x, y, w, h, 4f, 0x78000000, 0x40000000 | (cfg.accent & 0xFFFFFF), 1f);
			g.enableScissor(x, y, x + w, y + h);
			int ly = y + PAD;
			for (Plain p : plain) {
				if (p.text() != null) g.text(font, p.text(), p.center() ? x + (w - font.width(p.text())) / 2 : x + PAD, ly, 0xFFFFFFFF, true);
				ly += p.h();
			}
			g.disableScissor();
		} finally {
			g.pose().popMatrix();
			dev.skyglass.hud.HudLayout.end(g);
		}
	}
}
