package dev.skyglass.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the SkyBlock XP of a profile is (docs/COACH-PLAN.md, part 4): every source with what you have of it and all there is, by the
 * numbers of the wiki (guide "level-guide", checked 24.12.2026). What nothing shows SkyGlass is "not known" - never 0. Plain code.
 */
final class CoachLevel {
	private CoachLevel() {
	}

	/** One source: {@code have} NaN - not known, then {@code hint} says what to open; {@code step}: what the next piece of it is worth. */
	record Source(String id, Area area, String name, double have, int all, String step, String hint, String guide) {
		boolean known() {
			return !Double.isNaN(have);
		}

		double left() {
			return known() ? Math.max(0, all - have) : 0;
		}
	}

	private static final int[] BELT_AT = {0, 1000, 2000, 4000, 6000, 7000}, BELT_XP = {20, 30, 50, 75, 100, 150};

	/** Every source: the ones with a known number first, the most left on top; then the others, the largest first. */
	static List<Source> sources(CoachFacts f, int[] museum) {
		List<Source> out = new ArrayList<>();
		double skills = 0;
		String missing = "";
		for (String s : CoachFacts.SKILLS) {
			double have = f.num("skill." + s);
			if (Double.isNaN(have) && missing.isEmpty()) missing = CoachKeys.hint("skill." + s);
			skills += skills((int) have); // NaN: (int) 0, but the sum below is thrown away
			if (Double.isNaN(have)) skills = Double.NaN;
		}
		out.add(new Source("skills", Area.SKILLS, "Skill levels", skills, 8710, "5 to 30 per level", missing, "other-skills"));
		double slayer = 0;
		for (int i = 0; i < 5; i++) slayer += slayer(f.num("slayer." + CoachFacts.SLAYERS[i]));
		out.add(new Source("slayers", Area.SLAYER, "Slayer levels", slayer, 3600, "15 to 150 per level", CoachKeys.hint("slayer.zombie"), "slayers"));
		out.add(new Source("museum", Area.LEVEL, "Museum", museum == null || museum[1] <= 0 ? Double.NaN : museum[0], museum == null || museum[1] <= 0 ? 3650 : museum[1],
				"for every first donation", CoachKeys.hint("museum"), "museum"));
		out.add(new Source("minions", Area.ECONOMY, "Minion tiers", minions(f), 3164, "1 to 24 per tier", "Open every page of Crafted Minions once", "minions"));
		out.add(new Source("ap", Area.ACCESSORIES, "Accessory Power", f.num("ap"), 2184, "1 per point", CoachKeys.hint("ap"), "accessories"));
		out.add(new Source("pets", Area.PETS, "Pet score", f.num("petscore") * 3, 1554, "3 per point", CoachKeys.hint("petscore"), "pets"));
		out.add(new Source("cata", Area.DUNGEONS, "Catacombs level", cata(f.num("cata")), 1220, "20 per level, 40 from level 40", CoachKeys.hint("cata"), "dungeon-leveling"));
		out.add(new Source("hotm", Area.MINING, "Heart of the Mountain", tree(f.num("hotm"), 10), 1175, "35 to 240 per tier", CoachKeys.hint("hotm"), "hotm"));
		out.add(new Source("hotf", Area.FORAGING, "Heart of the Forest", tree(f.num("hotf"), 8), 725, "35 to 180 per tier", CoachKeys.hint("hotf"), "heart-of-the-forest"));
		out.add(new Source("trophies", Area.CRIMSON, "Trophy fish", trophies(f), 1080, "4, 8, 16 and 32 per fish", CoachKeys.hint("trophies"), "trophy-fishing"));
		out.add(new Source("timecharms", Area.RIFT, "Timecharms", f.num("timecharms") * 100, 800, "100 each", CoachKeys.hint("timecharms"), "rift"));
		out.add(new Source("dojo", Area.CRIMSON, "Dojo belts", dojo(f.num("dojo")), 425, "20 to 150 per belt", CoachKeys.hint("dojo"), "dojo"));
		out.add(new Source("bestiary", Area.COMBAT, "Bestiary", bestiary(f.num("bestiary"), f.num("bestiary.more")), 5635, "1 per family tier, 10 per ten milestones", CoachKeys.hint("bestiary"), "bestiary"));
		// what no menu SkyGlass reads tells
		String own = "SkyBlock Menu > SkyBlock Leveling shows it";
		out.add(new Source("collections", Area.LEVEL, "Collections", Double.NaN, 3172, "4 per tier", own, "level-guide"));
		out.add(new Source("bosses", Area.DUNGEONS, "Boss collections", Double.NaN, 1015, "for every tier", own, "dungeon-leveling"));
		out.add(new Source("classes", Area.DUNGEONS, "Class levels", Double.NaN, 1000, "4 per level", own, "dungeon-classes"));
		out.add(new Source("abiphone", Area.LEVEL, "Abiphone contacts", Double.NaN, 850, "10 each", own, "level-guide"));
		out.add(new Source("crops", Area.FARMING, "Crop milestones", Double.NaN, 598, "for every milestone", own, "garden"));
		out.add(new Source("souls", Area.LEVEL, "Fairy souls", Double.NaN, 570, "10 for every five", own, "level-guide"));
		out.add(new Source("frogs", Area.FISHING, "Trophy frogs", Double.NaN, 540, "at the Lotus Atoll", own, "fishing-outpost"));
		out.add(new Source("greenhouse", Area.FARMING, "Garden chips", Double.NaN, 410, "in the Greenhouse", own, "garden-machines"));
		out.add(new Source("travel", Area.LEVEL, "Fast travel scrolls", Double.NaN, 360, "15 each", own, "level-guide"));
		out.add(new Source("powers", Area.ACCESSORIES, "Powers at Maxwell", Double.NaN, 330, "15 each", own, "accessories"));
		out.sort((a, b) -> a.known() != b.known() ? a.known() ? -1 : 1 : a.known() ? Double.compare(b.left(), a.left()) : b.all() - a.all());
		return out;
	}

