package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import java.util.Locale;

/**
 * {@code /sg farm 5000 wheat} (5.2, phase 8): what that many crops are worth, how long they take at your own rate (the last one SkyGlass
 * saw while you farmed that crop) and where they take the milestone the tab list shows. {@code /sg farm 1h wheat}: what an hour of it
 * brings. The answer is the command's own line.
 */
public final class FarmCalc {
	private FarmCalc() {
	}

	/** "5000", "5k", "1.5m", "2,000" - the amount; -1 when it is none. */
	static long amount(String s) {
		if (s == null) return -1;
		String t = s.strip().toLowerCase(Locale.ROOT).replace(",", "");
		if (t.isEmpty()) return -1;
		double mul = 1;
		char last = t.charAt(t.length() - 1);
		if (last == 'k' || last == 'm' || last == 'b') {
			mul = last == 'k' ? 1e3 : last == 'm' ? 1e6 : 1e9;
			t = t.substring(0, t.length() - 1);
		}
		try {
			double v = Double.parseDouble(t) * mul;
			return v >= 1 && v < 1e13 ? Math.round(v) : -1;
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static String crops() {
		StringBuilder b = new StringBuilder();
		for (Crop c : Crop.values()) b.append(b.length() == 0 ? "" : ", ").append(c.label().toLowerCase(Locale.ROOT));
		return b.toString();
	}

	private static double worth(Crop c) {
		double v = dev.skyglass.data.ItemValue.unit(c.item());
		if (v <= 0 && c.item().contains(":")) v = dev.skyglass.data.ItemValue.unit(c.item().replace(':', '-'));
		return v;
	}

	private static String time(long ms) {
		long s = Math.max(1, ms / 1000);
		return s >= 3600 ? s / 3600 + "h " + s % 3600 / 60 + "m" : s >= 60 ? s / 60 + "m " + s % 60 + "s" : s + "s";
	}

	/** The answer to {@code /sg farm <amount or time> <crop>}. */
	public static String answer(String what, String cropName) {
		Crop c = Crop.byName(cropName);
		if (c == null) return "No crop called \"" + cropName + "\". Crops: " + crops() + ".";
		long rate = FarmingHud.rate(c);
		long n = amount(what);
		String lead;
		if (n < 0) { // a time: what it brings at your rate
			long ms = dev.skyglass.events.Reminders.parse(what);
			if (ms < 0) return "Try /sg farm 5000 wheat or /sg farm 1h wheat.";
			if (rate <= 0) return "Farm " + c.label() + " for a moment first - then I know your rate.";
			n = rate * ms / 3_600_000L;
			lead = time(ms) + " of " + c.label() + " at your " + String.format(Locale.ROOT, "%,d", rate) + "/h: " + String.format(Locale.ROOT, "%,d", n) + " crops";
		} else {
			lead = String.format(Locale.ROOT, "%,d", n) + " " + c.label();
			lead += rate > 0 ? " take ~" + time(n * 3_600_000L / rate) + " at your " + String.format(Locale.ROOT, "%,d", rate) + "/h" : " (farm it a moment for your rate)";
		}
		double unit = worth(c);
		String worth = unit > 0 ? " · worth ≈ " + Prices.fmt(unit * n) + (GlassConfig.get().ironman() ? " (NPC)" : "") : "";
		String ms = "";
		CropMilestones.Progress p = CropMilestones.now();
		if (p != null && p.crop() == c) {
			double[] to = CropMilestones.after(GardenData.milestones(c), p.tier(), p.pct(), n);
			ms = " · milestone " + p.tier() + " → " + (int) to[0] + String.format(Locale.ROOT, " (%.0f%%)", to[1]);
		}
		return lead + worth + ms;
	}
}
