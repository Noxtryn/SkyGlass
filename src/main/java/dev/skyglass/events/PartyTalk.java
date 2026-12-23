package dev.skyglass.events;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a chat line says about Diana's mobs (6.4): who wrote it and where, the place and the mob it names - in whatever way it is
 * written -, that a mob is down, that a player died, a "!" command. Pure text logic, no game ({@code PartyTalkTest}).
 *
 * <p>The wording other mods use (SBO's share and death lines) are facts of the chat, see {@code data/diana.NOTICE.txt}.
 */
final class PartyTalk {
	private PartyTalk() {
	}

	static final int PARTY = 0, COOP = 1, PUBLIC = 2;

	/** A player's line: who wrote it, the text, and where ({@link #PARTY}, {@link #COOP}, {@link #PUBLIC}). */
	record Line(String who, String text, int channel) {
	}

	/** A place in a line, the mob it names (null: none) and the health it tells ("12%", "" when it tells none). */
	record Share(int x, int y, int z, String mob, String health) {
	}

	/**
	 * A mob is down: which, where it had been told of (null: the line does not say), whose it was (null: the writer's), on which server
	 * ("": not said), how long it took ("": not said) and whether the line is meant for mods only.
	 */
	record Down(String mob, Share at, String owner, String server, String took, boolean quiet) {
	}

	/** A "!" command and its argument (null: none). */
	record Cmd(String name, String arg) {
	}

	// ------------------------------------------------------------------------------------------------ whose line, and where

	private static final String NAME = "(\\w{2,16})";
	// Hypixel writes the channel as "Party >" or, with its short channel names, as "P >" (the owner's log, 1.12.2026)
	private static final Pattern PARTY_LINE = Pattern.compile("^(?:Party|P) > (?:\\[[^\\]]+] )?" + NAME + "[^:]{0,20}: (.*)$");
	private static final Pattern COOP_LINE = Pattern.compile("^Co-?op > (?:\\[[^\\]]+] )?" + NAME + "[^:]{0,20}: (.*)$");
	/** "[280] ⚔ [MVP+] Steve ♲ [TAG]: ..." - level, emblem, rank, sign and guild tag each may be missing. */
	private static final Pattern PUBLIC_LINE = Pattern.compile("^(?!\\[(?:NPC|BOSS|SECURITY|STATUE|CROWD|SKULL|PET)])(?:\\[\\d{1,4}] )?(?:[^\\s\\w\\[]{1,3} )?(?:\\[[^\\]\\[]{2,16}] )?"
			+ NAME + "(?: [^\\s\\w\\[:]{1,3})?(?: \\[[^\\]\\[]{1,12}])?: (.*)$");

	/** Who wrote a chat line, what and where; null for every other line (guild lines too: a guild is spread over many servers). */
	static Line line(String chat) {
		if (chat == null) return null;
		Matcher m = PARTY_LINE.matcher(chat);
		if (m.matches()) return new Line(m.group(1), m.group(2).strip(), PARTY);
		m = COOP_LINE.matcher(chat);
		if (m.matches()) return new Line(m.group(1), m.group(2).strip(), COOP);
		m = PUBLIC_LINE.matcher(chat);
		return m.matches() ? new Line(m.group(1), m.group(2).strip(), PUBLIC) : null;
	}

	// ------------------------------------------------------------------------------------------------ the mob

	private static final String[] MOBS = {"Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Minotaur", "Minos Champion", "Gaia Construct"};
	/** One group per mob, whole words only: "InquisKing" is a player's name, "Manti-core" an item. */
	private static final String WORDS = "(?<![a-z0-9_])(?:(minos inquisitors?|inquisitors?|inquis|inqs?)|(sphinx(?:es)?|sphynx)|(king minos|minos king|kings?)"
			+ "|(manticores?|mantis?(?!-))|(minotaurs?)|(minos champions?|champions?|champs?)|(gaia constructs?|gaias?))(?![a-z0-9_])";
	private static final Pattern MOB = Pattern.compile(WORDS, Pattern.CASE_INSENSITIVE);

	/** The mob a text names first ("Inquisitor", "inq", "King Minos" ...), or null. */
	static String mob(String text) {
		Matcher m = MOB.matcher(text);
		if (!m.find()) return null;
		for (int i = 0; i < MOBS.length; i++) if (m.group(i + 1) != null) return MOBS[i];
		return null;
	}

	// ------------------------------------------------------------------------------------------------ the place

	private static final String N = "(-?\\d{1,8}(?:\\.\\d+)?)", BETWEEN = "\\s*[,;/|]?\\s*";
	/** For numbers without their letters: something has to stand between them. */
	private static final String SHORT = "(-?\\d{1,3}(?:\\.\\d+)?)", APART = "(?:\\s*[,;/|]\\s*|\\s+)";
	/** "x: 12, y: 70, z: -3", "X:12 Y:70 Z:-3", "x12 y70 z-3", "x=12;y=70;z=-3". */
	private static final Pattern NAMED = Pattern.compile("(?<![a-z0-9_])x\\s*[:=]?\\s*" + N + BETWEEN + "y\\s*[:=]?\\s*" + N + BETWEEN + "z\\s*[:=]?\\s*" + N, Pattern.CASE_INSENSITIVE);
	/** "... at Coords 40 110 90". */
	private static final Pattern AT = Pattern.compile("\\b(?:coords?|coordinates|cords?)\\b[:\\s]*" + N + APART + N + APART + N, Pattern.CASE_INSENSITIVE);
	/** Three numbers alone: "12 70 -3", "(12, 70, -3)", "12/70/-3". */
	private static final Pattern BARE = Pattern.compile("(?<![\\w.,%-])" + SHORT + APART + SHORT + APART + SHORT + "(?![\\w%]|\\.\\d|,\\d)");
	private static final Pattern HEALTH = Pattern.compile("(?<![\\w.])(\\d{1,3})%");

	/** The place a line carries, with the mob it names; null when it carries none. Three bare numbers only count next to a mob's name. */
	static Share share(String text) {
		if (text == null) return null;
		String said = payload(text), mob = mob(said);
		Matcher m = NAMED.matcher(said);
		boolean bare = false;
		if (!m.find()) {
			m = AT.matcher(said);
			if (!m.find()) {
				if (mob == null) return null;
				m = BARE.matcher(said);
				bare = true;
				if (!m.find()) return null;
			}
		}
		try {
			double x = Double.parseDouble(m.group(1)), y = Double.parseDouble(m.group(2)), z = Double.parseDouble(m.group(3));
			if (Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000 || y < -64 || y > 400) return null;
			if (bare && (Math.abs(x) > 400 || Math.abs(z) > 400 || y < 30 || y > 220)) return null; // not a place in the Hub: some other three numbers
			return new Share((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z), mob, health(said));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** The health a line tells ("Minos Inquisitor 12% - 1.2M left | x: ..."), or "". */
	static String health(String text) {
		Matcher m = HEALTH.matcher(text);
		return m.find() && Integer.parseInt(m.group(1)) <= 100 ? Integer.parseInt(m.group(1)) + "%" : "";
	}

	// ------------------------------------------------------------------------------------------------ what SkyGlass adds behind a place

	private static final Pattern OWNER = Pattern.compile("(?:^|\\|)\\s*owner: (\\w{2,16})(?=\\s*(?:\\||$))", Pattern.CASE_INSENSITIVE);
	private static final Pattern SERVER = Pattern.compile("(?:^|\\|)\\s*server: ([a-zA-Z0-9_-]{1,32})(?=\\s*(?:\\||$))", Pattern.CASE_INSENSITIVE);

	/** A line without its "owner:" and "server:" parts: a name in them must not be read as a mob. */
	private static String payload(String text) {
		Matcher owner = OWNER.matcher(text), server = SERVER.matcher(text);
		int end = text.length();
		if (owner.find()) end = Math.min(end, owner.start());
		if (server.find()) end = Math.min(end, server.start());
		return text.substring(0, end);
	}

	static String owner(String text) {
		Matcher m = OWNER.matcher(text);
		return m.find() ? m.group(1) : null;
	}

	static String server(String text) {
		Matcher m = SERVER.matcher(text);
		return m.find() ? m.group(1) : "";
	}

	// ------------------------------------------------------------------------------------------------ down

	private static final String RARE = "(Minos Inquisitor|King Minos|Manticore|Sphinx)";
	/** SBO's three: "[SBO] Took 12.3s to kill the Sphinx!", "[SBO] Sphinx killed in 12.3s", "[SBO] Sphinx died". */
	private static final Pattern TOOK = Pattern.compile("^\\[SBO] Took (.+?) to kill the " + RARE + "!.*$");
	private static final Pattern KILLED_IN = Pattern.compile("^\\[SBO] " + RARE + " killed in (\\d+(?:\\.\\d+)?[dhms](?: \\d+[dhms])*).*$");
	private static final Pattern DIED = Pattern.compile("^\\[SBO] " + RARE + " died(?: ~[a-z0-9]{4,})?$");
	private static final Pattern DEAD = Pattern.compile("\\b(?:down(?! to\\b)|dead|died|killed)\\b(?! by\\b)", Pattern.CASE_INSENSITIVE);
	private static final Pattern NOT_YET = Pattern.compile("\\b(?:not|isn'?t|almost|nearly|half|soon|before)\\b", Pattern.CASE_INSENSITIVE);
	/** Without a place only a plain report counts: "inq dead", "the sphinx is down gg" - not "killed 3 sphinx today" and no question. */
	private static final Pattern REPORT = Pattern.compile("^\\W*(?:(?:the|my|your|our) )?" + WORDS + "(?: (?:is|was|has|got|just|already|now))* (?:down|dead|died|killed|gone)\\b(?! (?:by|to)\\b)[^?]{0,12}$",
			Pattern.CASE_INSENSITIVE);

	/** A line that says a mob is down - SBO's, SkyGlass's or a player's own words ("inq dead"); null for every other line. */
	static Down down(String text) {
		if (text == null) return null;
		Matcher m = DIED.matcher(text);
		if (m.matches()) return new Down(m.group(1), null, null, "", "", true);
		m = TOOK.matcher(text);
		if (m.matches()) return new Down(m.group(2), null, null, "", m.group(1), false);
		m = KILLED_IN.matcher(text);
		if (m.matches()) return new Down(m.group(1), null, null, "", m.group(2), false);
		String said = payload(text);
		if (NOT_YET.matcher(said).find()) return null;
		Share at = share(text);
		if (at == null ? !REPORT.matcher(said).matches() : at.mob() == null || !DEAD.matcher(said).find()) return null;
		return new Down(at == null ? mob(said) : at.mob(), at, owner(text), server(text), "", false);
	}

	/** Hypixel's death lines; the same sign stands before a player who came back, which is none. */
	private static final Pattern FELL = Pattern.compile("^☠ (\\w{1,16}) (?!reconnected|disconnected|rejoined|joined|left|is )\\S.*$");

	/** The player a "☠ Steve was killed by ..." line tells of ("You": yourself), or null. */
	static String fallen(String chat) {
		if (chat == null || chat.isEmpty() || chat.charAt(0) != '☠') return null;
		Matcher m = FELL.matcher(chat);
		return m.matches() ? m.group(1) : null;
	}

	private static final Pattern ASSIST = Pattern.compile("^LOOT SHARE!? You received .*? for assisting (?:\\[[^\\]]+] )?(\\w{2,16})");

	/** The player a loot share line says you helped, or null. */
	static String assisted(String chat) {
		if (chat == null || !chat.startsWith("LOOT SHARE")) return null;
		Matcher m = ASSIST.matcher(chat);
		return m.find() ? m.group(1) : null;
	}

	// ------------------------------------------------------------------------------------------------ commands

	/** A line's command and its argument ("!since chim" -> {"since", "chim"}), or null. Letters and digits only in the name. */
	static Cmd command(String text) {
		if (text == null || text.length() < 2 || text.charAt(0) != '!') return null;
		String[] parts = text.substring(1).split("\\s+", 3);
		String name = parts[0].toLowerCase(Locale.ROOT);
		if (name.isEmpty() || name.length() > 22) return null;
		for (int i = 0; i < name.length(); i++) {
			char ch = name.charAt(i);
			if ((ch < 'a' || ch > 'z') && (ch < '0' || ch > '9')) return null;
		}
		return new Cmd(name, parts.length > 1 && !parts[1].isEmpty() ? parts[1] : null);
	}
}
