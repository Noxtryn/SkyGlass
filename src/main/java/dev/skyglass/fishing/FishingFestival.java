package dev.skyglass.fishing;

import dev.skyglass.events.SbEvents;
import java.util.List;

/**
 * The Fishing Festival (1.57.2): Marina's perk - as mayor or as minister - starts it on the first three SkyBlock days of every month (one
 * real hour). When it runs comes from the calendar ({@link SbEvents#FISHING_FESTIVAL}) and the election (board/Mayor); the sharks are
 * counted from your own catch lines. The board's fishing rows show "Festival 52:10 · Sharks 14"; the reminder a minute before it is one
 * of the events under Events › Reminders.
 */
public final class FishingFestival {
	private FishingFestival() {
	}

	/** A festival lasts an hour and the next one is ten hours away: a gap longer than this starts a new count. */
	private static final long NEW_COUNT_MS = 70 * 60_000L;
	/** Sharks without a known festival (its time not known: no mayor data, or another way it came): shown this long after the last one. */
	private static final long SHARKS_SHOWN_MS = 10 * 60_000L;
	private static int sharks;
	private static long countedIn, lastSharkAt;

	/** The festival running now, or null. */
	private static SbEvents.Slot running(long now) {
		List<SbEvents.Slot> next = SbEvents.FISHING_FESTIVAL.rule().next(now, 1);
		return !next.isEmpty() && next.get(0).running(now) ? next.get(0) : null;
	}

	/** A catch line: a shark (Nurse, Blue, Tiger, Great White - they only come during the festival) is counted. */
	static void caught(String name, int n) {
		if (!name.endsWith(" Shark")) return;
		long now = System.currentTimeMillis();
		SbEvents.Slot s = running(now);
		long slot = s == null ? 0 : s.start();
		if (now - lastSharkAt > NEW_COUNT_MS || slot != 0 && countedIn != 0 && slot != countedIn) sharks = 0; // another festival
		if (slot != 0) countedIn = slot;
		sharks += n;
		lastSharkAt = now;
	}

	/**
	 * The board's value (made in SeaCreatures' tick, twice a second): "52:10 · Sharks 14" while the festival runs, "Sharks 14" while sharks
	 * bite but its time is not known, null otherwise.
	 */
	static String row(long now) {
		SbEvents.Slot s = running(now);
		boolean counted = sharks > 0 && now - lastSharkAt < NEW_COUNT_MS && (s == null || countedIn == 0 || countedIn == s.start());
		if (s != null) return clock((s.end() - now + 999) / 1000) + (counted ? " · Sharks " + sharks : "");
		return sharks > 0 && now - lastSharkAt < SHARKS_SHOWN_MS ? "Sharks " + sharks : null;
	}

	/** "52:10", or "1:00:00" from an hour on. */
	private static String clock(long secs) {
		long h = secs / 3600, m = secs / 60 % 60, sec = secs % 60;
		String ms = (h > 0 && m < 10 ? "0" : "") + m + (sec < 10 ? ":0" : ":") + sec;
		return h > 0 ? h + ":" + ms : ms;
	}
}
