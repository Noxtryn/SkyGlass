package dev.skyglass.garden;

import dev.skyglass.board.BoardTracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where each crop's milestone stands (6.12.2026, asked for: the milestone card). The number itself comes from the game: the Crop
 * Milestones menu says it per crop ("Total: 289,585,772", recorded 6.12.2026), the counter of the tool in your hand counts it on while
 * you farm, and the tab list's "Wheat 22: 54.3%" puts it right. With the crops each tier takes ({@link GardenData}) that is the tier, how
 * far into it you are and - at your own rate - the time to the next one.
 * <p>
 * Past the last tier (46) the game keeps counting; like SkyHanni, SkyGlass goes on in steps of the last tier ("46 +12").
 */
public final class CropCounts {
	private CropCounts() {
	}

	/** {@code tier} reached, the crops {@code into} the next one and what it takes; {@code last}: the game's last tier. */
	public record Stand(int tier, long into, long need, int last) {
		public double pct() {
			return need <= 0 ? 0 : into * 100.0 / need;
		}

		public long left() {
			return Math.max(0, need - into);
		}

		/** Past the game's last tier (or at it). */
		public boolean over() {
			return tier >= last;
		}

		/** "22"; past the last tier "46 +12". */
		public String label() {
			return name(tier);
		}

		public String next() {
			return name(tier + 1);
		}

		private String name(int t) {
			return t <= last ? String.valueOf(t) : last + " +" + (t - last);
		}
	}

	/** A crop of the list "what comes next": where it stands and the milliseconds to its next tier at the rate it was last farmed. */
	public record Next(Crop crop, Stand stand, long etaMs, long perHour) {
	}

	private static final Pattern TOTAL = Pattern.compile("^Total: ([\\d,]+)$");
	private static long savedAt;

	// ------------------------------------------------------------------------------------------------ the numbers (tested)

	/** Where {@code total} crops stand in the steps of a crop; null without steps. */
	static Stand stand(long[] steps, long total) {
		if (steps.length == 0 || total < 0) return null;
		long rest = total;
		int t = 0;
		while (t < steps.length && rest >= steps[t]) rest -= steps[t++];
		if (t < steps.length) return new Stand(t, rest, steps[t], steps.length);
		long last = steps[steps.length - 1];
		return new Stand(steps.length + (int) (rest / last), rest % last, last, steps.length);
	}

	/** The crops a tier and the percent into the next one stand for. */
	static long total(long[] steps, int tier, double pct) {
		long sum = 0;
		for (int i = 0; i < Math.min(tier, steps.length); i++) sum += steps[i];
		return tier < steps.length ? sum + Math.round(steps[tier] * pct / 100.0) : sum;
	}

	/** Whether what the tab list says is further than a fiftieth of a tier from what was counted (then the tab list is right). */
	static boolean apart(Stand s, int tier, double pct) {
		return Math.abs(s.tier() + s.pct() / 100.0 - (tier + pct / 100.0)) > 0.02;
	}

	/** "Total: 289,585,772" in a crop's lore; -1 when it says none. */
	static long menuTotal(List<String> lore) {
		for (String raw : lore) {
			Matcher m = TOTAL.matcher(raw.strip());
			if (m.matches()) return Long.parseLong(m.group(1).replace(",", ""));
		}
		return -1;
	}

	/** The crop of an item in Crop Milestones ("Melon Slice XLVI"); null for any other item. */
	static Crop menuCrop(String name) {
		return Crop.byName(name.strip().replaceFirst(" [IVXLC]+$", ""));
	}

	// ------------------------------------------------------------------------------------------------ in the game

	/** The Crop Milestones menu is open: each crop's total. */
	public static void onMenu(String name, List<String> lore) {
		Crop c = menuCrop(name);
		long total = c == null ? -1 : menuTotal(lore);
		if (total < 0) return;
		Long had = BoardTracker.garden().crops.put(c.name(), total);
		if (had == null || had != total) BoardTracker.gardenChanged();
	}

	/** {@code more} crops came in (the tool's counter grew). */
	static void add(Crop c, long more) {
		if (c == null || more <= 0) return;
		BoardTracker.garden().crops.computeIfPresent(c.name(), (k, v) -> v + more);
		save();
	}

	/** At most every half minute: the file is written as a whole. */
	private static void save() {
		long now = System.currentTimeMillis();
		if (now - savedAt < 30_000) return;
		savedAt = now;
		BoardTracker.gardenChanged();
	}

	/** What the tab list says right now about its crop: taken over when nothing is known yet or the count went astray. */
	static void fromTab() {
		CropMilestones.Progress p = CropMilestones.now();
		if (p == null) return;
		long[] steps = GardenData.milestones(p.crop());
		Stand s = known(p.crop());
		if (s != null && !apart(s, p.tier(), p.pct())) return;
		BoardTracker.garden().crops.put(p.crop().name(), total(steps, p.tier(), p.pct()));
		save();
	}

	private static Stand known(Crop c) {
		Long total = c == null ? null : BoardTracker.garden().crops.get(c.name());
		return total == null ? null : stand(GardenData.milestones(c), total);
	}

	/** Where a crop's milestone stands, or null while SkyGlass does not know it. */
	public static Stand now(Crop c) {
		return known(c);
	}

	/** The rate a crop is farmed with: right now when it is the one you farm, else the last one seen (0: never). */
	static long rate(Crop c) {
		if (c != null && c == FarmingHud.crop()) {
			long r = FarmingHud.perHour();
			if (r > 0) return r;
		}
		return FarmingHud.rate(c);
	}

	/** Milliseconds for {@code crops} at {@code perHour}; -1 without a rate. */
	static long time(long crops, long perHour) {
		return perHour <= 0 ? -1 : (long) (crops * 3_600_000.0 / perHour);
	}

	/** The other crops by the time to their next tier, the soonest first - only those you have farmed (their rate is known). */
	static List<Next> next(Crop without, int max) {
		List<Next> out = new ArrayList<>();
		for (Crop c : Crop.values()) {
			if (c == without) continue;
			Stand s = known(c);
			long r = rate(c);
			if (s == null || r <= 0) continue;
			out.add(new Next(c, s, time(s.left(), r), r));
		}
		out.sort(Comparator.comparingLong(Next::etaMs));
		return out.size() > max ? out.subList(0, max) : out;
	}
}
