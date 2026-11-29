package dev.skyglass.board;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The kills of one mob family from the tab list's bestiary widget - "Zealot 12: 1,234/2,500" - (1.57.0). Only your own kills move that
 * number, so it tells your kills from the ones other players make next to you. A family the widget does not show (or shows as MAX)
 * gives nothing, and {@link #live()} says so: then the caller counts its own way.
 */
public final class BestiaryWatch {
	private final Pattern line;
	private int level = -1;
	private long kills = -1, at;

	public BestiaryWatch(String family) {
		line = Pattern.compile("^" + Pattern.quote(family) + " ([IVXLCDM]+|\\d+): ([\\d,]+)/");
	}

	/** The kills added since the last read; 0 when there are none or the widget does not show the family. */
	public int read() {
		TabInfo tab = BoardReader.tab();
		if (tab == null) return 0;
		for (String l : tab.lines("bestiary")) {
			Matcher m = line.matcher(l.strip());
			if (!m.find()) continue;
			int lv = roman(m.group(1));
			long k;
			try {
				k = Long.parseLong(m.group(2).replace(",", ""));
			} catch (NumberFormatException e) {
				return 0;
			}
			long now = System.currentTimeMillis();
			boolean gap = now - at >= 15_000; // back after a while: only a new starting point
			int add = 0;
			if (kills >= 0 && !gap) {
				long d = lv == level ? k - kills : lv > level ? k : 0;
				if (d > 0 && d < 500) add = (int) d;
			}
			level = lv;
			kills = k;
			at = now;
			return add;
		}
		return 0;
	}

	/** Whether the widget showed the family in the last 15 seconds: its kills are then the ones that count. */
	public boolean live() {
		return System.currentTimeMillis() - at < 15_000;
	}

	private static int roman(String s) {
		if (s.chars().allMatch(Character::isDigit)) return Integer.parseInt(s);
		int v = 0, prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int d = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				case 'C' -> 100;
				case 'D' -> 500;
				case 'M' -> 1000;
				default -> 0;
			};
			v += d < prev ? -d : d;
			prev = Math.max(prev, d);
		}
		return v;
	}
}
