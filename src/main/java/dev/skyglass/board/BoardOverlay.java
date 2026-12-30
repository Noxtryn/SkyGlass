package dev.skyglass.board;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Select the visible categories for each style. Both themes share the same measured layout. */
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
			BoardPanel.draw(g, font, cfg, rows);
		} finally {
			dev.skyglass.gui.Theme.hud = false;
		}
	}

	/** One category: a title (null for the top card with the server name), and its rows. */
	record Card(String title, List<BoardLayout.Row> rows) {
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
				if (!cur.isEmpty()) out.add(new Card(title, cur));
				cur = new ArrayList<>();
				title = r.a();
				continue;
			}
			if (r.kind() == BoardLayout.Kind.SEP && r.a().isEmpty() && cur.isEmpty()) continue; // a divider needs something above it
			cur.add(r);
		}
		if (!cur.isEmpty()) out.add(new Card(title, cur));
		if (!footer.isEmpty() && cfg.boardMode == 0) out.add(new Card(null, footer));
		return cfg.boardMode == 2 ? compact(out) : cfg.boardMode == 1 ? balanced(out) : out;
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
			out.add(new Card(null, rows));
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
				out.add(new Card(c.title(), rows));
				taken++;
			}
		}
		if (events != null) {
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : events.rows()) if (r.kind() != BoardLayout.Kind.SEP && rows.size() < 2) rows.add(withoutHint(r));
			if (!rows.isEmpty()) out.add(new Card(events.title(), rows));
		}
		return out;
	}

	/**
	 * The balanced board (the default), between the full and the compact one: the server / date / place card with the wallet under it (no
	 * empty values like "0 / 0"), the one or two cards of what you are doing with all their lines (up to six), and the extras that matter
	 * while playing - forge, perks (cookie, power), events, the mayor, alerts - each kept short. Island, session, bestiary, collection, daily
	 * quests and other tab widgets and the footer are left out; the full style still has them all.
	 */
	private static List<Card> balanced(List<Card> all) {
		java.util.Set<String> activity = java.util.Set.of("mining", "powder", "slayer", "garden", "foraging", "fishing", "combat", "rift", "the end", "spider's den",
				"kuudra", "crimson isle", "dungeon hub", "dungeon", "dungeons");
		java.util.Map<String, Integer> extras = new java.util.LinkedHashMap<>();
		extras.put("forge", 4);
		extras.put("perks", 2);
		extras.put("events", 3);
		extras.put("mayor", 1);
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
			out.add(new Card(null, rows));
		}
		int taken = 0;
		for (Card c : acts) {
			if (taken >= 2) break;
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : c.rows()) if (rows.size() < 6 && !(r.kind() == BoardLayout.Kind.SEP && r.a().isEmpty())) rows.add(r);
			if (!rows.isEmpty()) {
				out.add(new Card(c.title(), rows));
				taken++;
			}
		}
		for (java.util.Map.Entry<String, Integer> e : extras.entrySet()) {
			Card c = extra.get(e.getKey());
			if (c == null) continue;
			List<BoardLayout.Row> rows = new ArrayList<>();
			for (BoardLayout.Row r : c.rows()) if (r.kind() != BoardLayout.Kind.SEP && rows.size() < e.getValue()) rows.add(r);
			if (!rows.isEmpty()) out.add(new Card(c.title(), rows));
		}
		return out;
	}

	/** Hints such as "last seen" or "cd 4m" take room the short card does not have; dimmed values already say it. */
	private static BoardLayout.Row withoutHint(BoardLayout.Row r) {
		return r.kind() == BoardLayout.Kind.KV && !r.gain().isEmpty() ? new BoardLayout.Row(r.kind(), r.key(), r.a(), r.b(), r.color(), r.frac(), r.num(), "") : r;
	}
}
