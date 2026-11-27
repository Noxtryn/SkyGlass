package dev.skyglass.events;

/**
 * SkyBlock time: 1 day = 20 real minutes (1 hour = 50 seconds), 31 days a month, 12 months a year (124 real hours), counted from
 * 2019-06-11 17:55:00 UTC. Every SkyBlock day therefore starts at :15, :35 or :55 of a real hour.
 */
public final class SbTime {
	private SbTime() {
	}

	public static final long EPOCH_MS = 1_560_275_700_000L;
	public static final long HOUR_MS = 50_000L;
	public static final long DAY_MS = 20 * 60_000L;
	public static final long MONTH_MS = 31 * DAY_MS;
	public static final long YEAR_MS = 12 * MONTH_MS;

	public static final String[] MONTHS = {"Early Spring", "Spring", "Late Spring", "Early Summer", "Summer", "Late Summer", "Early Autumn", "Autumn",
			"Late Autumn", "Early Winter", "Winter", "Late Winter"};

	/** Year (from 1), month 1..12, day 1..31, hour 0..23, minute 0..59 at real time {@code ms}. */
	public record Date(int year, int month, int day, int hour, int minute) {
		public String text() {
			return MONTHS[month - 1] + " " + day + suffix(day);
		}

		public String clock() {
			int h12 = hour % 12 == 0 ? 12 : hour % 12;
			return h12 + ":" + (minute < 10 ? "0" : "") + minute + (hour < 12 ? "am" : "pm");
		}
	}

	public static String suffix(int day) {
		if (day % 100 >= 11 && day % 100 <= 13) return "th";
		return switch (day % 10) {
			case 1 -> "st";
			case 2 -> "nd";
			case 3 -> "rd";
			default -> "th";
		};
	}

	public static Date at(long ms) {
		long t = Math.max(0, ms - EPOCH_MS);
		int year = (int) (t / YEAR_MS) + 1;
		int month = (int) (t % YEAR_MS / MONTH_MS) + 1;
		int day = (int) (t % MONTH_MS / DAY_MS) + 1;
		long inDay = t % DAY_MS;
		int hour = (int) (inDay / HOUR_MS);
		int minute = (int) (inDay % HOUR_MS * 60 / HOUR_MS);
		return new Date(year, month, day, hour, minute);
	}

	/** Real time when the given SkyBlock day of the year (month 1..12, day 1..31) starts in the year that contains {@code ms}. */
	public static long yearStart(long ms) {
		return EPOCH_MS + Math.floorDiv(ms - EPOCH_MS, YEAR_MS) * YEAR_MS;
	}

	public static long dayOfYear(int month, int day) {
		return ((month - 1) * 31L + (day - 1)) * DAY_MS;
	}
}
