package dev.skyglass.roles;

import dev.skyglass.roles.RolesCloud.Listed;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The owner's list sorted by who really uses the mod (23.12.2026, asked for: sixty people who started it once say nothing about how many use
 * it). Worked out from what the service keeps of each: first and last sight, hours, visits and version. Pure (tested).
 */
final class Crowd {
	private Crowd() {
	}

	static final long HOUR = 3_600_000L, DAY = 24 * HOUR;
	/** Not seen for longer than this: no longer active. */
	static final int ACTIVE_DAYS = 14;

	enum Part {
		ACTIVE("Active", "Came back or played for an hour, and seen in the last " + ACTIVE_DAYS + " days."),
		ONCE("Once", "Started it a single time, for less than an hour."),
		AWAY("Away", "Used it, but not seen for " + ACTIVE_DAYS + " days."),
		ALL("All", "Everyone who has ever signed in.");

		final String title, meaning;

		Part(String title, String meaning) {
			this.title = title;
			this.meaning = meaning;
		}
	}

	/** A version of the mod and how many of the shown people have it. */
	record Version(String name, int users) {
	}

	/** What the window shows: the people, how many each part has, their versions, and how many were there lately. {@code hours}: half played longer. */
	record Seen(List<Listed> people, int[] parts, List<Version> versions, int today, int week, int fresh, double hours) {
	}

	static Part part(Listed u, long now) {
		if (once(u)) return Part.ONCE;
		return now - u.seen() <= ACTIVE_DAYS * DAY ? Part.ACTIVE : Part.AWAY;
	}

	/**
	 * A single start of less than an hour. A service that does not count visits yet still says when someone was first and last seen: with
	 * more than an hour between them that was not played, they came back.
	 */
	static boolean once(Listed u) {
		if (u.play() >= HOUR) return false;
		return u.visits() > 0 ? u.visits() == 1 : u.seen() - u.first() - u.play() <= HOUR;
	}

	static String version(Listed u) {
		return u.mod().isEmpty() ? "unknown" : u.mod();
	}

	/** @param version "" for every version */
	static Seen of(List<Listed> all, Part part, String version, long now) {
		List<Listed> people = new ArrayList<>();
		int[] parts = new int[Part.values().length];
		Map<String, Integer> versions = new TreeMap<>(Crowd::newest);
		if (!version.isEmpty()) versions.put(version, 0); // the chosen one can be seen (and left) even when nobody here has it
		int today = 0, week = 0, fresh = 0;
		for (Listed u : all) {
			Part p = part(u, now);
			boolean here = part == Part.ALL || p == part, its = version.isEmpty() || version.equals(version(u));
			if (its) {
				parts[p.ordinal()]++;
				parts[Part.ALL.ordinal()]++;
			}
			if (here) versions.merge(version(u), 1, Integer::sum);
			if (!here || !its) continue;
			people.add(u);
			if (now - u.seen() < DAY) today++;
			if (now - u.seen() < 7 * DAY) week++;
			if (now - u.first() < 7 * DAY) fresh++;
		}
		people.sort(Comparator.comparingLong(Listed::seen).thenComparingLong(Listed::play).reversed());
		long[] play = people.stream().mapToLong(Listed::play).sorted().toArray();
		return new Seen(people, parts, versions.entrySet().stream().map(e -> new Version(e.getKey(), e.getValue())).toList(), today, week, fresh,
				play.length == 0 ? 0 : play[play.length / 2] / (double) HOUR);
	}

	/** 6.10 before 6.9 before 6.9-old; what is no number comes last. */
	static int newest(String a, String b) {
		String[] x = a.split("\\."), y = b.split("\\.");
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int c = Integer.compare(number(y, i), number(x, i));
			if (c != 0) return c;
		}
		return a.compareTo(b);
	}

	private static int number(String[] parts, int i) {
		if (i >= parts.length) return i == 0 ? -1 : 0;
		try {
			return Integer.parseInt(parts[i]);
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
