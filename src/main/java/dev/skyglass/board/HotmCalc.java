package dev.skyglass.board;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Heart of the Mountain maths. The game shows HotM tier and XP nowhere on the board, so the tracker keeps the total XP itself
 * (learned from the HotM menu, from chat, or typed in with a command) and works out what is left until tier 10. Since 1.59.36 the same
 * for the Heart of the Forest ({@link #FOREST_CUM}), and both menus are read from their "Tier N" items ({@link #fromTiers}).
 */
public final class HotmCalc {
	private HotmCalc() {
	}

	/** Total HotM XP needed to reach a tier (index = tier). Tier 2, 3 and 10 are from the wiki; 4-9 follow from the per-tier costs. */
	public static final long[] CUM = {0, 0, 3_000, 12_000, 37_000, 97_000, 197_000, 347_000, 597_000, 847_000, 1_247_000};
	public static final int MAX_TIER = 10;
	/** HotM XP of one commission from tier 3 on (wiki, patch 0.19.3); the first four of a day give +900 on top. */
	public static final int COMMISSION_XP = 400;

	/**
	 * The Heart of the Forest (1.59.36): total HotF EXP needed to reach a tier (index = tier; wiki "Heart of the Forest", its Tiers table,
	 * read 29.11.2026 - tier 8 is the top since July 2026).
	 */
	public static final long[] FOREST_CUM = {0, 0, 3_000, 12_000, 37_000, 97_000, 197_000, 347_000, 547_000};

	public static int tierFor(double totalXp) {
		return tierFor(totalXp, CUM);
	}

	/** The tier of a total in a tree whose cumulative XP is {@code cum} ({@link #CUM}, {@link #FOREST_CUM}). */
	public static int tierFor(double totalXp, long[] cum) {
		int t = 1;
		for (int i = 2; i < cum.length; i++) if (totalXp >= cum[i]) t = i;
		return t;
	}

	/** Progress inside the current tier, 0..1 (1 at the top tier). */
	public static double fraction(double totalXp) {
		return fraction(totalXp, CUM);
	}

	public static double fraction(double totalXp, long[] cum) {
		int t = tierFor(totalXp, cum);
		if (t >= cum.length - 1) return 1;
		return (totalXp - cum[t]) / (double) (cum[t + 1] - cum[t]);
	}

	public static double xpToNext(double totalXp) {
		return xpToNext(totalXp, CUM);
	}

	public static double xpToNext(double totalXp, long[] cum) {
		int t = tierFor(totalXp, cum);
		return t >= cum.length - 1 ? 0 : cum[t + 1] - totalXp;
	}

	public static double xpToMax(double totalXp) {
		return xpToMax(totalXp, CUM);
	}

	public static double xpToMax(double totalXp, long[] cum) {
		return Math.max(0, cum[cum.length - 1] - totalXp);
	}

	private static final Pattern TIER_ITEM = Pattern.compile("^Tier (\\d{1,2})$");
	private static final Pattern TIER_PROGRESS = Pattern.compile("^Progress: ([\\d.]+)%");
	private static final Pattern TIER_PAIR = Pattern.compile("^([\\d,.]+[kKmM]?)\\s*/\\s*([\\d,.]+[kKmM]?)$");

	/** The number of a tree's tier item ("Tier 7" → 7), 0 for any other name. */
	public static int tierItem(String name) {
		Matcher m = TIER_ITEM.matcher(BoardParser.clean(name).strip());
		return m.matches() ? Integer.parseInt(m.group(1)) : 0;
	}

	/**
	 * The total XP of a tree from the "Tier N" items of its menu (1.59.36). The game's own lore: the tier being worked on says
	 * "Progress: 48.9%" and "195,598/400k" (XP into that tier / what it takes), a done tier "UNLOCKED". The lowest tier in progress gives
	 * the total - only when the tier under it is seen done or it has XP in it (a later tier at 0 says nothing); the top tier done is the
	 * maximum. NaN when the visible tiers do not say it for sure (scroll to the tier in progress).
	 */
	public static double fromTiers(long[] cum, java.util.Map<Integer, List<String>> tiers) {
		int max = cum.length - 1, top = 0, prog = 0;
		for (java.util.Map.Entry<Integer, List<String>> e : tiers.entrySet()) {
			int n = e.getKey();
			if (n < 1 || n > max) continue;
			if (has(e.getValue(), "UNLOCKED")) top = Math.max(top, n);
			else if (n >= 2 && (prog == 0 || n < prog) && progressLine(e.getValue())) prog = n;
		}
		if (top >= max) return cum[max];
		if (prog == 0) return Double.NaN;
		double pct = Double.NaN, have = Double.NaN;
		for (String raw : tiers.get(prog)) {
			String l = BoardParser.clean(raw).strip();
			Matcher p = TIER_PROGRESS.matcher(l);
			if (p.find()) pct = BoardParser.number(p.group(1)) / 100.0;
			Matcher x = TIER_PAIR.matcher(l);
			if (x.find()) have = BoardParser.number(x.group(1));
		}
		double span = cum[prog] - cum[prog - 1];
		double into = !Double.isNaN(have) ? have : !Double.isNaN(pct) ? pct * span : Double.NaN;
		if (Double.isNaN(into) || (into <= 0 && prog - 1 > top)) return Double.NaN;
		return cum[prog - 1] + Math.max(0, Math.min(into, span - 1));
	}

	private static boolean has(List<String> lore, String line) {
		for (String l : lore) if (BoardParser.clean(l).strip().equals(line)) return true;
		return false;
	}

	private static boolean progressLine(List<String> lore) {
		for (String l : lore) if (TIER_PROGRESS.matcher(BoardParser.clean(l).strip()).find()) return true;
		return false;
	}

	public static double totalFor(int tier, double fraction) {
		int t = Math.max(1, Math.min(MAX_TIER, tier));
		if (t >= MAX_TIER) return CUM[MAX_TIER];
		double f = Math.max(0, Math.min(0.9999, fraction));
		return CUM[t] + f * (CUM[t + 1] - CUM[t]);
	}

	public static int commissionsFor(double xp) {
		return (int) Math.ceil(xp / COMMISSION_XP);
	}

	private static final Pattern PROGRESS = Pattern.compile("progress to\\s+(?:tier|level|hotm)?\\s*(\\d{1,2}|[ivx]{1,4})\\s*[:\\-]?\\s*([\\d.,]+)\\s*%", Pattern.CASE_INSENSITIVE);
	private static final Pattern TIER = Pattern.compile("(?:\\bhotm\\b|heart of the mountain)\\s*(?:tier|level)?\\s*[:\\-]?\\s*(\\d{1,2}|[ivx]{1,4})\\b|\\btier\\s*[:\\-]?\\s*(\\d{1,2}|[ivx]{1,4})\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern XP_PAIR = Pattern.compile("([\\d,]+)\\s*/\\s*([\\d,]+)\\s*(?:hotm\\s*)?(?:xp|exp|experience)", Pattern.CASE_INSENSITIVE);
	private static final Pattern GAIN = Pattern.compile("\\+\\s*([\\d,]+)\\s*(?:hotm|heart of the mountain)\\s*(?:xp|exp|experience)", Pattern.CASE_INSENSITIVE);

	/** Roman or arabic tier text -> number, 0 if it is neither. */
	static int tierNumber(String s) {
		if (s == null) return 0;
		String t = s.trim().toUpperCase(Locale.ROOT);
		try {
			return Integer.parseInt(t);
		} catch (NumberFormatException ignored) {
		}
		return switch (t) {
			case "I" -> 1;
			case "II" -> 2;
			case "III" -> 3;
			case "IV" -> 4;
			case "V" -> 5;
			case "VI" -> 6;
			case "VII" -> 7;
			case "VIII" -> 8;
			case "IX" -> 9;
			case "X" -> 10;
			default -> 0;
		};
	}

	/**
	 * Reads the lore of the Heart of the Mountain item in the HotM menu; the exact wording is not documented anywhere I could verify,
	 * so it looks for the usual shapes ("Progress to Tier 8: 45%", "Tier 7", "12,000/150,000 XP"). Returns the total XP, or NaN.
	 */
	public static double parseLore(List<String> lines) {
		int tier = 0;
		double pct = Double.NaN;
		double pairFrac = Double.NaN;
		for (String raw : lines) {
			String l = BoardParser.clean(raw);
			Matcher p = PROGRESS.matcher(l);
			if (p.find()) {
				int next = tierNumber(p.group(1));
				double v = BoardParser.number(p.group(2));
				if (next >= 2 && next <= MAX_TIER && !Double.isNaN(v)) {
					tier = next - 1;
					pct = v / 100.0;
				}
				continue;
			}
			Matcher x = XP_PAIR.matcher(l);
			if (x.find()) {
				double a = BoardParser.number(x.group(1));
				double b = BoardParser.number(x.group(2));
				if (!Double.isNaN(a) && !Double.isNaN(b) && b > 0) pairFrac = a / b;
				continue;
			}
			if (tier == 0) {
				Matcher t = TIER.matcher(l);
				if (t.find()) {
					int n = tierNumber(t.group(1) != null ? t.group(1) : t.group(2));
					if (n >= 1 && n <= MAX_TIER) tier = n;
				}
			}
		}
		if (tier == 0) return Double.NaN;
		if (!Double.isNaN(pct)) return totalFor(tier, pct);
		if (!Double.isNaN(pairFrac)) return totalFor(tier, pairFrac);
		return totalFor(tier, 0);
	}

	/** HotM XP printed in a chat line ("+400 HotM Experience"), or NaN. */
	public static double parseGain(String chat) {
		Matcher m = GAIN.matcher(BoardParser.clean(chat));
		return m.find() ? BoardParser.number(m.group(1)) : Double.NaN;
	}
}
