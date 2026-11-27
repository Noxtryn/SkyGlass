package dev.skyglass.board;

/**
 * The SkyBlock calendar: 1 day = 20 real minutes, 31 days per month, 12 months per year (124 real hours), counted from
 * 2019-06-11 17:55:00 UTC. Used for the real-time countdown to the next mayor (they change at the start of Late Spring 27th).
 */
final class SkyCalendar {
	private SkyCalendar() {
	}

	static final long EPOCH_MS = 1_560_275_700_000L;
	static final long DAY_MS = 20 * 60_000L;
	static final long MONTH_MS = 31 * DAY_MS;
	static final long YEAR_MS = 12 * MONTH_MS;

	private static final String[] MONTHS = {"Early Spring", "Spring", "Late Spring", "Early Summer", "Summer", "Late Summer", "Early Autumn", "Autumn", "Late Autumn", "Early Winter", "Winter", "Late Winter"};

	record Date(int year, int month, int day) {
		String text() {
			String s = day % 10 == 1 && day != 11 ? "st" : day % 10 == 2 && day != 12 ? "nd" : day % 10 == 3 && day != 13 ? "rd" : "th";
			return MONTHS[month - 1] + " " + day + s;
		}
	}

	static Date at(long ms) {
		long t = Math.max(0, ms - EPOCH_MS);
		int year = (int) (t / YEAR_MS) + 1;
		int month = (int) (t % YEAR_MS / MONTH_MS) + 1;
		int day = (int) (t % MONTH_MS / DAY_MS) + 1;
		return new Date(year, month, day);
	}

	/** Real milliseconds until the next Late Spring 27th starts (when the mayor changes). */
	static long msUntilMayorChange(long nowMs) {
		long pos = Math.floorMod(nowMs - EPOCH_MS, YEAR_MS);
		long target = (2 * 31 + 26) * DAY_MS;
		long d = target - pos;
		return d > 0 ? d : d + YEAR_MS;
	}
}
