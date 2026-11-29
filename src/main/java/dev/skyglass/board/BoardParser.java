package dev.skyglass.board;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sorts the sidebar lines of Hypixel SkyBlock into a {@link BoardState}. Works on plain text (formatting codes already gone);
 * what it does not know ends up in {@code extras}, so a changed server layout never loses a line, it only shows up less pretty.
 */
public final class BoardParser {
	private BoardParser() {
	}

	private static final Pattern DATE = Pattern.compile("^(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s*(\\S*)$");
	private static final Pattern SB_DATE = Pattern.compile("^((?:Early|Late)\\s+)?(Spring|Summer|Autumn|Winter)\\s+\\d{1,2}(?:st|nd|rd|th)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TIME = Pattern.compile("^(\\d{1,2}:\\d{2}\\s*(?:am|pm))\\s*(\\S*)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern LOCATION = Pattern.compile("^([⏣ф])\\s*(.+)$");
	private static final Pattern STAT = Pattern.compile("^([A-Za-z][A-Za-z ]{1,20}):\\s*(.+?)(?:\\s*\\(([+-][^)]+)\\))?$");
	private static final Pattern PROGRESS = Pattern.compile("^\\(?([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)\\)?\\s*(.*)$");
	private static final Pattern STATUS = Pattern.compile("^(Slay the boss|Boss slain|Talk to|\\(?\\d)", Pattern.CASE_INSENSITIVE);
	private static final Pattern OBJECTIVE = Pattern.compile("^Objectives?:?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern JUNK = Pattern.compile("[ሀ-᎟​-‏-\uD800-\uDFFF\\x{10000}-\\x{10FFFF}§]");

	private enum Section { NONE, SLAYER, OBJECTIVE }

	private static final Pattern SPACES = Pattern.compile("\\s+");
	private static final Pattern POWDER_GLYPH = Pattern.compile("^[\u1805\u1845]\\s*");

	/**
	 * Drops colour codes, the symbols Hypixel hides in lines to keep them unique (private-use characters and emoji) and extra blanks. The
	 * emoji are matched as whole code points by {@code \x{10000}-\x{10FFFF}} in {@link #JUNK} (1.56.29): a regex reads an emoji as one code
	 * point, so the surrogate range alone never matched one.
	 */
	public static String clean(String raw) {
		if (raw == null) return "";
		String s = dev.skyglass.util.Rx.noCodes(raw);
		s = JUNK.matcher(s).replaceAll("");
		return SPACES.matcher(s).replaceAll(" ").trim();
	}

	public static BoardState parse(String title, List<String> rawLines) {
		BoardState st = new BoardState();
		st.title = clean(title);
		Section sec = Section.NONE;
		int slayerLine = 0;
		boolean afterTime = false; // the line right behind the clock is the place, even when Hypixel's symbol in front of it was dropped as junk
		for (String raw : rawLines) {
			String line = POWDER_GLYPH.matcher(clean(raw)).replaceFirst(""); // the powder glyph in front of "Mithril Powder: ..."
			if (line.isEmpty()) {
				sec = Section.NONE;
				continue;
			}
			st.lines.add(line);
			if (line.toLowerCase().contains("hypixel.net")) {
				st.footer = line;
				sec = Section.NONE;
				continue;
			}
			if (line.equalsIgnoreCase("Slayer Quest")) {
				sec = Section.SLAYER;
				slayerLine = 0;
				continue;
			}
			if (OBJECTIVE.matcher(line).matches()) {
				sec = Section.OBJECTIVE;
				continue;
			}
			if (sec == Section.SLAYER) {
				if (slayerLine == 0 && !STATUS.matcher(line).find()) st.slayerBoss = line;
				else readSlayerStatus(st, line);
				slayerLine++;
				continue;
			}
			if (sec == Section.OBJECTIVE) {
				st.objective.add(line);
				continue;
			}
			Matcher m;
			boolean wantPlace = afterTime && st.location.isEmpty();
			afterTime = false;
			if ((m = DATE.matcher(line)).matches() && st.date.isEmpty()) {
				st.date = m.group(1);
				st.lobby = m.group(2);
			} else if (SB_DATE.matcher(line).matches()) {
				st.skyblockDate = line;
			} else if ((m = TIME.matcher(line)).matches()) {
				st.time = m.group(1).replace(" ", "");
				if (!m.group(2).isEmpty()) st.time += " " + m.group(2);
				afterTime = true;
			} else if (wantPlace && !LOCATION.matcher(line).matches() && !line.contains(":") && !line.contains("/") && line.length() <= 36 && Character.isLetter(line.charAt(0))) {
				st.locationIcon = "";
				st.location = line;
			} else if ((m = LOCATION.matcher(line)).matches()) {
				st.locationIcon = m.group(1);
				st.location = m.group(2);
			} else if ((m = STAT.matcher(line)).matches() && BoardState.Stat.byLabel(m.group(1).trim()) != null) {
				st.stats.put(BoardState.Stat.byLabel(m.group(1).trim()), new BoardState.Entry(m.group(2).trim(), m.group(3) == null ? "" : m.group(3)));
			} else if ((m = STAT.matcher(line)).matches() && m.group(1).trim().toLowerCase().endsWith(" essence")) {
				st.essence.put(m.group(1).trim(), new BoardState.Entry(m.group(2).trim(), m.group(3) == null ? "" : m.group(3)));
			} else {
				st.extras.add(line);
			}
		}
		String t = st.title.toUpperCase();
		st.skyblock = t.contains("SKYBLOCK") || t.contains("RIFT") || (!st.skyblockDate.isEmpty() && !st.time.isEmpty());
		return st;
	}

	private static void readSlayerStatus(BoardState st, String line) {
		st.slayerStatus = line;
		Matcher p = PROGRESS.matcher(line);
		if (p.matches()) {
			double cur = number(p.group(1));
			double need = number(p.group(2));
			if (!Double.isNaN(cur) && !Double.isNaN(need) && need > 0) {
				st.slayerCurrent = cur;
				st.slayerNeeded = need;
				st.slayerStatus = p.group(3).isEmpty() ? "XP" : p.group(3);
			}
		}
	}

	/** "1,234,567" -> 1234567; "12.5M" -> 12500000; NaN when there is no number at the start. */
	public static double number(String s) {
		if (s == null) return Double.NaN;
		Matcher m = dev.skyglass.util.Rx.p("^([+-]?)\\s*([\\d,]*\\.?\\d+)\\s*([kKmMbB]?)").matcher(s.trim());
		if (!m.find()) return Double.NaN;
		try {
			double v = Double.parseDouble(m.group(2).replace(",", ""));
			switch (m.group(3).toLowerCase()) {
				case "k" -> v *= 1_000;
				case "m" -> v *= 1_000_000;
				case "b" -> v *= 1_000_000_000;
				default -> {
				}
			}
			return m.group(1).equals("-") ? -v : v;
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}
}
