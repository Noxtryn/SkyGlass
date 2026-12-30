package dev.skyglass.seal;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What Hypixel writes about the beach balls and what a game is worth (27.12.2026; texts and numbers as the SkyBlock wiki has them on the pages of both balls). */
final class BeachText {
	private BeachText() {
	}

	static final String BALL = "BOUNCY_BEACH_BALL", GIANT = "GIANT_BOUNCY_BEACH_BALL", TREAT = "FISHY_TREAT";
	/** More bounces than this bring no more treats. */
	static final int ENOUGH = 40;
	/** The giant ball's time, in seconds. */
	static final int GIANT_TIME = 60;

	/** How a game ended: {@code treats} below 0 when the line did not say. */
	record End(boolean giant, int bounces, int treats, int players) {
	}

	private static final Pattern START = Pattern.compile("^BOUNCE BONANZA(?: EX)?! Keep the (Giant )?Bouncy Beach Ball .*");
	private static final Pattern END = Pattern.compile("^[A-Za-z' ]+! (?:You kept the|Your|The) (Giant )?Bouncy Beach Ball .*?\\b(?:for|after) ([\\d,]+) bounces?\\b.*");
	private static final Pattern TREATS = Pattern.compile("([\\d,]+) (?:extra )?Fishy Treats?");
	private static final Pattern PLAYERS = Pattern.compile("([\\d,]+) unique players?");
	private static final Pattern COUNT = Pattern.compile("Bounces: ([\\d,]+)");
	private static final Pattern CAUGHT = Pattern.compile("^(?:[^\\w\\s:]+\\s+)?[A-Z]+(?: JUNK)? CATCH! You (?:found|caught) (?:an? |\\d+x )?(Giant )?Bouncy Beach Ball\\b.*");

	/** 1 a ball was thrown, 2 a giant one, 0 something else. */
	static int start(String t) {
		if (!t.startsWith("BOUNCE BONANZA")) return 0;
		Matcher m = START.matcher(t);
		return !m.matches() ? 0 : m.group(1) == null ? 1 : 2;
	}

	/** The end of a game, or null. */
	static End end(String t) {
		if (!t.contains("Bouncy Beach Ball")) return null;
		Matcher m = END.matcher(t);
		if (!m.matches()) return null;
		return new End(m.group(1) != null, number(m.group(2)), find(TREATS, t), find(PLAYERS, t));
	}

	/** 1 a ball came out of the water, 2 a giant one, 0 something else. */
	static int caught(String t) {
		if (!t.contains("Bouncy Beach Ball")) return 0;
		Matcher m = CAUGHT.matcher(t);
		return !m.matches() ? 0 : m.group(1) == null ? 1 : 2;
	}

	/** The bounces in the action bar, or -1. */
	static int bounces(String bar) {
		return bar.contains("Bounces: ") ? find(COUNT, bar) : -1;
	}

	private static int find(Pattern p, String t) {
		Matcher m = p.matcher(t);
		return m.find() ? number(m.group(1)) : -1;
	}

	private static int number(String s) {
		return (int) Math.min(1_000_000, Long.parseLong(s.replace(",", "")));
	}

	// ------------------------------------------------------------------------------------------------- what it brings

	/** The treats for so many bounces. */
	static int treats(int bounces) {
		if (bounces >= ENOUGH) return 20;
		if (bounces >= 28) return (bounces + 20) / 3;
		if (bounces >= 4) return (bounces + 4) / 2;
		return Math.max(1, bounces);
	}

	/** How many more bounces bring the next treat; 0 when there is none left to get. */
	static int toNext(int bounces) {
		if (bounces >= ENOUGH) return 0;
		int now = treats(bounces), more = 1;
		while (treats(bounces + more) <= now) more++;
		return more;
	}

	private static final int[] CROWD = {2, 5, 8}, FOR_CROWD = {5, 9, 12, 15};

	/** What the thrower of a giant ball gets for so many players (nobody has written down more than 15). */
	static int crowdTreats(int players) {
		int i = 0;
		while (i < CROWD.length && players >= CROWD[i]) i++;
		return FOR_CROWD[i];
	}

	/** The number of players that brings more, or 0. */
	static int nextCrowd(int players) {
		for (int n : CROWD) if (players < n) return n;
		return 0;
	}
}
