package dev.skyglass.mining;

import dev.skyglass.data.Prices;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The best that corpses and excavations gave this session (15.12.2026, phase 4 of docs/PHASES-MINING.md), the most valuable piece first: up to
 * three rows of the mining card. A fossil stands there whatever it is worth - it is for the Museum and the pets, not for coins.
 */
public final class Finds {
	private Finds() {
	}

	/** An item: how many, and what one is worth. */
	static final class Find {
		final String name;
		long count;
		double each;

		Find(String name) {
			this.name = name;
		}

		boolean fossil() {
			return name.endsWith(" Fossil") || name.equals("Fossil the Fish");
		}
	}

	private static final Map<String, Find> ALL = new HashMap<>();
	private static final Pattern LINE = Pattern.compile("^(?:\\+?(\\d[\\d,]{0,11})x? )?[^\\p{L}\\d]*(\\p{L}.*?)(?: x(\\d[\\d,]{0,11}))?$");
	private static List<Find> best;

	/** A reward line ("☘ Fine Citrine Gemstone x2") and what all of it is worth. */
	static void add(String line, double worth) {
		Matcher m = LINE.matcher(line.strip());
		if (!m.matches()) return;
		String n = m.group(3) != null ? m.group(3) : m.group(1);
		long count = n == null ? 1 : Math.max(1, Long.parseLong(n.replace(",", "")));
		Find f = new Find(m.group(2));
		if (worth < 1 && !f.fossil()) return; // powder, XP, or nobody knows
		f = ALL.computeIfAbsent(f.name, k -> new Find(k));
		f.count += count;
		f.each = worth / count;
		best = null;
	}

	static void reset() {
		ALL.clear();
		best = null;
	}

	/** Fossils first, then by what one is worth. */
	static List<Find> best() {
		if (best == null) {
			List<Find> l = new ArrayList<>(ALL.values());
			l.sort((a, b) -> a.fossil() != b.fossil() ? a.fossil() ? -1 : 1 : Double.compare(b.each, a.each));
			best = l.subList(0, Math.min(3, l.size()));
		}
		return best;
	}

	public static void rows(Widget w) {
		if (best().isEmpty()) return;
		w.band(Signs.SPARKLE, "Best finds", Hues.MONEY);
		for (Find f : best()) w.row(f.name, "×" + f.count, f.each >= 1 ? Prices.fmt(f.each * f.count) : "").sign(f.fossil() ? Signs.EGG : Signs.GEM);
	}
}
