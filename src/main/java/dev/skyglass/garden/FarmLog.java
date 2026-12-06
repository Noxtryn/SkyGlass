package dev.skyglass.garden;

import dev.skyglass.board.BoardTracker;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * How much you farmed (6.12.2026, asked for with SkyHanni's farming): the blocks you broke on the Garden and the time spent on it, per day
 * and profile - "Today" on the farming card, {@code /sg farm today}, {@code week}, {@code month} and {@code all}. The last 400 days are
 * kept.
 */
public final class FarmLog {
	private FarmLog() {
	}

	static final int KEEP = 400;
	private static long savedAt, pendingBlocks, pendingMs;
	private static String day = "";
	private static long dayAt;

	/** A block was broken; {@code ms}: the farming time since the one before (0 after a pause). */
	static void hit(long now, long ms) {
		pendingBlocks++;
		pendingMs += ms;
		if (now - savedAt >= 30_000) flush(now);
	}

	/** What was counted goes to the day - at most every half minute (the file is written as a whole), and when someone asks. */
	private static void flush(long now) {
		if (pendingBlocks == 0) return;
		savedAt = now;
		Map<String, long[]> days = BoardTracker.garden().days;
		long[] d = days.computeIfAbsent(today(now), k -> new long[2]);
		d[0] += pendingBlocks;
		d[1] += pendingMs;
		pendingBlocks = pendingMs = 0;
		while (days.size() > KEEP) days.remove(Collections.min(days.keySet())); // the oldest days go
		BoardTracker.gardenChanged();
	}

	private static String today(long now) {
		if (now - dayAt > 10_000 || day.isEmpty()) {
			dayAt = now;
			day = LocalDate.now().toString();
		}
		return day;
	}

	/** {blocks, ms} from {@code from} to today, both days included. */
	static long[] sum(Map<String, long[]> days, String from) {
		long[] out = new long[2];
		for (Map.Entry<String, long[]> e : days.entrySet()) {
			if (e.getKey().compareTo(from) < 0 || e.getValue() == null || e.getValue().length < 2) continue;
			out[0] += e.getValue()[0];
			out[1] += e.getValue()[1];
		}
		return out;
	}

	/** Today so far. */
	static long[] todaySoFar() {
		long now = System.currentTimeMillis();
		long[] d = BoardTracker.garden().days.get(today(now));
		return new long[] {(d == null ? 0 : d[0]) + pendingBlocks, (d == null ? 0 : d[1]) + pendingMs};
	}

	/** "123,456 blocks in 2h 4m (16.6 a second)". */
	static String text(long blocks, long ms) {
		String s = String.format(Locale.ROOT, "%,d blocks", blocks);
		return ms < 1000 ? s : s + " in " + dev.skyglass.board.Rates.duration(ms) + String.format(Locale.ROOT, " (%.1f a second)", blocks / (ms / 1000.0));
	}

	/** {@code /sg farm today | week | month | all}; null for any other word. */
	public static String answer(String word) {
		LocalDate now = LocalDate.now();
		String from = switch (word.strip().toLowerCase(Locale.ROOT)) {
			case "today", "day" -> now.toString();
			case "week" -> now.minusDays(6).toString();
			case "month" -> now.minusDays(29).toString();
			case "all", "total" -> "";
			default -> null;
		};
		if (from == null) return null;
		flush(System.currentTimeMillis());
		long[] s = sum(BoardTracker.garden().days, from);
		String head = from.isEmpty() ? "In all" : from.equals(now.toString()) ? "Today" : "Since " + from;
		return s[0] == 0 ? head + ": no blocks broken on the Garden yet." : head + ": " + text(s[0], s[1]) + ".";
	}
}
