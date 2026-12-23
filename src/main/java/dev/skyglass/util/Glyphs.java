package dev.skyglass.util;

/**
 * Hypixel's own signs (23.12.2026). The server writes its stat signs as letters of a font of its own now, in Unicode's private range: the heart
 * behind a health is U+E010 and no longer "❤". They stand in the game's log and in the patterns of the SkyHanni-REPO (MIT). With the old heart
 * nothing was found any more: the health bar had no number, a mob's tag no health. SkyGlass goes on comparing with the old signs - what it reads
 * from the server is translated here, letter by letter, so every place in the text stays where it is. Only for reading: what you see is Hypixel's.
 */
public final class Glyphs {
	private Glyphs() {
	}

	private static final char FIRST = '\uE000', LAST = '\uF8FF';
	/** From U+E000 on: the old sign, or 0 for one SkyGlass never looks for. */
	private static final char[] OLD = new char[0x100];

	static {
		OLD[0x03] = '✎'; // Intelligence, mana
		OLD[0x08] = '❈'; // Defense
		OLD[0x0D] = '❁'; // Strength
		OLD[0x10] = '❤'; // Health
		OLD[0x18] = OLD[0x7F] = 'ൠ'; // a pest
		OLD[0x1A] = '✯'; // Magic Find
		OLD[0x20] = 'ф'; // the time left in the Rift
		OLD[0x28] = '♨'; // Vitality
		OLD[0x67] = '⏣'; // a place
	}

	/** The text with the old signs: as long as before, letter for letter. The same string when there is nothing to translate. */
	public static String old(String s) {
		if (s == null) return null;
		char[] out = null;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			int at = c - FIRST;
			if (at < 0 || at >= OLD.length || OLD[at] == 0) continue;
			if (out == null) out = s.toCharArray();
			out[i] = OLD[at];
		}
		return out == null ? s : new String(out);
	}

	/**
	 * The text without any of these signs, the blank behind one gone with it: for a line that is known by how it begins ("\uE02A TROPHY FISH! You
	 * caught ..."), and for one that is shown in SkyGlass's own letters. The same string when there is none.
	 */
	public static String none(String s) {
		if (s == null) return null;
		StringBuilder out = null;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c < FIRST || c > LAST) {
				if (out != null) out.append(c);
				continue;
			}
			if (out == null) out = new StringBuilder(s.length()).append(s, 0, i);
			boolean gap = out.isEmpty() || out.charAt(out.length() - 1) == ' ';
			if (gap && i + 1 < s.length() && s.charAt(i + 1) == ' ') i++;
		}
		return out == null ? s : out.toString();
	}
}
