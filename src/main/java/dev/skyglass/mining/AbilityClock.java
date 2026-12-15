package dev.skyglass.mining;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The cooldown of your pickaxe ability (15.12.2026), from what the chat says: used, over, available again, "on cooldown for 6s". How long
 * it takes is measured from used to available - the perks, the drill's parts and the shard that shorten it are in that on their own -; until
 * it was measured once, the number in the tool's text is the start.
 */
final class AbilityClock {
	static final String BOOST = "Mining Speed Boost";
	private static final Pattern USED = Pattern.compile("^You used your (.{3,40}) Pickaxe Ability!$");
	private static final Pattern READY = Pattern.compile("^(.{3,40}) is now available!$");
	private static final Pattern OVER = Pattern.compile("^Your (.{3,40}) has expired!$");
	private static final Pattern WAIT = Pattern.compile("^Your Pickaxe ability is on cooldown for (\\d{1,3})s\\.?$");
	private static final Pattern LORE = Pattern.compile("^Cooldown: (\\d{1,3})s$");

	private final Map<String, Long> cooldowns = new HashMap<>(), effects = new HashMap<>();
	private String name = "";
	private long usedAt, dueAt, readyAt;
	private boolean over;

	/** One chat line, without colours; {@code guess}: the cooldown in the tool's text in ms, 0 for none. True when it was one of these. */
	boolean line(String t, long guess, long now) {
		Matcher m = USED.matcher(t);
		if (m.matches()) {
			name = m.group(1);
			usedAt = now;
			over = false;
			long c = cooldowns.getOrDefault(name, guess);
			dueAt = c > 0 ? now + c : 0;
			return true;
		}
		m = READY.matcher(t);
		if (m.matches()) {
			if (!m.group(1).equals(name)) return false; // a sword's ability says the same
			if (usedAt > 0) {
				// entering a mineshaft makes it ready at once: such a short time says nothing
				long took = now - usedAt, known = cooldowns.getOrDefault(name, guess);
				if (took >= 20_000 && took <= 300_000 && took >= known * 0.7) cooldowns.put(name, took);
			}
			usedAt = dueAt = 0;
			readyAt = now;
			return true;
		}
		m = OVER.matcher(t);
		if (m.matches()) {
			if (!m.group(1).equals(name) || usedAt == 0) return false;
			effects.put(name, now - usedAt);
			over = true;
			return true;
		}
		m = WAIT.matcher(t);
		if (m.matches()) { // the server's own number wins
			long left = Long.parseLong(m.group(1)) * 1000;
			dueAt = now + left;
			if (usedAt == 0 || usedAt > now) usedAt = dueAt - Math.max(left, cooldowns.getOrDefault(name, guess));
			return true;
		}
		return false;
	}

	/** How much of the cooldown is over (0 to 1), or -1 while there is none or its length is not known. */
	float done(long now) {
		if (usedAt == 0 || dueAt <= usedAt || now > dueAt + 2000) return -1;
		return Math.min(1f, (now - usedAt) / (float) (dueAt - usedAt));
	}

	/** How much of the effect is left (1 to 0), or -1 when none runs or its length was not measured yet. */
	float effect(long now) {
		Long e = effects.get(name);
		if (usedAt == 0 || over || e == null || e < 1000 || now - usedAt >= e) return -1;
		return 1f - (now - usedAt) / (float) e;
	}

	/** Mining Speed Boost runs right now. */
	boolean boosting(long now) {
		return usedAt > 0 && !over && name.equals(BOOST) && now - usedAt < effects.getOrDefault(BOOST, 30_000L) + 500;
	}

	/** It can be used, as far as the chat said. */
	boolean ready(long now) {
		return usedAt == 0 || dueAt > 0 && now >= dueAt;
	}

	/** Milliseconds since it came back, a big number when it did not yet. */
	long sinceReady(long now) {
		return readyAt == 0 ? Long.MAX_VALUE : now - readyAt;
	}

	/** The ability used last, "" for none yet. */
	String name() {
		return name;
	}

	/** The cooldown in a tool's text ("Cooldown: 50s") in ms, 0 when it names none. */
	static long inText(List<String> lore) {
		for (String l : lore) {
			Matcher m = LORE.matcher(l.strip());
			if (m.matches()) return Long.parseLong(m.group(1)) * 1000;
		}
		return 0;
	}
}
