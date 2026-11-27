package dev.skyglass.board;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Heart of the Mountain maths. The game shows HotM tier and XP nowhere on the board, so the tracker keeps the total XP itself
 * (learned from the HotM menu, from chat, or typed in with a command) and works out what is left until tier 10.
 */
public final class HotmCalc {
	private HotmCalc() {
	}

	/** Total HotM XP needed to reach a tier (index = tier). Tier 2, 3 and 10 are from the wiki; 4-9 follow from the per-tier costs. */
	public static final long[] CUM = {0, 0, 3_000, 12_000, 37_000, 97_000, 197_000, 347_000, 597_000, 847_000, 1_247_000};
	public static final int MAX_TIER = 10;
	/** HotM XP of one commission from tier 3 on (wiki, patch 0.19.3); the first four of a day give +900 on top. */
	public static final int COMMISSION_XP = 400;

	public static int tierFor(double totalXp) {
		int t = 1;
		for (int i = 2; i <= MAX_TIER; i++) if (totalXp >= CUM[i]) t = i;
		return t;
	}

	/** Progress inside the current tier, 0..1 (1 at the top tier). */
	public static double fraction(double totalXp) {
		int t = tierFor(totalXp);
		if (t >= MAX_TIER) return 1;
		return (totalXp - CUM[t]) / (double) (CUM[t + 1] - CUM[t]);
	}

	public static double xpToNext(double totalXp) {
		int t = tierFor(totalXp);
		return t >= MAX_TIER ? 0 : CUM[t + 1] - totalXp;
	}

	public static double xpToMax(double totalXp) {
		return Math.max(0, CUM[MAX_TIER] - totalXp);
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
