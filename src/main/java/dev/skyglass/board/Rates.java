package dev.skyglass.board;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.LongSupplier;

/** Counting things over time ("+12k per hour"). The clock can be replaced so the maths is testable. */
public final class Rates {
	private Rates() {
	}

	static LongSupplier clock = System::currentTimeMillis;

	public static long now() {
		return clock.getAsLong();
	}

	/**
	 * One number that changes over time (a purse, a powder). Only increases count as "gained", so spending does not eat the rate.
	 * Samples are (time, total gained so far); the rate is read between "now" and the last sample that is at least a window old.
	 */
	public static final class Series {
		private final ArrayList<double[]> samples = new ArrayList<>();
		private double last = Double.NaN;
		private double total;
		private long startedAt;

		public void observe(double value) {
			if (Double.isNaN(value)) return;
			long t = now();
			if (Double.isNaN(last)) {
				last = value;
				startedAt = t;
				samples.add(new double[] {t, 0});
				return;
			}
			if (value > last) {
				total += value - last;
				samples.add(new double[] {t, total});
				if (samples.size() > 800) samples.subList(0, 200).clear();
			}
			last = value;
		}

		public boolean started() {
			return !Double.isNaN(last);
		}

		public double value() {
			return last;
		}

		/** Everything that was gained since the first observation. */
		public double gained() {
			return total;
		}

		public long observedMs() {
			return started() ? now() - startedAt : 0;
		}

		/** Gained per hour over the last {@code windowMs} (or since the start, if that is shorter); NaN until 20 s have passed. */
		public double perHour(long windowMs) {
			if (!started()) return Double.NaN;
			long t = now();
			double baseT = startedAt;
			double baseCum = 0;
			for (double[] s : samples) {
				if (s[0] <= t - windowMs) {
					baseT = s[0];
					baseCum = s[1];
				} else break;
			}
			if (baseT < t - windowMs) baseT = t - windowMs; // the quiet time before the first sample in the window counts too
			double dt = t - baseT;
			if (t - startedAt < 20_000 || dt < 20_000) return Double.NaN;
			return (total - baseCum) / dt * 3_600_000.0;
		}
	}

	/** 1234 -> "1,234"; 12345678 -> "12.3M"; tiny values keep one decimal. */
	public static String compact(double v) {
		double a = Math.abs(v);
		String sign = v < 0 ? "-" : "";
		if (a >= 1_000_000_000) return sign + trim(a / 1_000_000_000) + "B";
		if (a >= 1_000_000) return sign + trim(a / 1_000_000) + "M";
		if (a >= 10_000) return sign + trim(a / 1_000) + "k";
		if (a >= 1000) return sign + String.format(Locale.ROOT, "%,d", Math.round(a));
		return sign + (a == Math.rint(a) ? String.valueOf((long) a) : String.format(Locale.ROOT, "%.1f", a));
	}

	private static String trim(double v) {
		String s = v >= 100 ? String.format(Locale.ROOT, "%.0f", v) : v >= 10 ? String.format(Locale.ROOT, "%.1f", v) : String.format(Locale.ROOT, "%.2f", v);
		if (s.indexOf('.') >= 0) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		return s;
	}

	/** "+12.3k/h" for a finite positive rate, otherwise an empty string. */
	public static String perHourText(double perHour) {
		if (Double.isNaN(perHour) || Double.isInfinite(perHour) || perHour < 0.5) return "";
		return "+" + compact(perHour) + "/h";
	}

	/** 3725000 -> "1h 2m", 95000 -> "1m 35s", 8000 -> "8s". */
	public static String duration(long ms) {
		if (ms < 0) return "?";
		long s = ms / 1000;
		if (s >= 86400) return (s / 86400) + "d " + ((s % 86400) / 3600) + "h";
		if (s >= 3600) return (s / 3600) + "h " + ((s % 3600) / 60) + "m";
		if (s >= 60) return (s / 60) + "m " + (s % 60) + "s";
		return s + "s";
	}

	/** m:ss for short timers. */
	public static String clockText(long ms) {
		if (ms < 0) return "?";
		long s = ms / 1000;
		return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
	}
}
