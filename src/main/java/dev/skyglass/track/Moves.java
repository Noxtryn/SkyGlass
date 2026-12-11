package dev.skyglass.track;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What only moves between the inventory and the sacks, and what becomes something else there. Since 7.12.2026 (asked for: what you sold
 * stays counted) nothing that leaves them is a loss for the profit by itself. So the few things that do come off have to be known: the
 * materials a craft or the sack itself turned into something better (80 Rough gemstones into a Flawed one), and an item that was counted
 * when it came into the inventory although it only came out of a sack. And one that is put into a sack is no gain there.
 * <p>
 * The sacks tell what happened up to half a minute later, so all of that is remembered so long. No Minecraft in here ({@code MovesTest}).
 */
final class Moves {
	/** So long after something happened the "[Sacks]" message about it can come: it sums up 30 seconds at most. */
	static final long LATE_MS = 40_000;
	/** The message can also be a moment quicker than our look at the inventory. */
	static final long EARLY_MS = 3_000;

	/** So many more of an item, or fewer. */
	record Line(String id, String name, long delta) {
	}

	/** By normalised id, the oldest first: {how many, until when that is remembered}. */
	private final Map<String, ArrayDeque<long[]>> counted = new HashMap<>(), gone = new HashMap<>(), taken = new HashMap<>(), owed = new HashMap<>();

	void clear() {
		counted.clear();
		gone.clear();
		taken.clear();
		owed.clear();
	}

	// ------------------------------------------------------------------------------------------------ the inventory

	/** {@code n} came into the inventory: how many of them are new - the sacks just told of the others. */
	long came(String id, long n, long now) {
		return n - use(taken, id, n, now);
	}

	/** {@code n} that came into the inventory were counted as a gain. */
	void counted(String id, long n, long now) {
		put(counted, id, n, now + LATE_MS);
	}

	/** {@code n} left the inventory: how many of them a craft was still waiting for. The others may turn up in the sacks. */
	long went(String id, long n, long now) {
		long craft = use(owed, id, n, now);
		put(gone, id, n - craft, now + LATE_MS);
		return craft;
	}

	/** A craft took {@code n} that were not in the inventory: they will leave the sacks. */
	void owed(String id, long n, long now) {
		put(owed, id, n, now + LATE_MS);
	}

	// ------------------------------------------------------------------------------------------------ the sacks

	/**
	 * What a "[Sacks]" message means for the profit: first what is new, then - below nothing - what comes off again. What was sold, used or
	 * taken out is in neither.
	 */
	List<Line> sacks(List<Line> message, long now) {
		Map<String, Long> in = new HashMap<>(), out = new HashMap<>();
		for (Line l : message) (l.delta() > 0 ? in : out).merge(ProfitRules.norm(l.id()), Math.abs(l.delta()), Long::sum);
		Map<String, Long> pressed = ProfitRules.pressed(in, out);
		List<Line> book = new ArrayList<>();
		for (Line l : message) if (l.delta() > 0) add(book, l, l.delta() - use(gone, ProfitRules.norm(l.id()), l.delta(), now));
		for (Line l : message) { // after what came in: a count never goes below nothing
			if (l.delta() >= 0) continue;
			String id = ProfitRules.norm(l.id());
			long n = -l.delta(), off = Math.min(n, pressed.getOrDefault(id, 0L));
			pressed.merge(id, -off, Long::sum);
			off += use(owed, id, n - off, now);
			off += use(counted, id, n - off, now);
			put(taken, id, n - off, now + EARLY_MS);
			add(book, l, -off);
		}
		return book;
	}

	private static void add(List<Line> to, Line l, long n) {
		if (n != 0) to.add(new Line(l.id(), l.name(), n));
	}

	// ------------------------------------------------------------------------------------------------ what is remembered

	private static void put(Map<String, ArrayDeque<long[]>> m, String id, long n, long until) {
		if (n > 0) m.computeIfAbsent(id, k -> new ArrayDeque<>()).add(new long[] {n, until});
	}

	/** Takes up to {@code n} of what is remembered of an item: how many there were. */
	private static long use(Map<String, ArrayDeque<long[]>> m, String id, long n, long now) {
		ArrayDeque<long[]> q = m.get(id);
		if (q == null) return 0;
		long used = 0;
		for (Iterator<long[]> it = q.iterator(); it.hasNext(); ) {
			long[] e = it.next();
			if (e[1] < now) {
				it.remove();
				continue;
			}
			long t = Math.min(e[0], n - used);
			used += t;
			e[0] -= t;
			if (e[0] == 0) it.remove();
			if (used == n) break;
		}
		if (q.isEmpty()) m.remove(id);
		return used;
	}
}
