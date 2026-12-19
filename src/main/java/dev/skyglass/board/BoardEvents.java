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
 * The sidebar lines that only exist for a short time or in one place (votes, dungeon and Kuudra lines, Dojo, Dark Auction, Jacob's contest,
 * Trapper, winter event, carnival, mining events, magma boss, rift, queue, ...). Each group knows where it applies and which lines belong to it;
 * what it takes is marked as used so the "other lines" block at the bottom does not repeat it.
 */
final class BoardEvents {
	private BoardEvents() {
	}

	private static final int WARN = 0xFFD76B;
	private static final int BAD = 0xFF6A5C;
	private static final int GOOD = 0x6BE68A;
	private static final int TEXT = 0xE4EAF4;

	private static final Pattern PAIR = Pattern.compile("^([^:]{1,28}):\\s+(.+)$");
	private static final Pattern FOOTER = Pattern.compile("^(?:www|alpha)\\.hypixel\\.net$");

	private static Pattern p(String regex) {
		return dev.skyglass.util.Rx.p(regex, Pattern.CASE_INSENSITIVE);
	}

	/** Every line (in sidebar order) that fits one of the patterns. */
	private static List<String> match(BoardState st, Pattern... ps) {
		List<String> out = new ArrayList<>();
		for (String l : st.lines) {
			for (Pattern pt : ps) {
				if (pt.matcher(l).find()) {
					out.add(l);
					break;
				}
			}
		}
		return out;
	}

