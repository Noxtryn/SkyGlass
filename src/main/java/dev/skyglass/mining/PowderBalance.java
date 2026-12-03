package dev.skyglass.mining;

import dev.skyglass.board.BoardState.Stat;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Reconciles estimated chest credits with a short interval of exact server balances. */
final class PowderBalance {
	private static final long FRESH_MS = 2500, SETTLE_MS = 850, TIMEOUT_MS = 3500, MAX_BATCH_MS = 8000;
	private static final Pattern EXACT = Pattern.compile("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)");
	record Reading(long value, boolean tab) { }
	record Comparison(long estimated, long observed) {
		boolean matches() { return observed == estimated; }
	}
	private record Sample(Reading reading, long at) { }
	private final Map<Stat, Sample> recent = new EnumMap<>(Stat.class);
	private final Map<Stat, Sample> before = new EnumMap<>(Stat.class);
	private final Map<Stat, Long> estimates = new EnumMap<>(Stat.class);
	private Map<Stat, Comparison> result = Map.of();
	private boolean chestOpen;
	private long changedAt, closedAt, openedAt;

	static Long parseExact(String value) {
		if (value == null) return null;
		String text = dev.skyglass.util.Rx.noCodes(value).strip().replace('\u00a0', ' ');
		if (!EXACT.matcher(text).matches()) return null;
		try { return Long.parseLong(text.replace(",", "")); }
		catch (NumberFormatException ignored) { return null; }
	}

	void sample(Stat stat, Reading reading, long now) {
		Sample previous = recent.put(stat, new Sample(reading, now));
		if (before.containsKey(stat) && (previous == null || !previous.reading().equals(reading))) changedAt = now;
	}

	void open(long now) {
		update(now);
		if (estimates.isEmpty()) {
			before.clear();
			for (var entry : recent.entrySet()) {
				if (now - entry.getValue().at() <= FRESH_MS) before.put(entry.getKey(), entry.getValue());
			}
			changedAt = now;
			openedAt = now;
		}
		chestOpen = true;
	}

	void close(Map<Stat, Long> credits, long now) {
		if (!credits.isEmpty()) {
			credits.forEach((stat, amount) -> estimates.merge(stat, amount, Long::sum));
			closedAt = now;
		}
		chestOpen = false;
	}

	void update(long now) {
		if (chestOpen || estimates.isEmpty()) return;
		boolean expired = now - closedAt >= TIMEOUT_MS || now - openedAt >= MAX_BATCH_MS;
		if (!expired && now - Math.max(changedAt, closedAt) < SETTLE_MS) return;
		Map<Stat, Comparison> comparisons = new EnumMap<>(Stat.class);
		for (var entry : estimates.entrySet()) {
			Sample start = before.get(entry.getKey()), end = recent.get(entry.getKey());
			if (start == null || end == null || now - end.at() > FRESH_MS || start.reading().tab() != end.reading().tab()) continue;
			long difference = end.reading().value() - start.reading().value();
			if (difference > 0) comparisons.put(entry.getKey(), new Comparison(entry.getValue(), difference));
		}
		if (!expired && comparisons.size() < estimates.size()) return;
		result = Map.copyOf(comparisons);
		estimates.clear();
		before.clear();
	}

	Map<Stat, Comparison> result() { return result; }
	boolean pending() { return !estimates.isEmpty() || chestOpen; }
	void reset() {
		recent.clear();
		before.clear();
		estimates.clear();
		result = Map.of();
		chestOpen = false;
	}
}
