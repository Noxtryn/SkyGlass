package dev.skyglass.board;

import dev.skyglass.board.BoardLayout.Row;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The "general" lines every SkyBlock board has regardless of where you are: island name, players, guests, profile type, bank,
 * soulflow, cookie buff, quiver, power, tuning, party, mayor with its countdown and the footer. Same set of facts as SkyHanni's
 * Custom Scoreboard; the look is SkyGlass's own.
 */
final class BoardInfo {
	private BoardInfo() {
	}

	private static final int DIM = 0x8A94A6;
	private static final int TEXT = 0xE4EAF4;
	private static final int WARN = 0xFFD76B;
	private static final int BAD = 0xFF6A5C;

	private static final Pattern GUESTS = Pattern.compile("✌\\s*\\((\\d+)/(\\d+)\\)");
	private static final Pattern SOULFLOW = Pattern.compile("^Soulflow:\\s*([\\d,]+)");

	/** First sidebar line that fits; it is marked as used. */
	private static Matcher first(BoardState st, Set<String> used, Pattern p) {
		for (String l : st.lines) {
			Matcher m = p.matcher(l);
			if (m.find()) {
				used.add(l);
				return m;
			}
		}
		return null;
	}

	/** "Pear ♲" -> ["Pear", "Ironman"]; the symbols themselves are not in Minecraft's font. */
	static String[] profile(String raw) {
		String type = raw.contains("♲") ? "Ironman" : raw.contains("☀") ? "Stranded" : raw.contains("Ⓑ") ? "Bingo" : "";
		String name = raw.replaceAll("[^\\p{L}\\p{N} _'-]", "").trim();
		return new String[] {name.isEmpty() ? raw.trim() : name, type};
	}

	/** 80 players fit on a mega server (code starts with a capital M), 24 on a mini one; a guest line brings its own maximum. */
	static int maxPlayers(String lobby, int guestMax) {
		if (guestMax > 0) return guestMax;
		return lobby != null && lobby.startsWith("M") ? 80 : 24;
	}

	private static final java.time.format.DateTimeFormatter CLOCK = java.time.format.DateTimeFormatter.ofPattern("HH:mm");

	static void island(List<Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		// 5.2: the real time, as your computer has it
		if (cfg.boardClock) rows.add(BoardLayout.kv("clock", "Time", java.time.LocalTime.now().format(CLOCK), TEXT, ""));
		if (!cfg.boardIsland) return;
		String name = isl != Island.UNKNOWN ? isl.display : tab != null && tab.get("area") != null ? tab.get("area") : "";
		if (!name.isEmpty()) rows.add(BoardLayout.kv("isl:name", "Island", name, TEXT, ""));
		Matcher g = first(st, used, GUESTS);
		int guestMax = g == null ? -1 : Integer.parseInt(g.group(2));
		int players = tab == null ? -1 : tab.count("players");
		if (players >= 0 && isl != Island.CATACOMBS && isl != Island.KUUDRA) { // those lobbies are the party itself
			int max = maxPlayers(st.lobby, guestMax);
			rows.add(BoardLayout.kv("isl:players", "Players", players + "/" + max, players >= max ? BAD : TEXT, ""));
		}
		if (g != null) rows.add(BoardLayout.kv("isl:guests", isl == Island.PRIVATE ? "Guests" : "Visiting", g.group(1) + "/" + g.group(2), 0xFF9BE8, ""));
		if (tab != null && tab.get("profile") != null) {
			String[] p = profile(tab.get("profile"));
			rows.add(BoardLayout.kv("tab:profile", "Profile", p[0], TEXT, p[1]));
		}
	}

	/** Bank and soulflow, to be listed right behind purse, bits, motes... */
	static void wallet(List<Row> w, BoardState st, TabInfo tab, Set<String> used, GlassConfig cfg) {
		String bank = tab == null ? null : tab.get("bank");
		if (bank != null) w.add(BoardLayout.kv("tab:bank", "Bank", bank, 0xFFB347, ""));
		Matcher sf = first(st, used, SOULFLOW);
		if (sf != null) w.add(BoardLayout.kv("soulflow", "Soulflow", sf.group(1), 0x8FE3FF, ""));
	}