	/** The line that fits {@code head} plus the next {@code n} lines (not the footer). */
	private static List<String> block(BoardState st, Pattern head, int n) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < st.lines.size(); i++) {
			if (!head.matcher(st.lines.get(i)).find()) continue;
			out.add(st.lines.get(i));
			for (int k = 1; k <= n && i + k < st.lines.size(); k++) {
				String nx = st.lines.get(i + k);
				if (FOOTER.matcher(nx).matches() || nx.isBlank()) break;
				out.add(nx);
			}
			break;
		}
		return out;
	}

	private static int col(String line, int fallback) {
		int c = BoardReader.colorOf(line);
		return c < 0 || c == 0xFFFFFF ? fallback : c;
	}

	private static void put(List<Row> out, String line, int fallback) {
		Matcher m = PAIR.matcher(line);
		if (m.matches()) out.add(BoardLayout.kv("ev:" + m.group(1), m.group(1), m.group(2), col(line, fallback), ""));
		else out.add(BoardLayout.text("ev:" + line, line, col(line, fallback)));
	}

	private static void putAll(List<Row> out, List<String> lines, int fallback) {
		for (String l : lines) put(out, l, fallback);
	}

	/** A bar glyph line (▎▎▎…) following {@code label}: shown as a progress bar instead of the glyphs. */
	private static void labelledBar(List<Row> out, BoardState st, String labelRegex, String label, int color) {
		for (int i = 0; i < st.lines.size(); i++) {
			if (!dev.skyglass.util.Rx.p(labelRegex).matcher(st.lines.get(i)).find()) continue;
			if (i + 1 < st.lines.size()) {
				String bar = st.lines.get(i + 1);
				int occurrence = 0;
				for (int j = 0; j <= i; j++) if (st.lines.get(j).equals(bar)) occurrence++;
				double f = BoardReader.barFill(bar, occurrence);
				if (!Double.isNaN(f)) {
					out.add(BoardLayout.bar("ev:bar:" + label, label, Math.round(f * 100) + "%", (float) f, color));
					return;
				}
			}
			out.add(BoardLayout.text("ev:" + label, label, col(st.lines.get(i), TEXT)));
			return;
		}
	}

	private static void consume(Set<String> used, List<String> lines) {
		used.addAll(lines);
	}

	// ---------------------------------------------------------------------------------------------- the groups ---

	static void add(List<Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		if (!cfg.boardEvents) return;
		List<Row> out = new ArrayList<>();
		String place = st.location == null ? "" : st.location;

		// the server is closing (replaces the date line on the real board)
		for (String l : match(st, p("^Server closing: \\d+:\\d+"))) {
			out.add(BoardLayout.text("ev:close", l.replaceAll("\\s+m\\w+$", ""), BAD));
			used.add(l);
		}

		// votes in the hub
		if (isl == Island.HUB) {
			List<String> v = match(st, p("^Year \\d+ Votes$"), p("^\\|+ ?\\|* .+"), p("^Waiting for$"), p("^your vote\\.\\.\\.$"));
			putAll(out, v, 0xFFD76B);
			consume(used, v);
		}

		// dungeons
		if (isl == Island.CATACOMBS) {
			List<String> d = match(st, p("^No Alive Dragons$"), p("^- [\\w ]+Dragon [\\w,.]+"), p("^Auto-closing in: "), p("^Starting in: "), p("^Keys: "),
					p("^Time Elapsed: "), p("^Solo$"), p("^\\[\\w] \\w{2,16} "), p("^- (?:Healthy|Reinforced|Laser|Chaos) "));
			for (String l : d) put(out, l, TEXT);
			consume(used, d);
			for (String l : match(st, p("^Cleared: "))) {
				Matcher m = dev.skyglass.util.Rx.p("^Cleared: ([\\d.,]+)%(?: \\(([^)]*)\\))?").matcher(l);
				if (m.find()) {
					double pc = BoardParser.number(m.group(1));
					out.add(BoardLayout.bar("ev:clear", "Cleared", m.group(1) + "%" + (m.group(2) == null ? "" : "  (" + m.group(2) + ")"), (float) (pc / 100.0), GOOD));
				} else put(out, l, GOOD);
				used.add(l);
			}
			for (String l : match(st, p("^Team Score: "))) {
				put(out, l, GOOD);
				used.add(l);
			}
		}

		// Kuudra
		if (isl == Island.KUUDRA) {
			List<String> k = match(st, p("^Auto-closing in: "), p("^Starting in: "), p("^Time Elapsed: "), p("^Instance Shutdown In: "), p("^Wave: "), p("^Submerges In: "));
			putAll(out, k, TEXT);
			consume(used, k);
		}

		// Dojo
		if (isl == Island.CRIMSON && place.toLowerCase(Locale.ROOT).contains("dojo")) {
			List<String> d = match(st, p("^Challenge: "), p("^Difficulty: "), p("^Points: "), p("^Time: "));
			putAll(out, d, TEXT);
			consume(used, d);
		}

		// Dark Auction
		if (isl == Island.DARK_AUCTION) {
			List<String> d = match(st, p("^Starting in: "), p("^Time Left: "));
			putAll(out, d, TEXT);
			consume(used, d);
			List<String> item = block(st, p("^Current Item:"), 1);
			if (!item.isEmpty()) {
				out.add(BoardLayout.text("ev:item", item.get(0), TEXT));
				if (item.size() > 1) out.add(BoardLayout.text("ev:item2", item.get(1), 0xD9A8FF));
			}
			consume(used, item);
		}

		// Jacob's contest and medals (hub, garden, farming islands; the medals can show anywhere)
		List<String> jacob = block(st, p("^Jacob's Contest"), 3);
		if (!jacob.isEmpty()) {
			out.add(BoardLayout.text("ev:jacob", jacob.get(0), WARN));
			for (int i = 1; i < jacob.size(); i++) put(out, jacob.get(i), TEXT);
			consume(used, jacob);
		}
		List<String> medals = match(st, p("^(?:GOLD|SILVER|BRONZE) medals: "));
		medals.removeIf(used::contains);
		if (!medals.isEmpty()) {
			for (String l : medals) {
				Matcher m = PAIR.matcher(l);
				int c = l.startsWith("GOLD") ? 0xFFC93C : l.startsWith("SILVER") ? 0xDDE3EC : 0xE08A50;
				if (m.matches()) out.add(BoardLayout.kv("ev:medal:" + m.group(1), m.group(1), m.group(2), c, ""));
			}
			consume(used, medals);
		}

		// Galatea: whispers, hotf (also in the currency rows), Agatha's and Miria's contest
		if (isl == Island.GALATEA || isl == Island.PARK || isl == Island.TORRHUS) {
			for (Pattern head : new Pattern[] {p("^Agatha's Contest"), p("^Miria's Contest")}) {
				List<String> c = block(st, head, 2);
				if (c.isEmpty()) continue;
				out.add(BoardLayout.text("ev:contest:" + c.get(0), c.get(0), WARN));
				for (int i = 1; i < c.size(); i++) put(out, c.get(i), TEXT);
				consume(used, c);
			}
		}

		// Spider's Den: Broodmother from the tab list
		if (isl == Island.SPIDER && tab != null && tab.has("broodmother")) {
			String b = tab.get("broodmother");
			if (b != null) out.add(BoardLayout.kv("ev:brood", "Broodmother", b, dev.skyglass.combat.Broodmother.color(b), ""));
		}

		// Safari
		List<String> safari = match(st, p("^Captured Mobs: "));
		putAll(out, safari, TEXT);
		consume(used, safari);

		// Trapper (farming islands)
		if (isl == Island.FARMING) {
			List<String> mob = block(st, p("^Tracker Mob Location:"), 1);
			if (!mob.isEmpty()) {
				out.add(BoardLayout.text("ev:mob", mob.get(0), TEXT));
				if (mob.size() > 1) out.add(BoardLayout.text("ev:mob2", mob.get(1), 0x7FD8FF));
			}
			consume(used, mob);
		}

		// Garden clean-up / pasting / locked plots
		if (isl == Island.GARDEN || isl == Island.FARMING) {
			List<String> g = match(st, p("^Locked"), p("^(?:Barn )?Pasting: "), p("^Cleanup: "));
			putAll(out, g, TEXT);
			consume(used, g);
		}

		// Flight duration and redstone (private island)
		if (isl == Island.PRIVATE) {
			List<String> f = match(st, p("^Flight Duration: "), p("Redstone: \\d+%"));
			putAll(out, f, TEXT);
			consume(used, f);
		}

		// New Year, Spooky Festival, anniversary, traveling zoo
		List<String> timed = match(st, p("^New Year Event! [\\d:]+"), p("^Spooky Festival [\\d:]+"), p("^(?:\\d+(?:st|nd|rd|th) Anniversary|Century Raffle) [\\d:]+"), p("^Traveling Zoo [\\d:]+"));
		for (String l : timed) {
			Matcher m = dev.skyglass.util.Rx.p("^(.*?) ([\\d:]+)$").matcher(l);
			if (m.matches()) out.add(BoardLayout.kv("ev:timed:" + m.group(1), m.group(1), m.group(2), 0xFFB347, ""));
			else put(out, l, WARN);
		}
		consume(used, timed);

		// Jerry's Workshop
		if (isl == Island.WINTER) {
			List<String> w = match(st, p("^Event Start: [\\d:]+$"), p("^Next Wave: "), p("^Wave \\d+"), p("^Magma Cubes Left: "), p("^Your Total Damage: "), p("^Your Cube Damage: "));
			for (String l : w) if (!l.endsWith("Soon!")) put(out, l, TEXT);
			consume(used, w);
		}

		// advanced mining events
		if (isl.advancedMining()) miningEvents(out, used, st);

		// End: dragon / protector HP and your damage
		if (isl == Island.END) {
			List<String> d = match(st, p("^(?:Protector|Dragon) HP: "), p("^Your Damage: "));
			for (String l : d) {
				Matcher m = PAIR.matcher(l);
				if (m.matches()) out.add(BoardLayout.kv("ev:" + m.group(1), m.group(1), m.group(2).replaceAll("\\s*[❤♥]$", ""), l.startsWith("Your") ? GOOD : BAD, ""));
			}
			consume(used, d);
		}

		// Crimson Isle: magma boss
		if (isl == Island.CRIMSON && place.toLowerCase(Locale.ROOT).contains("magma chamber")) {
			List<String> b = match(st, p("^Boss: \\d+%"), p("^The boss is (?:re)?forming!"), p("^Boss Health:"));
			for (String l : b) {
				if (l.startsWith("Boss Health")) continue;
				put(out, l, l.startsWith("The boss") ? BAD : TEXT);
			}
			consume(used, b);
			labelledBar(out, st, "^Damage Soaked:", "Damage soaked", 0xFFD76B);
			labelledBar(out, st, "^Kill the Magmas:", "Kill the Magmas", 0xFF8A4C);
			for (String l : st.lines) if (l.startsWith("Damage Soaked") || l.startsWith("Kill the Magmas") || l.matches("^▎+.*")) used.add(l);
			for (String l : match(st, p("^[\\w,.]+/10M"))) {
				put(out, l, BAD);
				used.add(l);
			}
		} else if (isl == Island.CRIMSON) {
			List<String> b = match(st, p("^Boss: \\d+%"), p("^Damage Soaked:?"));
			putAll(out, b, BAD);
			consume(used, b);
		}

		// carnival (hub)
		if (isl == Island.HUB) {
			List<String> head = match(st, p("^Carnival [\\d:]+"));
			if (!head.isEmpty()) {
				List<String> c = match(st, p("^Carnival [\\d:]+"), p("^(?:Catch a Fish|Fruit Digging|Zombie Shootout)$"), p("^Carnival Tokens: "), p("^Time Left: "), p("^Catch Streak: "),
						p("^Fruits: "), p("^Accuracy: "), p("^Kills: "), p("^Score: "));
				for (String l : c) {
					Matcher m = dev.skyglass.util.Rx.p("^Carnival ([\\d:]+)$").matcher(l);
					if (m.matches()) out.add(BoardLayout.kv("ev:carnival", "Carnival", m.group(1), 0xFFB347, ""));
					else put(out, l, TEXT);
				}
				consume(used, c);
			}
		}

		// Rift
		if (isl == Island.RIFT) {
			List<String> r = match(st, p("^Hot Dog Contest$"), p("^Time Left: "), p("^Eaten: "), p("^Time spent sitting$"), p("^with .{3,8}: "), p("^Hay Eaten: "), p("^Clues: "),
					p("^First Up$"), p("^Find and talk with Barry"), p("^Protestors handled: "), p("^TIME SLICED!$"), p("^Big damage in: "), p("^Effigies"));
			for (String l : r) {
				if (l.startsWith("Time Left")) {
					Matcher m = PAIR.matcher(l);
					if (m.matches() && !(cfg.boardRift && cfg.riftVisit && !BoardReader.isDemo() && dev.skyglass.events.RiftTime.visit().peak > 0))
						out.add(BoardLayout.kv("ev:rift:time", "Rift time", m.group(2), GOOD, ""));
				} else put(out, l, l.startsWith("TIME") || l.startsWith("Effigies") ? BAD : TEXT);
			}
			consume(used, r);
			for (String l : st.lines) if (l.matches("^(?:Rift Dimension)$")) used.add(l);
		}

		// queue
		List<String> q = match(st, p("^Queued:"), p("^Tier: "), p("^Position: #\\d+"), p("^Waiting on party leader!"));
		putAll(out, q, TEXT);
		consume(used, q);

		// events from the tab list ("Event: Hoppity's Hunt", " Ends In: 26h" / " Starts In: 7h")
		if (tab != null && !isl.advancedMining()) tabEvent(out, tab, st);

		if (!out.isEmpty()) {
			rows.add(BoardLayout.sep(""));
			rows.addAll(out);
		}
	}

	private static void tabEvent(List<Row> out, TabInfo tab, BoardState st) {
		TabInfo.Widget w = tab.w("event");
		if (w == null) return;
		String name = w.value().isEmpty() ? (w.lines().isEmpty() ? "" : w.lines().get(0)) : w.value();
		name = name.replaceFirst("^(?:Mining )?Event:\\s*", "");
		if (name.isBlank() || name.toLowerCase(Locale.ROOT).contains("none")) return;
		String low = name.toLowerCase(Locale.ROOT);
		for (String blocked : new String[] {"spooky festival", "carnival", "th skyblock anniversary", "new year celebration"}) if (low.contains(blocked)) return;
		for (String l : st.lines) if (l.startsWith("Event:")) return; // the sidebar already shows the mining event
		String ends = tab.pairs("event").get("Ends In");
		String starts = tab.pairs("event").get("Starts In");
		if (ends == null) ends = tab.pairs("event").get("Ends in");
		if (starts == null) starts = tab.pairs("event").get("Starts in");
		if (ends != null) out.add(BoardLayout.kv("ev:tab", name, ends, 0xFF9BE8, "ends in"));
		else if (starts != null) out.add(BoardLayout.kv("ev:tab", name, starts, 0xFFD76B, "starts in"));
	}

	private static void miningEvents(List<Row> out, Set<String> used, BoardState st) {
		// wind compass + its arrow line
		List<String> wind = block(st, p("^Wind Compass$"), 1);
		if (wind.size() == 2) {
			out.add(BoardLayout.kv("ev:wind", "Wind Compass", wind.get(1), 0x9BB3FF, ""));
			consume(used, wind);
		} else consume(used, wind);
		// Better Together
		for (String l : match(st, p("^Nearby Players: "))) {
			Matcher m = PAIR.matcher(l);
			if (m.matches()) out.add(BoardLayout.kv("ev:near", "Nearby players", m.group(2), 0xFF9BE8, "Better Together"));
			used.add(l);
		}
		// zone events
		for (String l : match(st, p("^Event: "))) {
			out.add(BoardLayout.kv("ev:event", "Event", l.substring(l.indexOf(':') + 1).trim(), 0xFF9BE8, ""));
			used.add(l);
		}
		for (String l : match(st, p("^Zone: "))) {
			out.add(BoardLayout.kv("ev:zone", "Zone", l.substring(l.indexOf(':') + 1).trim(), TEXT, ""));
			used.add(l);
		}
		List<String> rest = match(st, p("^Remaining: "), p("^Your Tasty Mithril: "), p("^Tickets: "), p("^Pool: "), p("^Your kills: "), p("^Event Bonus: "), p("^Fossil Dust: "));
		for (String l : rest) {
			Matcher m = PAIR.matcher(l);
			if (m.matches()) out.add(BoardLayout.kv("ev:" + m.group(1), m.group(1), m.group(2).replaceAll("\\s*\\(\\+\\d+\\)$", ""), col(l, TEXT), ""));
		}
		consume(used, rest);
		// lines that only explain the event: hidden (but not "unknown")
		consume(used, match(st, p("^Find tickets on the$"), p("^ground and bring them$"), p("^to the raffle box$"), p("^Give Tasty Mithril to Don!$"), p("^Kill goblins!$"), p("^Not started")));
	}
}
