package dev.skyglass.mining;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * How long blocks take you, measured (15.12.2026): kept apart per tool and with or without Mining Speed Boost, each the middle one of the
 * last five, so one block you started late does not spoil it. How much faster the boost makes you is learned as well: a block only
 * timed without it is right from the first one with it. Before, one mean per block followed every change only after a few blocks.
 */
final class BreakTimes {
	private record Key(Object block, String tool, boolean boost) {
	}

	private final Map<Key, ArrayDeque<Double>> times = new HashMap<>();
	/** By tool: what a block takes with the boost, as a part of what it takes without. */
	private final Map<String, ArrayDeque<Double>> shares = new HashMap<>();

	void add(Object block, String tool, boolean boost, double ms) {
		put(times.computeIfAbsent(new Key(block, tool, boost), k -> new ArrayDeque<>()), ms);
		double with = middle(times.get(new Key(block, tool, true))), without = middle(times.get(new Key(block, tool, false)));
		if (with > 0 && without > 0) put(shares.computeIfAbsent(tool, k -> new ArrayDeque<>()), Math.min(1, with / without));
	}

	/** The time in ms, 0 while nothing is known. */
	double of(Object block, String tool, boolean boost) {
		double own = middle(times.get(new Key(block, tool, boost)));
		if (own > 0) return own;
		double other = middle(times.get(new Key(block, tool, !boost))), share = middle(shares.get(tool));
		if (other <= 0 || share <= 0) return 0;
		return boost ? other * share : other / share;
	}

	private static void put(ArrayDeque<Double> l, double v) {
		l.addLast(v);
		if (l.size() > 5) l.pollFirst();
	}

	private static double middle(ArrayDeque<Double> l) {
		if (l == null || l.isEmpty()) return 0;
		double[] a = l.stream().mapToDouble(Double::doubleValue).toArray();
		Arrays.sort(a);
		return a.length % 2 == 1 ? a[a.length / 2] : (a[a.length / 2 - 1] + a[a.length / 2]) / 2;
	}
}
