package dev.skyglass.board;

import dev.skyglass.util.Rx;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The numbers of the profile you are on as the board knows them, by the coach's keys (24.12.2026): "skill.mining" 56.3 (level and how far
 * into the next one), "slayer.wolf", "hotm", "hotf", "ap", "rep" ... A number nobody has seen yet is left out - it is not 0.
 */
public final class ProfileNumbers {
	private ProfileNumbers() {
	}

	private static final Map<SlayerCalc.Type, String> SLAYERS = Map.of(SlayerCalc.Type.REVENANT, "zombie", SlayerCalc.Type.TARANTULA, "spider",
			SlayerCalc.Type.SVEN, "wolf", SlayerCalc.Type.VOID, "enderman", SlayerCalc.Type.INFERNO, "blaze", SlayerCalc.Type.VAMPIRE, "vampire");
	/** "[172] 45/100 XP", the tab list's "SB Level". */
	private static final Pattern SB_LEVEL = Pattern.compile("^\\[(\\d+)](?:\\s+(\\d+)/100 XP)?");
	/** The place of a dungeon's sidebar: "The Catacombs (F7)", "(M3)", "(E)". */
	private static final Pattern FLOOR = Pattern.compile("\\(([EFM])(\\d?)\\)");
	private static final int[] FLOOR_NEEDS = {1, 3, 5, 9, 14, 19, 24}, MASTER_NEEDS = {24, 26, 28, 30, 32, 34, 36};

	/** Everything known. */
	public static Map<String, Double> read() {
		Map<String, Double> out = new HashMap<>();
		for (String skill : SkillGoal.SKILLS) {
			double[] s = BoardTracker.skillXp(skill);
			if (s != null) out.put("skill." + skill.toLowerCase(Locale.ROOT), skillLevel(skill, (int) s[0], s[1]));
		}
		for (Map.Entry<SlayerCalc.Type, Double> e : BoardTracker.slayer.known().entrySet()) {
			if (e.getValue() != null) out.put("slayer." + SLAYERS.get(e.getKey()), slayerLevel(e.getKey(), e.getValue()));
		}
		double hotm = BoardTracker.hotmXp(), hotf = BoardTracker.hotfXp();
		if (!Double.isNaN(hotm)) out.put("hotm", tree(hotm, HotmCalc.CUM));
		if (!Double.isNaN(hotf)) out.put("hotf", tree(hotf, HotmCalc.FOREST_CUM));
		if (BoardTracker.magicalPower() >= 0) out.put("ap", (double) BoardTracker.magicalPower());
		if (!BoardTracker.power().isEmpty()) out.put("power", 1.0);
		CrimsonReputation.State crimson = BoardTracker.crimsonReputation();
		if (!crimson.totals.isEmpty()) out.put("rep", (double) crimson.totals.values().stream().mapToInt(Integer::intValue).max().orElse(0));
		if (!crimson.dojo.isEmpty()) out.put("dojo", (double) crimson.dojo.values().stream().mapToInt(DojoProgress.Result::score).sum());
		return out;
	}

	/** The tier of Heart of the Mountain or Forest and how far it is to the next one; at the top the tier alone. */
	static double tree(double xp, long[] cum) {
		int tier = HotmCalc.tierFor(xp, cum);
		return tier >= cum.length - 1 ? tier : tier + part(HotmCalc.fraction(xp, cum));
	}

	/** A level and how far it is to the next one as one number; at the top the level alone. */
	static double skillLevel(String skill, int level, double xp) {
		long[] t = SkillGoal.table(skill);
		return level >= t.length || t[level] <= 0 ? level : level + part(xp / t[level]);
	}

	static double slayerLevel(SlayerCalc.Type type, double xp) {
		int level = type.levelFor(xp);
		if (level >= type.maxLevel()) return level;
		double from = type.xpAt(level), to = type.xpAt(level + 1);
		return level + part((xp - from) / (to - from));
	}

	/** A part of a level: never quite the next one. */
	private static double part(double f) {
		return Double.isNaN(f) || f < 0 ? 0 : Math.min(0.99, Math.floor(f * 100) / 100);
	}

