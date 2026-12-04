package dev.skyglass.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** The server's Bestiary tab and chat formats, with no Minecraft dependencies. */
final class BestiaryText {
	private BestiaryText() { }
	private static final String LEVEL = "(?:[IVXLCDM]+|[0-9]+)";
	private static final Pattern PROGRESS = Pattern.compile("^(.+?)(?: ((?-i:" + LEVEL + ")))?\\s*:\\s*(?:([\\d,]+)\\s*/\\s*([\\d,]+)|(MAX(?:ED)?)(?: OUT)?)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern MAXED = Pattern.compile("^(.+?)(?: ((?-i:" + LEVEL + ")))?\\s+MAX(?:ED)?(?: OUT)?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern CHANGE = Pattern.compile("^(.+?)\\s+(" + LEVEL + ")\\s*(?:[➜→➔⇒➝➡➞⟶]|->)\\s*(" + LEVEL + ")\\s*!?$");

	record Progress(String name, long left, String value, float fraction, int level) {
		String levelLabel() { return level < 0 ? "Lv. —" : "Lv. " + level; }
	}
	record LevelUp(String name, int from, int to) { }

	static Progress progress(String raw) {
		String text = clean(raw);
		var match = PROGRESS.matcher(text);
		if (!match.matches()) {
			var max = MAXED.matcher(text);
			return max.matches() ? new Progress(max.group(1).strip(), Long.MAX_VALUE, "MAX", 1, level(max.group(2))) : null;
		}
		String name = match.group(1).strip();
		int level = level(match.group(2));
		if (match.group(5) != null) return new Progress(name, Long.MAX_VALUE, "MAX", 1, level);
		try {
			long current = Long.parseLong(match.group(3).replace(",", "")), target = Long.parseLong(match.group(4).replace(",", ""));
			if (target <= 0) return null;
			return new Progress(name, Math.max(0, target - current), match.group(3) + "/" + match.group(4), Math.min(1, (float) current / target), level);
		} catch (NumberFormatException ignored) { return null; }
	}

	private static String clean(String raw) { return dev.skyglass.util.Rx.noCodes(raw).replace('\u00a0', ' ').strip(); }

	static int level(String token) {
		if (token == null) return -1;
		try {
			if (Character.isDigit(token.charAt(0))) return Integer.parseInt(token);
		} catch (NumberFormatException ignored) { return -1; }
		int total = 0, prev = 0;
		for (int i = token.length() - 1; i >= 0; i--) {
			int n = switch (token.charAt(i)) {
				case 'I' -> 1; case 'V' -> 5; case 'X' -> 10; case 'L' -> 50;
				case 'C' -> 100; case 'D' -> 500; case 'M' -> 1000; default -> 0;
			};
			if (n == 0) return -1;
			total += n < prev ? -n : n;
			prev = Math.max(prev, n);
		}
		return total;
	}

	/** Handles the server's centred multiline blocks and its inline form, even across separate packets. */
	static final class LevelUps {
		private static final long WINDOW = 3_000;
		private long headingAt;
		private boolean awaiting;
		private final java.util.Map<LevelUp, Long> recent = new java.util.HashMap<>();

		List<LevelUp> read(String message, long now) {
			List<LevelUp> result = new ArrayList<>();
			recent.entrySet().removeIf(e -> now - e.getValue() > WINDOW);
			if (awaiting && now - headingAt > WINDOW) awaiting = false;
			for (String raw : message.split("\\R")) {
				String line = clean(raw);
				if (line.isEmpty()) continue;
				String upper = line.toUpperCase(Locale.ROOT);
				if (upper.startsWith("BESTIARY MILESTONE")) { awaiting = false; continue; }
				if (upper.matches("BESTIARY(?: LEVEL UP)?!?")) { awaiting = true; headingAt = now; continue; }
				if (upper.startsWith("BESTIARY ")) {
					line = line.substring(9).replaceFirst("(?i)^LEVEL UP!?\\s*:?\\s*", "");
					awaiting = false;
				} else if (awaiting) {
					awaiting = false;
				} else continue;
				var m = CHANGE.matcher(line);
				if (!m.matches()) continue;
				int from = level(m.group(2)), to = level(m.group(3));
				if (from < 0 || to <= from) continue;
				LevelUp up = new LevelUp(m.group(1).strip(), from, to);
				if (recent.putIfAbsent(up, now) == null) result.add(up);
			}
			return result;
		}

		void reset() { awaiting = false; recent.clear(); }
	}
}
