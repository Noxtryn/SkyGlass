package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Your Glacite Mineshafts of all time (15.12.2026, phase 4 of docs/PHASES-MINING.md): how often each type came, how many ago the last one of it
 * was, and the corpses you looted by kind. Counted from now on, in config/skyglass/mineshafts.json; {@code /sg mineshafts} lists it, and the
 * mining card says how long the last Vanguard is ago.
 */
public final class ShaftStats {
	private ShaftStats() {
	}

	/** What is kept. */
	static final class Saved {
		int total;
		/** By type ("JADE"): how many, and which number in {@link #total} the last one was. */
		Map<String, int[]> types = new TreeMap<>();
		int crystals;
		Map<String, Integer> corpses = new TreeMap<>();
	}

	private static Saved saved = new Saved();
	private static String lastCode = "";
	private static long lastAt;

	private static java.nio.file.Path file() {
		return GlassConfig.dir().resolve("mineshafts.json");
	}

	public static void init() {
		try {
			if (!java.nio.file.Files.exists(file())) return;
			Saved s = new com.google.gson.Gson().fromJson(java.nio.file.Files.readString(file()), Saved.class);
			if (s == null || s.types == null || s.corpses == null) return;
			s.types.values().removeIf(v -> v == null || v.length != 2);
			saved = s;
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("The mineshafts' numbers could not be read: {}", e.toString());
		}
	}

	private static void save() {
		dev.skyglass.util.Saver.write(file(), new com.google.gson.Gson().toJson(saved));
	}

	/** You came into a mineshaft of this type ("JADE", '1'). The board may lose it for a moment: the same one within a minute is the same. */
	static void entered(String type, char variant) {
		String code = type + variant;
		long now = System.currentTimeMillis();
		boolean same = code.equals(lastCode) && now - lastAt < 60_000;
		lastCode = code;
		lastAt = now;
		if (same) return;
		count(saved, type, variant);
		save();
	}

	static void count(Saved s, String type, char variant) {
		s.total++;
		int[] t = s.types.computeIfAbsent(type.equals("SAPH") ? "SAPP" : type, k -> new int[2]);
		t[0]++;
		t[1] = s.total;
		if (variant == 'C') s.crystals++;
	}

	static void corpse(String kind) {
		saved.corpses.merge(kind, 1, Integer::sum);
		save();
	}

	/** How many mineshafts ago the last of a type was (0: this one); -1 when none came yet. */
	static int ago(Saved s, String type) {
		int[] t = s.types.get(type);
		return t == null ? -1 : s.total - t[1];
	}

	/** A row of the mining card, once there is something to say. */
	static void rows(Widget w) {
		if (saved.total < 2) return;
		int ago = ago(saved, "FAIR");
		w.row("Last Vanguard", ago < 0 ? "none in " + saved.total : ago == 0 ? "this one" : ago + " ago", "1 in 17").sign(Signs.CROWN);
	}

	/** The answer to /sg mineshafts. */
	public static List<String> lines() {
		return lines(saved);
	}

	static List<String> lines(Saved s) {
		List<String> out = new ArrayList<>();
		if (s.total == 0) {
			out.add("No mineshaft counted yet - SkyGlass counts each one you enter from now on.");
			return out;
		}
		out.add("Your mineshafts: " + s.total + (s.crystals > 0 ? ", " + s.crystals + " with a Gemstone Crystal" : ""));
		List<Map.Entry<String, int[]>> l = new ArrayList<>(s.types.entrySet());
		l.sort((a, b) -> b.getValue()[0] - a.getValue()[0]);
		for (Map.Entry<String, int[]> e : l) {
			int ago = ago(s, e.getKey());
			out.add(ShaftType.name(e.getKey()) + ": " + e.getValue()[0] + " · " + (ago == 0 ? "the last one" : ago + " ago"));
		}
		if (!s.corpses.isEmpty()) {
			StringBuilder b = new StringBuilder("Corpses: ");
			int i = 0;
			for (Map.Entry<String, Integer> e : s.corpses.entrySet()) b.append(i++ > 0 ? " · " : "").append(CorpseProfit.nice(e.getKey())).append(' ').append(e.getValue());
			out.add(b.toString());
		}
		return out;
	}
}