	/** The tab list's "SB Level: [172] 45/100 XP" as 172.45; NaN when it is not there. */
	public static double level(TabInfo tab) {
		String v = tab == null ? null : tab.kv.get("sb level"); // not get(): that would mark the line as shown by the board
		Matcher m = v == null ? null : SB_LEVEL.matcher(Rx.noCodes(v).strip());
		if (m == null || !m.find()) return Double.NaN;
		return Integer.parseInt(m.group(1)) + (m.group(2) == null ? 0 : Math.min(99, Integer.parseInt(m.group(2))) / 100.0);
	}

	/** The tab list's "Garden Level: 11"; NaN when it is not there. */
	public static double garden(TabInfo tab) {
		String v = tab == null ? null : tab.kv.get("garden level");
		return v == null ? Double.NaN : BoardParser.number(Rx.noCodes(v).strip());
	}

	/** The Catacombs level the floor you are on asks for ("The Catacombs (F7)": 24); 0 when the place names no floor. */
	public static int floorNeeds(String place) {
		Matcher m = FLOOR.matcher(place == null ? "" : place);
		if (!m.find()) return 0;
		if (m.group(2).isEmpty()) return 0;
		int n = Integer.parseInt(m.group(2));
		int[] needs = m.group(1).equals("M") ? MASTER_NEEDS : FLOOR_NEEDS;
		return n < 1 || n > needs.length ? 0 : needs[n - 1];
	}

	// ------------------------------------------------------------------------------------------------ what is missing for the next level

	/**
	 * A skill's next level and the XP missing for it: {level, xp}. Below 25 the next one that can be divided by five - single levels are
	 * small there. {@code have} is the level with the part of the next one; the exact XP goes first when the board knows it. Null at the cap.
	 */
	public static double[] nextSkill(String skill, double have, int cap) {
		String name = SkillGoal.skillNamed(skill);
		if (name == null || Double.isNaN(have)) return null;
		long[] t = SkillGoal.table(name);
		int level = (int) have, to = Math.min(Math.min(cap, t.length), level < 25 ? (level / 5 + 1) * 5 : level + 1);
		if (to <= level) return null;
		double[] s = BoardTracker.skillXp(name);
		double into = s != null && (int) s[0] == level ? s[1] : (have - level) * t[level];
		return new double[] {to, SkillGoal.left(t, level, into, to)};
	}

	/** The next level of a slayer ("wolf") and the XP missing for it; null at the last one. */
	public static double[] nextSlayer(String slayer, double have) {
		SlayerCalc.Type type = type(slayer);
		if (type == null || Double.isNaN(have) || (int) have >= type.maxLevel()) return null;
		int level = (int) have;
		Double xp = BoardTracker.slayer.known().get(type);
		if (xp != null && type.levelFor(xp) == level) return new double[] {level + 1, type.xpToNext(xp)};
		return new double[] {level + 1, (type.xpAt(level + 1) - type.xpAt(level)) * (1 - (have - level))};
	}

	/** The next tier of Heart of the Mountain (or Forest) and the XP missing for it; null at the last one. */
	public static double[] nextTree(boolean forest, double have) {
		long[] cum = forest ? HotmCalc.FOREST_CUM : HotmCalc.CUM;
		if (Double.isNaN(have) || (int) have >= cum.length - 1) return null;
		int tier = Math.max(1, (int) have);
		double xp = forest ? BoardTracker.hotfXp() : BoardTracker.hotmXp();
		if (!Double.isNaN(xp) && HotmCalc.tierFor(xp, cum) == tier) return new double[] {tier + 1, HotmCalc.xpToNext(xp, cum)};
		return new double[] {tier + 1, (cum[tier + 1] - cum[tier]) * (1 - Math.max(0, have - tier))};
	}

	/** The XP a boss of this tier gives, and what its quest costs: {xp, coins}; zeros for a boss or tier that is not there. */
	public static long[] boss(String slayer, int tier) {
		SlayerCalc.Type type = type(slayer);
		return type == null ? new long[] {0, 0} : new long[] {type.bossXp(tier), type.spawnCost(tier)};
	}

	private static SlayerCalc.Type type(String slayer) {
		for (Map.Entry<SlayerCalc.Type, String> e : SLAYERS.entrySet()) if (e.getValue().equals(slayer)) return e.getKey();
		return null;
	}

	/** The commissions this much Heart of the Mountain XP takes. */
	public static int commissions(double xp) {
		return HotmCalc.commissionsFor(xp);
	}
}
