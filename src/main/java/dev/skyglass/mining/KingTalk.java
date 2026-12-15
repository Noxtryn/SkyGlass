package dev.skyglass.mining;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads, from chat lines and name tags, which King of the Royal Palace spoke or stands there. Plain text only (colour codes removed).
 * <p>
 * What is known for sure: NPCs speak as "[NPC] Name: text" (SkyHanni-REPO, MIT: e.g. "[NPC] King Yolkar: ..."), the Kings' names
 * (SkyblockRepo, MIT) and the King Talisman line (SkyHanni-REPO, MIT). Whether a palace King's line says "King Emkam" or "Emkam" is not
 * recorded yet, so both are taken - "King X" for any X on the Dwarven Mines (new Kings are learned), the bare name only for a known King.
 * The caller checks the island: King Yolkar speaks in the Crystal Hollows.
 */
public final class KingTalk {
	private KingTalk() {
	}

	private static final Pattern NPC = Pattern.compile("^\\[NPC] (King )?([A-Z][A-Za-z]+): .+");
	private static final Pattern TAG = Pattern.compile("^(?:King )?([A-Z][A-Za-z]+)$");
	private static final Pattern TAG_KING = Pattern.compile("^King ([A-Z][A-Za-z]+)$");
	/** Kings that are not the Royal Palace's (they speak elsewhere). */
	private static final Set<String> OTHERS = Set.of("Yolkar", "Minos");
	public static final String TALISMAN = "You have received a King Talisman!";

	/** The palace King who says this chat line, or null. {@code known}: the Kings' names. */
	public static String speaker(String plain, Set<String> known) {
		if (plain == null || !plain.startsWith("[NPC] ")) return null;
		Matcher m = NPC.matcher(plain);
		if (!m.matches()) return null;
		String name = m.group(2);
		if (OTHERS.contains(name)) return null;
		return m.group(1) != null || known.contains(name) ? name : null;
	}

	/** The King a name tag shows ("King Emkam", or a known bare name), or null. */
	public static String onTag(String plain, Set<String> known) {
		if (plain == null) return null;
		String s = plain.strip();
		Matcher k = TAG_KING.matcher(s);
		if (k.matches()) return OTHERS.contains(k.group(1)) ? null : k.group(1);
		Matcher m = TAG.matcher(s);
		return m.matches() && known.contains(m.group(1)) ? m.group(1) : null;
	}

	public static boolean talisman(String plain) {
		return plain != null && plain.strip().equals(TALISMAN);
	}
}
