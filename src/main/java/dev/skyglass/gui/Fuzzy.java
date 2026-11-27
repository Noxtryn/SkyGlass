package dev.skyglass.gui;

import java.util.Locale;

/**
 * Matching by the core letters of a name: "aote" finds Aspect Of The End (the first letters of its words), "hyp" Hyperion (the start),
 * "shrtbw" Juju Shortbow (the letters in order), "end sword" anything with both words. A better kind of match scores higher: the name
 * starts with it, then every letter at a word start, then it is a part of the name, then the letters in order with as few gaps as possible.
 * {@link Result#hits} marks the matched letters, so they can be shown.
 */
public final class Fuzzy {
	private Fuzzy() {
	}

	public record Result(int score, boolean[] hits) {
	}

	/** null when the name does not match every word of the query. */
	public static Result match(String name, String query) {
		String n = name.toLowerCase(Locale.ROOT);
		String q = query.toLowerCase(Locale.ROOT).strip();
		boolean[] hits = new boolean[n.length()];
		if (q.isEmpty()) return new Result(0, hits);
		int total = 0;
		String[] tokens = q.split("\\s+");
		for (String t : tokens) {
			int s = token(n, t, hits);
			if (s < 0) return null;
			total += s;
		}
		if (tokens.length > 1 && n.contains(q)) total += 400; // the words in this order, as they are typed
		return new Result(total / tokens.length - Math.min(60, n.length()), hits);
	}

	private static boolean wordStart(String n, int i) {
		return i == 0 || !Character.isLetterOrDigit(n.charAt(i - 1));
	}

	private static int token(String n, String t, boolean[] hits) {
		if (n.startsWith(t)) {
			for (int i = 0; i < t.length(); i++) hits[i] = true;
			return 1000;
		}
		// every letter at the start of a word, in order (the initials)
		int[] at = new int[t.length()];
		int k = 0;
		for (int i = 0; i < n.length() && k < t.length(); i++) if (wordStart(n, i) && n.charAt(i) == t.charAt(k)) at[k++] = i;
		if (k == t.length() && t.length() > 1) {
			for (int i : at) hits[i] = true;
			return 850;
		}
		int idx = n.indexOf(t);
		if (idx >= 0) {
			for (int i = 0; i < t.length(); i++) hits[idx + i] = true;
			return (wordStart(n, idx) ? 750 : 600) - Math.min(100, idx);
		}
		// the letters in order: prefer word starts and letters next to each other
		int score = 0;
		int last = -2;
		k = 0;
		boolean[] mine = new boolean[n.length()];
		for (int i = 0; i < n.length() && k < t.length(); i++) {
			if (n.charAt(i) != t.charAt(k)) continue;
			mine[i] = true;
			score += 10 + (wordStart(n, i) ? 25 : 0) + (i == last + 1 ? 20 : 0);
			last = i;
			k++;
		}
		if (k < t.length()) return -1;
		for (int i = 0; i < mine.length; i++) if (mine[i]) hits[i] = true;
		return Math.min(560, 100 + score * 8 / Math.max(1, t.length()));
	}
}
