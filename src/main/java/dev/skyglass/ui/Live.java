package dev.skyglass.ui;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a card remembers from one time it is laid out to the next (27.12.2026), so that its numbers roll and its bars glide instead of jumping. A
 * card is built anew whenever a number on it changes; its rolls and springs stay here, by the card's name and the line's.
 */
public final class Live {
	private static final int CARDS = 48, LINES = 80;
	/** Not drawn for this long: it comes back with what is true now, without a movement. */
	private static final long AWAY = 600;
	private static final Map<String, Live> ALL = new LinkedHashMap<>(32, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Live> e) {
			return size() > CARDS;
		}
	};

	static final class Part {
		final Roll roll = new Roll();
		final Spring spring = new Spring(-1f, 90f, 19f);
	}

	private final Map<String, Part> parts = new HashMap<>();
	private long drawnAt;

	static Live of(String card) {
		return ALL.computeIfAbsent(card, k -> new Live());
	}

	/** Everything stands where it belongs, as if never seen. */
	public static void clear() {
		ALL.clear();
	}

	private Part part(String line) {
		if (parts.size() > LINES && !parts.containsKey(line)) parts.clear(); // names that never come back
		return parts.computeIfAbsent(line, k -> new Part());
	}

	Roll roll(String line, String s, long now) {
		Roll r = part("n" + line).roll;
		if (now - drawnAt > AWAY) r.snap(s);
		else r.set(s, now);
		return r;
	}

	Spring spring(String line, float v, long now) {
		Spring s = part("b" + line).spring;
		if (s.value() < 0 || now - drawnAt > AWAY) s.snap(v);
		else s.target(v);
		return s;
	}

	/** Seconds since it was drawn last. */
	float frame(long now) {
		float dt = drawnAt == 0 ? 0f : Math.min(0.1f, (now - drawnAt) / 1000f);
		drawnAt = now;
		return dt;
	}
}
