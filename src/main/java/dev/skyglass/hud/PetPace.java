package dev.skyglass.hud;

import java.util.ArrayDeque;

/** How fast the pet that is out gains its level, from the percent the tab list shows; without Minecraft types, so it can be tested. */
final class PetPace {
	/** Looks back this far, wants this long and this much before it says anything, and says nothing after a pause. */
	static final long WINDOW = 10 * 60_000, LEAST = 60_000, PAUSE = 120_000;
	static final float GAIN = 0.002f;

	private record Mark(long at, float pct) {
	}

	private final ArrayDeque<Mark> marks = new ArrayDeque<>();
	private String of = "";

	/** {@code key}: the pet and its level - a new one starts from nothing. */
	void add(String key, float pct, long now) {
		if (!key.equals(of) || !marks.isEmpty() && pct < marks.peekLast().pct()) {
			marks.clear();
			of = key;
		}
		if (pct < 0 || pct >= 1) return;
		if (marks.isEmpty() || pct > marks.peekLast().pct()) marks.addLast(new Mark(now, pct));
		while (marks.size() > 2 && now - marks.peekFirst().at() > WINDOW) marks.removeFirst();
	}

	/** Milliseconds to the next level at this pace, or -1 while it is not known. */
	long left(long now) {
		if (marks.size() < 2) return -1;
		Mark a = marks.peekFirst(), b = marks.peekLast();
		long span = now - a.at();
		float gain = b.pct() - a.pct();
		if (span < LEAST || gain < GAIN || now - b.at() > PAUSE) return -1;
		return (long) ((1 - b.pct()) / gain * (b.at() - a.at()));
	}

	/** "~45s", "~24m", "~3h" - nothing past a few days. */
	static String words(long ms) {
		if (ms < 0 || ms > 72 * 3_600_000L) return "";
		long s = ms / 1000;
		return s < 60 ? "~" + Math.max(1, s) + "s" : s < 5400 ? "~" + Math.round(s / 60f) + "m" : "~" + Math.round(s / 3600f) + "h";
	}
}