	/** The SkyBlock XP of a skill at this level. */
	static double skills(int level) {
		double sum = 0;
		for (int l = 1; l <= level; l++) sum += CoachPlan.skillXp(l);
		return sum;
	}

	static double slayer(double level) {
		if (Double.isNaN(level)) return Double.NaN;
		double sum = 0;
		for (int l = 0; l < Math.min((int) level, CoachPlan.SLAYER_XP.length); l++) sum += CoachPlan.SLAYER_XP[l];
		return sum;
	}

	static double tree(double tier, int max) {
		if (Double.isNaN(tier)) return Double.NaN;
		double sum = 0;
		for (int t = 0; t < Math.min((int) tier, max); t++) sum += CoachPlan.TREE_XP[t];
		return sum;
	}

	static double cata(double level) {
		if (Double.isNaN(level)) return Double.NaN;
		int l = Math.min(50, (int) level);
		return Math.min(39, l) * 20 + Math.max(0, l - 39) * 40;
	}

	static double dojo(double points) {
		if (Double.isNaN(points)) return Double.NaN;
		double sum = 0;
		for (int i = 0; i < BELT_AT.length; i++) if (points >= BELT_AT[i] && points > 0) sum += BELT_XP[i];
		return sum;
	}

	/** A milestone is ten family tiers of 1 XP each, and every tenth one gives 10 more: 5,125 tiers are the 5,635 of the wiki. */
	static double bestiary(double milestone, double more) {
		if (Double.isNaN(milestone)) return Double.NaN;
		return milestone * 10 + (Double.isNaN(more) ? 0 : Math.max(0, 10 - more)) + Math.floor(milestone / 10) * 10;
	}

	/** Every trophy fish gives 4 for bronze, 8 for silver, 16 for gold and 32 for diamond. */
	private static double trophies(CoachFacts f) {
		return f.num("trophies") * 4 + f.num("trophies.silver") * 8 + f.num("trophies.gold") * 16 + f.num("trophies.diamond") * 32; // one not known: NaN
	}

	/** The XP of all minion tiers: only when every page of Crafted Minions was seen. */
	private static double minions(CoachFacts f) {
		double pages = f.num("minions.pages"), sum = 0;
		if (Double.isNaN(pages)) return Double.NaN;
		for (int p = 1; p <= pages; p++) sum += f.num("minions.xp." + p);
		return sum;
	}
}
