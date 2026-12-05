package dev.skyglass.board;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SkyBlock XP gains (5.2, phase 11): the action bar's "+5 SkyBlock XP (HOTM Progression) (85/100)" stands a few seconds as a line on the
 * scoreboard - "SkyBlock XP  +5 · HOTM Progression". Nothing in the chat.
 */
public final class SbXp {
	private SbXp() {
	}

	private static final Pattern GAIN = Pattern.compile("\\+(\\d[\\d,]*) SkyBlock XP(?: \\(([^)]+)\\))?");
	/** How long a gain stays on the board. */
	static final long SHOWN_MS = 8000;
	private static String shown = "";
	private static long at;

	/** "+5 · HOTM Progression" from an action bar text; null when it has no SkyBlock XP. */
	static String gain(String plain) {
		Matcher m = GAIN.matcher(plain);
		if (!m.find()) return null;
		String what = m.group(2);
		return "+" + m.group(1) + (what == null || what.isBlank() || what.matches("[\\d,/]+") ? "" : " · " + what.strip());
	}

	public static void onActionBar(String plain) {
		if (plain == null || !plain.contains("SkyBlock XP")) return;
		String g = gain(plain);
		if (g == null) return;
		shown = g;
		at = System.currentTimeMillis();
	}

	/** The gain to show now, or null when the last one is older than a few seconds. */
	public static String now() {
		return at > 0 && System.currentTimeMillis() - at < SHOWN_MS ? shown : null;
	}
}
