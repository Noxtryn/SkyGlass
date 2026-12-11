package dev.skyglass.garden;

import dev.skyglass.data.Prices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pests by kind (1.58): every "You received 3x Enchanted Potato for killing a Slug!" line is counted for the session - how many of a
 * kind you killed and what their drops were worth ({@link Visitors#price}: on an Ironman profile what the NPC pays) - and shown as rows
 * of the profit card on the Garden ({@link #rows}), in place of its single "Pests killed" row. The drops are in the card's item list
 * already, so nothing is added to its total. A line that does not match changes nothing.
 */
public final class PestProfit {
	private PestProfit() {
	}

	private static final Pattern KILL = Pattern.compile("You received (\\d[\\d,]*)x (.+?) for killing an? (.+?)!");
	/** Kind -> {kills, coins}. */
	private static final Map<String, double[]> SESSION = new LinkedHashMap<>();
	private static final int RED = 0xFFFF8A80;

	/** A pest's kill line (board/BoardTracker hands over the lines it counts as pest kills). */
	public static void onChat(String plain) {
		Matcher m = KILL.matcher(plain);
		if (!m.find()) return;
		long n;
		try {
			n = Long.parseLong(m.group(1).replace(",", ""));
		} catch (NumberFormatException e) {
			return;
		}
		String kind = m.group(3).trim();
		if (kind.isEmpty() || kind.length() > 24 || SESSION.size() > 40 && !SESSION.containsKey(kind)) return;
		double[] s = SESSION.computeIfAbsent(kind, k -> new double[2]);
		s[0]++;
		s[1] += Math.max(0, Visitors.price(m.group(2).trim())) * n;
	}

	public static boolean any() {
		return !SESSION.isEmpty();
	}

	/** A new session (/skyglass profit reset). */
	public static void reset() {
		SESSION.clear();
	}

	/** The rows of the profit card, the kind that brought most first: "Slug ×12" and what its drops were worth. */
	public static void rows(dev.skyglass.ui.Widget w) {
		List<Map.Entry<String, double[]>> l = new ArrayList<>(SESSION.entrySet());
		l.sort((a, b) -> Double.compare(b.getValue()[1], a.getValue()[1]));
		int shown = 0;
		for (Map.Entry<String, double[]> e : l) {
			if (shown++ >= 6) break; // the card stays short: the six best kinds
			double[] s = e.getValue();
			w.row(null, e.getKey() + " ×" + (int) s[0], RED, s[1] >= 1 ? "+" + Prices.fmt(s[1]) : "-", "").sign(dev.skyglass.ui.Signs.BUG);
		}
	}
}
