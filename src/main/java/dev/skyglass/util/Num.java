package dev.skyglass.util;

import java.util.Locale;

/** Numbers as text, the one way used in many places (4.28). Pure. */
public final class Num {
	private Num() {
	}

	/** "1,234,567". */
	public static String grouped(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/** The nearest whole number, "1,234,567". */
	public static String grouped(double v) {
		return grouped(Math.round(v));
	}
}
