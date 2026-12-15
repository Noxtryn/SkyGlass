package dev.skyglass.mining;

import dev.skyglass.events.SbTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;

/**
 * The King of the Royal Palace changes with every SkyBlock day (20 real minutes). This class is only the arithmetic: which day it is,
 * which King reigns on a day once the order is known, and when the next King you have not spoken to comes.
 * <p>
 * The order and the day it starts are in no MIT source SkyGlass may use (data/kings.LICENSE.txt). They come either from data/kings.json,
 * once that holds the owner's recorded order, or from what this game has seen itself: {@link #infer} takes the Kings seen on whole
 * SkyBlock days and returns the rotation only when one full round was seen without a gap and nothing seen contradicts it. Nothing is guessed.
 */
public final class KingRotation {
	private final List<String> order;
	private final long anchorDay;

	/** {@code order[0]} reigns on SkyBlock day {@code anchorDay} (days counted from SkyBlock's start, see {@link #day}). */
	public KingRotation(List<String> order, long anchorDay) {
		if (order == null || order.isEmpty()) throw new IllegalArgumentException("no order");
		this.order = List.copyOf(order);
		this.anchorDay = anchorDay;
	}

	public List<String> order() {
		return order;
	}

	public long anchorDay() {
		return anchorDay;
	}

	/** The SkyBlock day at real time {@code ms}: 0 is the first day of SkyBlock (2019-06-11 17:55 UTC), one more every 20 minutes. */
	public static long day(long ms) {
		return Math.floorDiv(ms - SbTime.EPOCH_MS, SbTime.DAY_MS);
	}

	/** Real time when SkyBlock day {@code day} starts. */
	public static long dayStart(long day) {
		return SbTime.EPOCH_MS + day * SbTime.DAY_MS;
	}

	/** The King on SkyBlock day {@code day}. */
	public String kingOn(long day) {
		return order.get((int) Math.floorMod(day - anchorDay, (long) order.size()));
	}

	public String current(long ms) {
		return kingOn(day(ms));
	}

	/** The next King after the current one that is not in {@code spoken}, and when his day starts. */
	public record Next(String king, long startsAt) {
		/** Milliseconds from {@code now} until he comes (never below 0). */
		public long in(long now) {
			return Math.max(0, startsAt - now);
		}
	}

	/** The next King to come (today's excluded) you have not spoken to; null when every King of the order is spoken to. */
	public Next nextUnspoken(long ms, Set<String> spoken) {
		long today = day(ms);
		for (int i = 1; i <= order.size(); i++) {
			String k = kingOn(today + i);
			if (!spoken.contains(k)) return new Next(k, dayStart(today + i));
		}
		return null;
	}

	public boolean allSpoken(Set<String> spoken) {
		return spoken.containsAll(order);
	}

	/**
	 * The rotation from the Kings seen on SkyBlock days (day -> King), or null while it is not certain. Certain means: a King seen on day
	 * {@code a} and again on day {@code b}, every day between seen, no King twice in between - that is one whole round, its length
	 * {@code b - a} - and every other day seen fits that round. The latest such round wins.
	 */
	public static KingRotation infer(Map<Long, String> seen) {
		if (seen == null || seen.size() < 2) return null;
		NavigableMap<Long, String> days = new TreeMap<>(seen);
		Long[] keys = days.keySet().toArray(new Long[0]);
		for (int end = keys.length - 1; end > 0; end--) {
			String king = days.get(keys[end]);
			Set<String> between = new HashSet<>();
			List<String> round = new ArrayList<>();
			for (int i = end - 1; i >= 0; i--) {
				if (keys[i + 1] - keys[i] != 1) break; // a day not seen: no whole round from here
				String k = days.get(keys[i]);
				if (k.equals(king)) {
					List<String> order = new ArrayList<>(round.reversed());
					order.addFirst(k);
					KingRotation r = new KingRotation(order, keys[i]);
					return r.fits(days) ? r : null;
				}
				if (!between.add(k)) break; // a King twice before the round closed: not one round
				round.add(k);
			}
		}
		return null;
	}

	/** True when every King seen is the one this rotation puts on that day. */
	boolean fits(Map<Long, String> seen) {
		for (Map.Entry<Long, String> e : seen.entrySet()) {
			if (!kingOn(e.getKey()).equals(e.getValue())) return false;
		}
		return true;
	}

	/** "12m 05s", "1h 03m", "45s" for a countdown. */
	public static String countdown(long ms) {
		long s = Math.max(0, (ms + 999) / 1000);
		if (s >= 3600) return s / 3600 + "h " + two(s % 3600 / 60) + "m";
		if (s >= 60) return s / 60 + "m " + two(s % 60) + "s";
		return s + "s";
	}

	private static String two(long n) {
		return n < 10 ? "0" + n : Long.toString(n);
	}
}
