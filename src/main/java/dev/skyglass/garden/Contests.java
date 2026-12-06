package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.TabInfo;
import dev.skyglass.events.SbEvents;
import dev.skyglass.events.SbTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Jacob's farming contests (6.12.2026): when the next one starts (every third SkyBlock day, for a day), and its three crops. The crops are
 * what the game shows: his menu's "Upcoming Contests" ("Summer 4th", then three crops - the one with the clover gives the bonus; recorded
 * 6.12.2026), the SkyBlock calendar's months ("Summer, Year 442", its days "Day 4" - the SkyHanni-REPO's patterns, MIT), both kept per
 * profile, or the tab list's contest widget.
 */
final class Contests {
	private Contests() {
	}

	/** The Farming Fortune sign in the game's own font: it marks the contest's bonus crop. */
	private static final char CLOVER = '';

	/** The contest that runs or the next one. */
	static SbEvents.Slot next(long now) {
		for (SbEvents.Event e : SbEvents.ALL) if (e.name().equals("Jacob's Contest")) return e.rule().next(now, 1).get(0);
		return new SbEvents.Slot(now + SbTime.DAY_MS, now + 2 * SbTime.DAY_MS); // never: the event is in the list
	}

	/** The crop a line names ("○ Sugar Cane", "Melon Slice", "○ Wheat 1,234 (#12)"): the longest name in it wins; null for none. */
	static Crop crop(String line) {
		String l = line.toLowerCase(java.util.Locale.ROOT);
		Crop best = null;
		for (Crop c : Crop.values()) if (l.contains(c.label().toLowerCase(java.util.Locale.ROOT)) && (best == null || c.label().length() > best.label().length())) best = c;
		return best;
	}

	/** The lore of "Upcoming Contests": the real time a contest starts - its crops, the one with the clover first. */
	static Map<Long, List<Crop>> schedule(List<String> lore, long now) {
		Map<Long, List<Crop>> out = new LinkedHashMap<>();
		List<Crop> cur = null;
		for (String raw : lore) {
			String l = raw.strip();
			long at = ContestTimes.start(l, now);
			if (at >= 0) out.put(at, cur = new ArrayList<>());
			else if (l.isEmpty()) cur = null;
			else if (cur != null) {
				Crop c = crop(l);
				if (c != null) cur.add(l.indexOf(CLOVER) >= 0 ? 0 : cur.size(), c);
			}
		}
		out.values().removeIf(List::isEmpty);
		return out;
	}

	/** A day of the calendar's month with a contest: its crops, the one with the clover first; empty for any other day. */
	static List<Crop> day(List<String> lore) {
		List<Crop> out = new ArrayList<>();
		boolean contest = false;
		for (String raw : lore) {
			String l = raw.strip();
			if (l.contains("Farming Contest")) contest = true;
			else if (l.isEmpty()) contest = false;
			else if (contest && out.size() < 3) {
				Crop c = crop(l);
				if (c != null) out.add(l.indexOf(CLOVER) >= 0 ? 0 : out.size(), c);
			}
		}
		return out;
	}

	/** When a SkyBlock day starts in real time: the month's name in any case, the day from 1, the year from 1; -1 for no such month. */
	static long start(String month, int day, int year) {
		for (int i = 0; i < SbTime.MONTHS.length; i++)
			if (SbTime.MONTHS[i].equalsIgnoreCase(month)) return SbTime.EPOCH_MS + (year - 1) * SbTime.YEAR_MS + SbTime.dayOfYear(i + 1, day);
		return -1;
	}

	/** A month of the calendar is open: {@code name} "Day 4". */
	static void onCalendar(String month, int year, String name, List<String> lore) {
		String n = name.strip();
		if (!n.startsWith("Day ") || n.length() > 6) return;
		List<Crop> crops = day(lore);
		if (crops.isEmpty()) return;
		long at;
		try {
			at = start(month, Integer.parseInt(n.substring(4)), year);
		} catch (NumberFormatException e) {
			return;
		}
		if (at >= 0 && at + SbTime.DAY_MS > System.currentTimeMillis()) keep(Map.of(at, crops));
	}

	/** Jacob's menu is open. */
	static void onMenu(String name, List<String> lore) {
		if (name.strip().equals("Upcoming Contests")) keep(schedule(lore, System.currentTimeMillis()));
	}

	private static void keep(Map<Long, List<Crop>> found) {
		long now = System.currentTimeMillis();
		Map<String, List<String>> kept = BoardTracker.garden().contests;
		boolean changed = kept.keySet().removeIf(k -> old(k, now));
		for (Map.Entry<Long, List<Crop>> e : found.entrySet()) {
			List<String> crops = new ArrayList<>();
			for (Crop c : e.getValue()) crops.add(c.name());
			changed |= !crops.equals(kept.put(String.valueOf(e.getKey()), crops));
		}
		if (changed) BoardTracker.gardenChanged();
	}

	private static boolean old(String start, long now) {
		try {
			return Long.parseLong(start) + SbTime.DAY_MS < now;
		} catch (NumberFormatException e) {
			return true;
		}
	}

	/** The crops of the contest that starts at {@code start}, the bonus crop first; empty while the game has not named them. */
	static List<Crop> crops(long start) {
		List<Crop> out = new ArrayList<>();
		List<String> kept = BoardTracker.garden().contests.get(String.valueOf(start));
		if (kept != null) {
			for (String n : kept) for (Crop c : Crop.values()) if (c.name().equals(n)) out.add(c);
			return out;
		}
		TabInfo tab = BoardReader.tab();
		if (tab != null) {
			for (String l : tab.lines("jacob's contest")) {
				Crop c = crop(l);
				if (c != null && !out.contains(c)) out.add(l.indexOf(CLOVER) >= 0 ? 0 : out.size(), c);
			}
		}
		return out;
	}

	/** The scoreboard's lines under "Jacob's Contest" while one runs (the crop you are in, what you collected): three at most. */
	static List<String> board() {
		BoardState st = BoardReader.state();
		List<String> out = new ArrayList<>();
		if (st == null) return out;
		for (int i = 0; i < st.lines.size(); i++) {
			if (!st.lines.get(i).startsWith("Jacob's Contest")) continue;
			for (int k = i + 1; k < st.lines.size() && out.size() < 3 && !st.lines.get(k).isBlank(); k++) out.add(st.lines.get(k).strip());
			break;
		}
		return out;
	}
}
