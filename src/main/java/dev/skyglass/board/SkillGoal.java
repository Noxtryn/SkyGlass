package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your own skill goal (6.12.2026, docs/PHASES-53.md phase 5): {@code /sg goal farming 30} puts it on the scoreboard - "Farming 30 ·
 * 1.2M XP" still to go and, while you train that skill, the time it takes at your rate. What you have is read where the game shows it:
 * in Your Skills ("Farming XX" over "158,985.7/300k", recorded 6.12.2026) and in the action bar while you gain XP ("+12 Farming
 * (158,997/300,000)": the level from what it needs - no two levels need the same; with the percent alone, the level the menu showed).
 * Kept per profile (board-state.json). The XP each level needs is the NEU-REPO's (data/skill_levels.json, MIT, licence beside it).
 */
public final class SkillGoal {
	private SkillGoal() {
	}

	/** The skills as the game writes them. */
	static final List<String> SKILLS = List.of("Combat", "Farming", "Fishing", "Mining", "Foraging", "Enchanting", "Alchemy", "Carpentry",
			"Runecrafting", "Taming", "Social", "Hunting");
	/** "Farming XX", "Alchemy" (level 0: no numeral yet). */
	private static final Pattern NAME = Pattern.compile("^([A-Z][a-z]+)(?: ([IVXLC]+))?$");
	/** "158,985.7/300k" - the XP into the level and what it needs, on the line under "Progress to Level XXI: 53%". */
	private static final Pattern FRACTION = Pattern.compile("^([\\d,]+(?:\\.\\d+)?)/([\\d,.]+[kKmMbB]?)$");
	/** "Farming 30", the goal as it is kept. */
	private static final Pattern GOAL = Pattern.compile("^([A-Za-z]+) (\\d{1,2})$");
	private static long[] skillXp, runecraftingXp, socialXp;

	// ------------------------------------------------------------------------------------------------ the XP of the levels

	/** The XP each level of a skill needs (index 0: to level 1) - Runecrafting and Social have their own. */
	static long[] table(String skill) {
		if (skillXp == null) load();
		return "Runecrafting".equals(skill) ? runecraftingXp : "Social".equals(skill) ? socialXp : skillXp;
	}

	private static synchronized void load() {
		if (skillXp != null) return;
		long[] skill = new long[0], rc = new long[0], social = new long[0];
		try (java.io.InputStream in = SkillGoal.class.getResourceAsStream("/assets/skyglass/data/skill_levels.json")) {
			if (in != null) {
				com.google.gson.JsonObject o = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				skill = longs(o.getAsJsonArray("skill"));
				rc = longs(o.getAsJsonArray("runecrafting"));
				social = longs(o.getAsJsonArray("social"));
			}
		} catch (Exception e) {
			dev.skyglass.debug.DebugLog.error("board.SkillGoal:skill_levels", e);
		}
		runecraftingXp = rc;
		socialXp = social;
		skillXp = skill;
	}

	private static long[] longs(com.google.gson.JsonArray a) {
		long[] out = new long[a == null ? 0 : a.size()];
		for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsLong();
		return out;
	}

	/** The XP from level 0 to {@code level}. */
	static double total(long[] t, int level) {
		double s = 0;
		for (int i = 0; i < Math.min(level, t.length); i++) s += t[i];
		return s;
	}

	/** The level whose next one needs {@code need} XP ("300k" -> 20), within 2 % (the game rounds "2.5k"); -1 when none fits. */
	static int levelOf(long[] t, double need) {
		int best = -1;
		double bestOff = 0.02;
		for (int i = 0; i < t.length; i++) {
			double off = Math.abs(t[i] - need) / t[i];
			if (off < bestOff) {
				bestOff = off;
				best = i;
			}
		}
		return best;
	}

	/** The XP still missing from {@code level} with {@code xp} into it up to level {@code goal}; 0 when it is reached. */
	static double left(long[] t, int level, double xp, int goal) {
		return Math.max(0, total(t, goal) - total(t, level) - xp);
	}

	/** A skill named in any case ("farming") as the game writes it, or null. */
	static String skillNamed(String s) {
		for (String k : SKILLS) if (k.equalsIgnoreCase(s.strip())) return k;
		return null;
	}

	// ------------------------------------------------------------------------------------------------ what you have

	/** A skill of Your Skills: {skill, level, xp into the level}; null for any other item (Dungeoneering has no progress there). */
	static Object[] fromMenu(String name, List<String> lore) {
		Matcher n = NAME.matcher(name.strip());
		if (!n.matches() || !SKILLS.contains(n.group(1))) return null;
		int level = n.group(2) == null ? 0 : dev.skyglass.inventory.MenuNumbers.roman(n.group(2));
		for (int i = 0; i < lore.size() - 1; i++) {
			if (!lore.get(i).strip().startsWith("Progress to Level ")) continue;
			Matcher f = FRACTION.matcher(lore.get(i + 1).strip());
			if (!f.matches()) return null;
			double xp = BoardParser.number(f.group(1));
			return Double.isNaN(xp) ? null : new Object[] {n.group(1), level, xp};
		}
		return null;
	}

	/** Your Skills is open: each skill's level and the XP into it. */
	static void onMenu(Map<Integer, MenuData.Item> items) {
		for (MenuData.Item it : items.values()) {
			Object[] s = fromMenu(dev.skyglass.util.Rx.noCodes(it.name()), it.lore());
			if (s != null) BoardTracker.skillXp((String) s[0], (Integer) s[1], (Double) s[2]);
		}
	}

	/**
	 * The action bar's skill line ({@link SkillTracker}): with "(cur/need)" the level comes from what it needs; with the percent alone
	 * the level the menu showed is kept (one level up when the percent starts again from low).
	 */
	static void seen(String skill, double pct, double cur, double need) {
		if (!SKILLS.contains(skill)) return;
		long[] t = table(skill);
		if (!Double.isNaN(cur) && !Double.isNaN(need)) {
			int level = levelOf(t, need);
			if (level >= 0) BoardTracker.skillXp(skill, level, cur);
			return;
		}
		double[] had = BoardTracker.skillXp(skill);
		if (had == null || Double.isNaN(pct)) return;
		int level = (int) had[0];
		if (level >= t.length) return;
		double xp = pct / 100.0 * t[level];
		if (xp < had[1] - t[level] * 0.05 && level + 1 < t.length) { // from 90 % back to 2 %: the next level
			level++;
			xp = pct / 100.0 * t[level];
		}
		BoardTracker.skillXp(skill, level, xp);
	}

	// ------------------------------------------------------------------------------------------------ the goal

	/** The goal that is set: {skill, level}, or null. */
	static Object[] goal() {
		Matcher m = GOAL.matcher(GlassConfig.get().skillGoal == null ? "" : GlassConfig.get().skillGoal.strip());
		if (!m.matches()) return null;
		String skill = skillNamed(m.group(1));
		return skill == null ? null : new Object[] {skill, Integer.parseInt(m.group(2))};
	}

	/** For the settings: "Farming 30", or how to set one. */
	public static String summary() {
		Object[] g = goal();
		return g == null ? "None" : g[0] + " " + g[1];
	}

	/** Whether the words after {@code /sg goal} mean a skill goal: they begin with a skill ("farming 30", "farming off"). */
	static boolean skillArg(String arg) {
		String a = arg == null ? "" : arg.strip();
		return !a.isEmpty() && skillNamed(a.split("\\s+")[0]) != null;
	}

	/**
	 * {@code /sg goal}: one command for both goals - a skill and a level is this one, anything else what you slay for
	 * ({@link dev.skyglass.combat.SlayerGoal}). Alone it tells both, "off" clears both, "farming off" only this one.
	 */
	public static String goals(String arg) {
		String a = arg == null ? "" : arg.strip();
		if (skillArg(a)) return command(a);
		String slayer = dev.skyglass.combat.SlayerGoal.command(a);
		return a.isEmpty() || a.equalsIgnoreCase("off") && goal() != null ? command(a) + "  |  Slayer: " + slayer : slayer;
	}

	/** The answer for the skill goal: "farming 30", "farming off", "off" or nothing (the reply to your own command). */
	static String command(String args) {
		String a = args == null ? "" : args.strip();
		if (a.isEmpty()) {
			Object[] g = goal();
			return g == null ? "No skill goal. Try /sg goal farming 30" : "Your skill goal: " + g[0] + " " + g[1] + ". /sg goal off clears it.";
		}
		String[] w = a.split("\\s+");
		if (a.equalsIgnoreCase("off") || w.length == 2 && w[1].equalsIgnoreCase("off")) {
			GlassConfig.get().skillGoal = "";
			GlassConfig.save();
			return "Skill goal cleared.";
		}
		String skill = w.length == 2 ? skillNamed(w[0]) : null;
		int level;
		try {
			level = w.length == 2 ? Integer.parseInt(w[1]) : -1;
		} catch (NumberFormatException e) {
			level = -1;
		}
		if (skill == null || level < 1) return "Try /sg goal farming 30 - a skill and a level.";
		int max = table(skill).length;
		if (level > max) return skill + " goes up to level " + max + ".";
		GlassConfig.get().skillGoal = skill + " " + level;
		GlassConfig.save();
		double[] had = BoardTracker.skillXp(skill);
		if (had == null) return "Skill goal: " + skill + " " + level + ". Open /skills once - the scoreboard then shows the XP to go.";
		double left = left(table(skill), (int) had[0], had[1], level);
		return "Skill goal: " + skill + " " + level + (left <= 0 ? " - reached already." : " - " + Rates.compact(left) + " XP to go.");
	}

	/** The goal's line on the scoreboard. {@code known}: what you have is known; {@code reached}: it is. */
	record Line(String skill, String label, String value, String hint, boolean known, boolean reached) {
	}

	/** The line for the scoreboard, or null without a goal. {@code si}: the skill trained now (its rate gives the time). */
	static Line line(SkillTracker.Info si) {
		Object[] g = goal();
		if (g == null) return null;
		String skill = (String) g[0];
		int goal = (Integer) g[1];
		String label = skill + " " + goal;
		double[] had = BoardTracker.skillXp(skill);
		if (had == null) return new Line(skill, label, "open /skills", "", false, false);
		double left = left(table(skill), (int) had[0], had[1], goal);
		if (left <= 0) return new Line(skill, label, "✔ reached", "", true, true);
		String hint = "";
		if (si != null && si.active() && skill.equals(si.skill()) && si.xpPerHour() > 0) hint = Rates.duration((long) (left / si.xpPerHour() * 3_600_000.0));
		return new Line(skill, label, Rates.compact(left) + " XP", hint, true, false);
	}
}
