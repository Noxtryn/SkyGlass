package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Decides what the panel shows (from the parsed data and the settings) as a list of rows; drawing is {@link BoardOverlay}'s job. */
final class BoardLayout {
	private BoardLayout() {
	}

	enum Kind { HEAD, DATE, LOC, SEP, KV, TEXT, BAR }

	/**
	 * One row. HEAD: a = title, b = lobby code. DATE: a = SkyBlock date, b = time. LOC: a = location with its symbol.
	 * SEP: a = optional small heading. KV: a = label, b = value, color, num = the value as number (NaN if none), gain = what the server printed.
	 * TEXT: a, color. BAR: a = left text, b = right text, frac, color.
	 */
	record Row(Kind kind, String key, String a, String b, int color, float frac, double num, String gain) {
		int height() {
			return switch (kind) {
				case HEAD -> 14;
				case DATE -> 11;
				case LOC -> 12;
				case SEP -> a.isEmpty() ? 5 : 11;
				case BAR -> 16;
				default -> 10;
			};
		}

		int minWidth(Font font) {
			return switch (kind) {
				case HEAD -> 10 + font.width(a) + (b.isEmpty() ? 0 : 14 + font.width(b));
				case DATE -> font.width(a) + (b.isEmpty() || a.isEmpty() ? 0 : 14) + font.width(b);
				case LOC -> font.width(a);
				case SEP -> font.width(a) + 12;
				case KV -> font.width(a) + 14 + font.width(b) + (gain.isEmpty() ? 0 : 6 + font.width(gain));
				case TEXT -> Math.min(190, font.width(a));
				case BAR -> Math.min(190, font.width(a) + 10 + font.width(b));
			};
		}
	}

	static Row sep(String label) {
		return new Row(Kind.SEP, "sep:" + label, label, "", 0, 0, Double.NaN, "");
	}

	/** KV row; {@code hint} is a dim note between label and value (a rate, a time). */
	static Row kv(String key, String label, String value, int color, String hint) {
		return new Row(Kind.KV, key, label, value, color, 0, BoardParser.number(value), hint == null ? "" : hint);
	}

	static Row bar(String key, String left, String right, float frac, int color) {
		return new Row(Kind.BAR, key, left, right, color, Math.max(0f, Math.min(1f, frac)), Double.NaN, "");
	}

	static Row text(String key, String s, int color) {
		return new Row(Kind.TEXT, key, s, "", color, 0, Double.NaN, "");
	}