	static void perks(List<Row> rows, Set<String> used, BoardState st, TabInfo tab, GlassConfig cfg) {
		List<Row> out = new ArrayList<>();
		if (cfg.boardCookie) {
			String time = null;
			for (int i = 0; i < st.lines.size(); i++) {
				if (!st.lines.get(i).equals("Cookie Buff")) continue;
				used.add(st.lines.get(i));
				if (i + 1 < st.lines.size()) {
					time = st.lines.get(i + 1);
					used.add(time);
				}
				break;
			}
			if (time != null) out.add(BoardLayout.kv("tab:cookie", "Cookie", time, WARN, ""));
			else if (tab != null && tab.widget("cookie buff") != null) {
				String c = tab.widget("cookie buff");
				String low = c.toLowerCase(Locale.ROOT);
				boolean off = low.contains("not active") || low.contains("inactive");
				out.add(BoardLayout.kv("tab:cookie", "Cookie", c, off ? DIM : WARN, ""));
			}
		}
		if (cfg.bitsLeft) { // 6.12.2026: bits still to farm - from the Booster Cookie menu, counted down with each gain
			String b = Bits.line();
			if (b != null) out.add(BoardLayout.kv("bitsleft", "Bits available", b, "0".equals(b) ? 0xFF9F0A : 0x55E6E6, ""));
		}
		if (cfg.boardEffects) { // God Potion time or the number of effects, from the tab footer (1.56.20)
			String v = Effects.value();
			if (v != null) out.add(BoardLayout.kv("effects", Effects.label(), v, Effects.low() ? 0xFF9F0A : 0xC48BFF, ""));
		}
		if (cfg.boardQuiver && BoardTracker.arrowType() != null && !BoardTracker.arrowType().isEmpty()) {
			int n = BoardTracker.arrowAmount();
			out.add(BoardLayout.kv("quiver", "Quiver", BoardTracker.arrowType() + (n >= 0 ? "  " + String.format(Locale.ROOT, "%,d", n) : ""), 0xB6E3A0, ""));
		}
		if (cfg.boardMaxwell) {
			String power = BoardTracker.power();
			if (power != null && !power.isEmpty()) {
				int mp = BoardTracker.magicalPower();
				out.add(BoardLayout.kv("power", "Power", power, 0xFFD76B, mp > 0 ? String.format(Locale.ROOT, "%,d AP", mp) : "")); // Accessory Power (Magical Power until July 2026)
			}
			int n = 0;
			if (!BoardTracker.tunings().isEmpty()) out.add(BoardLayout.sep("Tuning"));
			for (MenuData.Tuning t : BoardTracker.tunings()) {
				if (n++ >= 8) break;
				int pts = BoardTracker.tuningPoints(t); // how many points sit on the stat
				out.add(BoardLayout.kv("tune:" + t.name(), t.name(), "+" + t.value(), tuningColor(t.name()), pts >= 0 ? pts + (pts == 1 ? " pt" : " pts") : ""));
			}
			if (BoardTracker.tuningFree() > 0) // points not given to a stat yet
				out.add(BoardLayout.kv("tune:free", "Free points", String.valueOf(BoardTracker.tuningFree()), 0xFF9F0A, BoardTracker.tuningAll() > 0 ? "of " + BoardTracker.tuningAll() : ""));
		}
		if (cfg.boardParty && tab != null) {
			TabInfo.Widget w = tab.wPrefix("party");
			int n = tab.count("party");
			if (w != null && n > 0) {
				out.add(BoardLayout.kv("party", "Party", String.valueOf(n), 0x7FD8FF, ""));
				int shown = 0, members = 0;
				for (String l : w.lines()) {
					String t = l.trim();
					// in a dungeon every member is followed by lines of their own ("Ultimate: Ready", "Revive Stones: 0"): those are not names
					if (t.isEmpty() || t.matches("^[A-Za-z ]{2,24}:.*")) continue;
					String nm = t.replaceFirst("^\\[[^\\]]*\\]\\s*", "").replaceAll("\\s*[●♲Ⓑ☀].*$", "").trim();
					if (nm.isEmpty()) continue;
					members++;
					if (shown >= 5) continue;
					boolean dead = nm.toUpperCase(java.util.Locale.ROOT).contains("(DEAD)");
					// a SkyGlass user in the party: the diamond in the role's colour instead of the dot (roles/Badges)
					int role = dev.skyglass.roles.Badges.boardColor(nm.split(" ")[0]);
					out.add(BoardLayout.text("party:" + nm, (role != -1 ? dev.skyglass.roles.Badges.DIAMOND + " " : "• ") + nm, dead ? 0xFF6A5C : role != -1 ? role & 0xFFFFFF : 0xC9D3E3));
					shown++;
				}
				if (members > shown) out.add(BoardLayout.text("party:more", "+" + (members - shown) + " more", DIM));
			}
		}
		if (!out.isEmpty()) {
			rows.add(BoardLayout.sep(""));
			rows.addAll(out);
		}
	}

	private static int tuningColor(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "health" -> 0xFF6A6A;
			case "defense" -> 0x9BE69B;
			case "walk speed", "speed" -> 0xF2F2F2;
			case "strength" -> 0xFF7A5C;
			case "crit damage" -> 0x7F8CFF;
			case "crit chance" -> 0x7FB8FF;
			case "attack speed" -> 0xFFE27A;
			case "intelligence" -> 0x6FE0E0;
			default -> TEXT;
		};
	}

	/** "3d 4h" / "4h 12m" / "12m" for a number of real milliseconds. */
	static String countdown(long ms) {
		long m = Math.max(0, ms) / 60_000;
		long d = m / 1440;
		long h = m % 1440 / 60;
		long mi = m % 60;
		if (d > 0) return d + "d " + h + "h";
		if (h > 0) return h + "h " + mi + "m";
		return mi + "m";
	}

	static void mayor(List<Row> rows, Mayor.Info mayor, GlassConfig cfg) {
		if (cfg.boardMayor <= 0 || mayor == null) return;
		rows.add(BoardLayout.sep(""));
		String left = "in " + countdown(SkyCalendar.msUntilMayorChange(System.currentTimeMillis()));
		rows.add(BoardLayout.kv("mayor:name", "Mayor", mayor.name(), WARN, left));
		if (!mayor.minister().isEmpty()) rows.add(BoardLayout.kv("mayor:min", "Minister", mayor.minister(), 0xC9D3E3, ""));
		if (cfg.boardMayor >= 2) {
			for (String p : mayor.perks()) rows.add(BoardLayout.text("mayor:perk:" + p, "• " + p, 0xB8C4D6));
			if (!mayor.ministerPerk().isEmpty()) rows.add(BoardLayout.text("mayor:minperk", "• " + mayor.ministerPerk() + " (minister)", 0x98A4B8));
		}
	}

	static void footer(List<Row> rows, BoardState st, GlassConfig cfg) {
		if (!cfg.boardFooter || st.footer == null || st.footer.isEmpty()) return;
		rows.add(BoardLayout.text("footer", st.footer, DIM));
	}
}
