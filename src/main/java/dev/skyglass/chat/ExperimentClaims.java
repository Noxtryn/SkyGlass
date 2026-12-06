package dev.skyglass.chat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The experiments' rewards in one line (6.12.2026, docs/PHASES-53.md phase 5). Hypixel writes a line per claim - "You claimed the
 * Superpairs rewards!" (from the owner's logs) - and a round at the Experimentation Table brings three or more of them. They become one
 * line that grows while you claim: "Experiment rewards claimed: Chronomatron · Ultrasequencer · Superpairs ×2". A claim more than ten
 * minutes after the last one starts a new line. Only the counting is here; {@link ChatPipeline} puts the line in the chat.
 */
final class ExperimentClaims {
	private ExperimentClaims() {
	}

	static final long JOIN_MS = 10 * 60_000L;
	private static final Pattern CLAIM = Pattern.compile("^You claimed the (Superpairs|Chronomatron|Ultrasequencer) rewards!$");
	private static final Map<String, Integer> CLAIMS = new LinkedHashMap<>();
	private static long lastAt;

	/** The experiment a chat line claims the rewards of, or null for any other line. */
	static String experiment(String plain) {
		Matcher m = CLAIM.matcher(plain.strip());
		return m.matches() ? m.group(1) : null;
	}

	/** Counts a claim; true when it joins the line of the claims before it (that line is replaced by the longer one). */
	static boolean add(String experiment, long now) {
		boolean join = !CLAIMS.isEmpty() && now - lastAt < JOIN_MS;
		if (!join) CLAIMS.clear();
		CLAIMS.merge(experiment, 1, Integer::sum);
		lastAt = now;
		return join;
	}

	/** The line of the claims so far. */
	static String line() {
		return line(CLAIMS);
	}

	/** "Experiment rewards claimed: Chronomatron · Ultrasequencer · Superpairs ×2" - in the order they were claimed. */
	static String line(Map<String, Integer> claims) {
		StringBuilder b = new StringBuilder("Experiment rewards claimed: ");
		boolean first = true;
		for (Map.Entry<String, Integer> e : claims.entrySet()) {
			if (!first) b.append(" · ");
			first = false;
			b.append(e.getKey());
			if (e.getValue() > 1) b.append(" ×").append(e.getValue());
		}
		return b.toString();
	}

	static void reset() {
		CLAIMS.clear();
		lastAt = 0;
	}
}
