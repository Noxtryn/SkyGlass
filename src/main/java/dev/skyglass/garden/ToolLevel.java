package dev.skyglass.garden;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The level of a farming tool as its lore says it (6.12.2026; from the owner's own tools): "Level 45 -> 46   (2.8M/3.5M)" over "80.53%",
 * "Level 50 (MAX!)   (39.4k/200k)" over "19.7%", and "OVERCLOCK REQUIRED!" when a full level waits for an Overclock.
 */
record ToolLevel(int level, boolean max, double pct, boolean overclock) {
	private static final Pattern LEVEL = Pattern.compile("^Level (\\d{1,3})( -> \\d{1,3}| \\(MAX!\\))\\s+\\([^/()]+/[^/()]+\\)$");
	private static final Pattern PERCENT = Pattern.compile("^(\\d{1,3}(?:\\.\\d+)?)%$");

	/** The tool's level, or null when the lore has none. */
	static ToolLevel of(List<String> lore) {
		for (int i = 0; i < lore.size(); i++) {
			Matcher m = LEVEL.matcher(lore.get(i).strip());
			if (!m.matches()) continue;
			double pct = -1;
			boolean overclock = false;
			for (int k = i + 1; k < lore.size() && k <= i + 2; k++) {
				String l = lore.get(k).strip();
				Matcher p = PERCENT.matcher(l);
				if (p.matches()) pct = Double.parseDouble(p.group(1));
				else if (l.equals("OVERCLOCK REQUIRED!")) overclock = true;
			}
			return new ToolLevel(Integer.parseInt(m.group(1)), m.group(2).contains("MAX"), pct, overclock);
		}
		return null;
	}

	/** "45 · 81%"; "Overclock" when the level is full and waits for one. */
	String label() {
		return overclock ? "Overclock" : pct < 0 ? String.valueOf(level) : level + " · " + Math.round(pct) + "%";
	}
}
