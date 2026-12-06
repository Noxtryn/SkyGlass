package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Crop milestones (5.2, phase 8): the tab list's "Crop Milestones" widget says where your crop stands ("Wheat 22: 54.3%"); with the crops
 * each tier takes ({@link GardenData}) and the crops per hour you farm right now ({@link FarmingHud}) that is a time to the next tier - on
 * the scoreboard beside the bar, and a title five seconds before it is reached. Nothing when you do not farm that crop right now.
 */
public final class CropMilestones {
	private CropMilestones() {
	}

	/** Where a crop's milestone stands: its tier and how far to the next one, in percent. */
	record Progress(Crop crop, int tier, double pct) {
	}

	private static final Pattern LINE = Pattern.compile("^(.+?) (\\d{1,2}|[IVXL]{1,7}): ?([\\d.]+)%$");
	private static String shown = "";
	private static int ticks;

	/** "Wheat 22: 54.3%" (also with a Roman tier) - null for any other line. */
	static Progress parse(String line) {
		if (line == null) return null;
		Matcher m = LINE.matcher(dev.skyglass.util.Rx.noCodes(line).strip());
		if (!m.matches()) return null;
		Crop c = Crop.byName(m.group(1));
		if (c == null) return null;
		String t = m.group(2);
		int tier = Character.isDigit(t.charAt(0)) ? Integer.parseInt(t) : dev.skyglass.data.EnchantColors.level(t);
		try {
			return new Progress(c, tier, Double.parseDouble(m.group(3)));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** The crops still missing to the next tier; -1 at the top or when the tier is not known. */
	static long left(long[] steps, int tier, double pct) {
		if (tier < 0 || tier >= steps.length) return -1;
		return Math.max(0, Math.round(steps[tier] * (1 - pct / 100.0)));
	}

	/** {tier, percent to the next one} after {@code more} crops - the top tier stays at 100 %. */
	static double[] after(long[] steps, int tier, double pct, long more) {
		if (tier < 0) return new double[] {tier, pct};
		double rest = (tier < steps.length ? steps[tier] * pct / 100.0 : 0) + more;
		int t = tier;
		while (t < steps.length && rest >= steps[t]) {
			rest -= steps[t];
			t++;
		}
		return new double[] {t, t < steps.length ? rest * 100.0 / steps[t] : 100};
	}

	/** The milestone the tab list shows right now, or null. */
	static Progress now() {
		dev.skyglass.board.TabInfo tab = BoardReader.tab();
		if (tab == null) return null;
		List<String> l = tab.lines("crop milestones");
		return l.isEmpty() ? null : parse(l.get(0));
	}

	/** Milliseconds to the next tier of the crop the tab list shows, at the rate you farm it right now; -1 when not known. */
	public static long etaMs() {
		Progress p = now();
		if (p == null || FarmingHud.crop() != p.crop()) return -1;
		long left = left(GardenData.milestones(p.crop()), p.tier(), p.pct()), rate = FarmingHud.perHour();
		return left < 0 || rate <= 0 ? -1 : left * 3_600_000L / rate;
	}

	/** " · ~4m 10s" for the scoreboard's milestone bar, "" when there is no time. */
	public static String etaText() {
		long ms = etaMs();
		if (ms < 0) return "";
		long s = Math.max(1, ms / 1000);
		return " · ~" + (s >= 3600 ? s / 3600 + "h " + s % 3600 / 60 + "m" : s >= 60 ? s / 60 + "m " + s % 60 + "s" : s + "s");
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++ticks % 10 != 0 || mc.player == null || !GlassConfig.get().milestoneTitle || BoardReader.island() != Island.GARDEN) return;
			try {
				long eta = etaMs();
				if (eta < 0 || eta > 5500 || Titles.busy()) return; // another title stands: this one comes after it
				Progress p = now();
				String key = p.crop() + ":" + p.tier();
				if (key.equals(shown)) return;
				shown = key; // once per tier
				Titles.show("MILESTONE", p.crop().label() + " " + (p.tier() + 1) + " in " + Math.max(1, (eta + 500) / 1000) + "s", 0x6BE68A);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("garden.CropMilestones", e);
			}
		});
	}
}