	static List<Row> build(BoardState st, TabInfo tab, Mayor.Info mayor, GlassConfig cfg) {
		List<Row> rows = new ArrayList<>();
		String title = st.title.isEmpty() ? "SkyBlock" : st.title;
		rows.add(new Row(Kind.HEAD, "head", title, cfg.boardLobby ? st.lobby : "", 0, 0, Double.NaN, ""));

		if (cfg.boardTimePlace) {
			String time = st.time;
			if (!st.skyblockDate.isEmpty() || !time.isEmpty()) rows.add(new Row(Kind.DATE, "date", st.skyblockDate, time, 0, 0, Double.NaN, ""));
			if (!st.location.isEmpty()) rows.add(new Row(Kind.LOC, "loc", (st.locationIcon.isEmpty() ? "" : st.locationIcon + " ") + st.location, "", 0, 0, Double.NaN, ""));
		}

		Island isl = BoardModules.island(st, tab);
		java.util.Set<String> used = new java.util.HashSet<>();
		// every module is one category: it starts with its own heading (a module that has none gets the name given here), the overlay draws a card for each
		boolean miningHere = cfg.boardMining && isl.advancedMining();
		// the island card also holds what used to be the separate "Account" card (SkyBlock level, pet, essence)
		section(rows, "Island", r -> {
			BoardInfo.island(r, used, st, tab, isl, cfg);
			if (cfg.boardTabInfo && tab != null) addTab(r, tab, st.essence.isEmpty());
		});
		if (dev.skyglass.config.GlassConfig.get().boardAlerts) section(rows, "Alerts", BoardModules::alerts); // off by default: titles and chat say it
		section(rows, "Wallet", r -> BoardModules.currencies(r, used, st, tab, cfg, !miningHere));
		section(rows, "Perks", r -> BoardInfo.perks(r, used, st, tab, cfg));
		section(rows, "Mining", r -> BoardModules.mining(r, used, st, tab, isl, cfg));
		section(rows, "Slayer", r -> BoardModules.slayer(r, st, cfg));
		section(rows, "Garden", r -> BoardModules.garden(r, used, st, tab, isl, cfg));
		section(rows, "Foraging", r -> BoardModules.foraging(r, used, st, tab, isl, cfg));
		section(rows, "Fishing", r -> BoardModules.fishing(r, tab, isl, cfg));
		section(rows, "Combat", r -> BoardModules.combat(r, used, st, tab, isl, cfg));
		section(rows, "Rift", r -> BoardModules.rift(r, used, st, tab, isl, cfg));
		section(rows, "Events", r -> BoardEvents.add(r, used, st, tab, isl, cfg));
		section(rows, "Skill", r -> BoardModules.skill(r, cfg));
		section(rows, "Mayor", r -> BoardInfo.mayor(r, mayor, cfg));
		// everything else that is switched on in /tab on this island (widgets no module above asked for), without the ones nobody needs,
		// merged into one card
		if (cfg.boardTabInfo && tab != null) section(rows, "Info", r -> leftovers(r, tab, st, cfg));
		if (cfg.boardOther) {
			if (!st.objective.isEmpty()) {
				rows.add(sep("Objective"));
				int n = 0;
				for (String o : st.objective) {
					if (n++ >= 5) break;
					rows.add(text("obj:" + o, o, colorOr(o, 0xE4EAF4)));
				}
			}
			List<String> rest = new ArrayList<>();
			for (String x : st.extras) if (!used.contains(x)) rest.add(x);
			if (!rest.isEmpty()) {
				rows.add(sep("Other"));
				int n = 0;
				for (String x : rest) {
					if (n++ >= 10) break;
					rows.add(text("x:" + x, x, colorOr(x, 0xE4EAF4)));
				}
			}
		}
		BoardModules.session(rows, cfg);
		BoardInfo.footer(rows, st, cfg);
		tidy(rows);
		return rows;
	}

	/** Runs one module into its own list and gives it a heading: its own if it starts with one, else the name given here. */
	private static void section(List<Row> rows, String name, java.util.function.Consumer<List<Row>> fill) {
		List<Row> tmp = new ArrayList<>();
		fill.accept(tmp);
		if (tmp.isEmpty()) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("board." + name);
		if (tmp.get(0).kind() == Kind.SEP) {
			if (tmp.get(0).a().isEmpty()) tmp.set(0, sep(name));
		} else {
			tmp.add(0, sep(name));
		}
		rows.addAll(tmp);
	}

	/** A separator with nothing behind it (a module that had no data, or the end of the board) is not shown. */
	private static void tidy(List<Row> rows) {
		for (int i = rows.size() - 1; i >= 0; i--) {
			if (rows.get(i).kind() != Kind.SEP) continue;
			if (i + 1 >= rows.size() || rows.get(i + 1).kind() == Kind.SEP) rows.remove(i);
		}
	}

	private static void addTab(List<Row> rows, TabInfo tab, boolean withEssence) {
		List<Row> t = new ArrayList<>();
		String lvl = tab.get("sb level");
		if (lvl != null) t.add(kv("tab:level", "Level", lvl, 0x6BE68A, ""));
		String pet = tab.widget("pet");
		if (pet != null) t.add(kv("tab:pet", "Pet", pet, 0xFF9BE8, ""));
		for (String line : withEssence ? tab.section("essence") : List.<String>of()) {
			int c = line.indexOf(':');
			if (c <= 0) continue;
			String name = line.substring(0, c).trim();
			if (!name.toLowerCase(Locale.ROOT).contains("essence")) name += " Essence";
			t.add(kv("tab:ess:" + name, name, line.substring(c + 1).trim(), 0xD9A8FF, ""));
		}
		if (t.isEmpty()) return;
		rows.add(sep(""));
		rows.addAll(t);
	}

	/** Tab widgets that never get a card: the player list itself, what has a HUD of its own, and what is not worth the room. */
	private static final java.util.Set<String> HIDDEN = java.util.Set.of("players", "commissions", "crystals", "party", "visitors", "info", "server", "area",
			"profile", "gems", "island", "events", "dungeons", "stats", "skills", "pet", "fairy souls", "garden", "rift");

	private static final java.util.regex.Pattern PLAYER_LINE = java.util.regex.Pattern.compile("^(\\[\\d+\\]\\s.*|\\(\\d+\\)|\\d+ players?.*|and \\d+ other players.*)$");

	private static boolean playerLike(TabInfo.Widget w) {
		int n = 0;
		for (String l : w.lines()) if (PLAYER_LINE.matcher(l.strip()).matches()) n++;
		return n >= 2 && n * 2 >= w.lines().size();
	}

	/** One card for the remaining tab widgets (Daily Quests, Bestiary, Collection, ...): a small heading per widget, at most four lines each. */
	private static void leftovers(List<Row> rows, TabInfo tab, BoardState st, GlassConfig cfg) {
		int total = 0;
		for (TabInfo.Widget w : new ArrayList<>(tab.widgets.values())) {
			String nm = w.name();
			if (nm.isEmpty() || tab.touched.contains(nm) || HIDDEN.contains(nm) || nm.startsWith("players") || nm.endsWith(" beacon")) continue;
			if (playerLike(w) || (w.value().isEmpty() && w.lines().isEmpty())) continue;
			if (total >= 14) break;
			List<Row> part = new ArrayList<>();
			widgetRows(part, tab, w);
			if (part.isEmpty()) continue;
			rows.add(sep(titleCase(nm)));
			total++;
			for (Row r : part) {
				if (total >= 14) break;
				rows.add(r);
				total++;
			}
		}
	}

	private static String titleCase(String s) {
		StringBuilder sb = new StringBuilder();
		boolean up = true;
		for (char ch : s.toCharArray()) {
			sb.append(up ? Character.toUpperCase(ch) : ch);
			up = ch == ' ' || ch == '-' || ch == '/';
		}
		return sb.toString().replaceAll("\\s*\\(\\d+\\)$", "").strip();
	}

	/** A tab widget as rows: "Key: value" lines as pairs (keys a module has already shown are left out), the rest as text; at most nine lines. */
	private static void widgetRows(List<Row> rows, TabInfo tab, TabInfo.Widget w) {
		int n = 0;
		if (!w.value().isEmpty()) {
			rows.add(text("w:" + w.name() + ":v", w.value(), 0xE4EAF4));
			n++;
		}
		for (String l : w.lines()) {
			if (n >= 4) break;
			int c = l.indexOf(':');
			if (c > 0 && c < 32) {
				String k = l.substring(0, c).trim();
				String v = l.substring(c + 1).trim();
				if (tab.touched.contains(k.toLowerCase(Locale.ROOT))) continue;
				rows.add(v.isEmpty() ? text("w:" + w.name() + ":" + k, k, 0xE4EAF4) : kv("w:" + w.name() + ":" + k, k, v, 0xE4EAF4, ""));
			} else {
				rows.add(text("w:" + w.name() + ":" + l, l, 0xE4EAF4));
			}
			n++;
		}
	}

	private static int colorOr(String line, int fallback) {
		int c = BoardReader.colorOf(line);
		return c < 0 || c == 0xFFFFFF ? fallback : c;
	}

	private static String fmt(double v) {
		return String.format(Locale.ROOT, "%,d", Math.round(v));
	}
}
