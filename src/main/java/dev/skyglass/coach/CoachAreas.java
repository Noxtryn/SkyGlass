package dev.skyglass.coach;

import java.util.List;
import java.util.Map;

/**
 * How far each area is, in one short word and one bar: the number that says the most about it (Mining - the Heart of the Mountain), or the
 * next best one that is known. And the numbers an area's page lists. Plain code.
 */
final class CoachAreas {
	private CoachAreas() {
	}

	/** {@code text} "HotM 7"; "" - nothing is known. {@code progress} 0..1. */
	record Status(String text, double progress) {
		boolean known() {
			return !text.isEmpty();
		}
	}

	/** One number an area can be told by: its key, the word in front of it and its last value. */
	private record Mark(String key, String word, double max) {
	}

	private static final Map<Area, List<Mark>> MARKS = Map.ofEntries(
			Map.entry(Area.LEVEL, List.of(new Mark("level", "Level", 500))),
			Map.entry(Area.MINING, List.of(new Mark("hotm", "HotM", 10), new Mark("skill.mining", "Level", 60))),
			Map.entry(Area.COMBAT, List.of(new Mark("skill.combat", "Level", 60), new Mark("bestiary", "Bestiary", 512))),
			Map.entry(Area.DUNGEONS, List.of(new Mark("cata", "Cata", 50))),
			Map.entry(Area.CRIMSON, List.of(new Mark("rep", "Rep", 12_000), new Mark("dojo", "Dojo", 7000), new Mark("trophies", "Trophies", 18))),
			Map.entry(Area.FORAGING, List.of(new Mark("hotf", "HotF", 8), new Mark("skill.foraging", "Level", 57))),
			Map.entry(Area.FARMING, List.of(new Mark("garden", "Garden", 15), new Mark("skill.farming", "Level", 60))),
			Map.entry(Area.FISHING, List.of(new Mark("skill.fishing", "Level", 50))),
			Map.entry(Area.HUNTING, List.of(new Mark("skill.hunting", "Level", 50))),
			Map.entry(Area.RIFT, List.of(new Mark("timecharms", "Charms", 8))),
			Map.entry(Area.SKILLS, List.of(new Mark("skillavg", "Avg", 55))),
			Map.entry(Area.ACCESSORIES, List.of(new Mark("ap", "AP", 2184))),
			Map.entry(Area.PETS, List.of(new Mark("petscore", "Score", 518))),
			Map.entry(Area.ECONOMY, List.of(new Mark("minionslots", "Slots", 33), new Mark("minions", "Minions", 700))));

	private static final Map<Area, List<String>> NUMBERS = Map.ofEntries(
			Map.entry(Area.LEVEL, List.of("level", "museum")),
			Map.entry(Area.MINING, List.of("hotm", "skill.mining")),
			Map.entry(Area.COMBAT, List.of("skill.combat", "bestiary")),
			Map.entry(Area.SLAYER, List.of("slayer.zombie", "slayer.spider", "slayer.wolf", "slayer.enderman", "slayer.blaze", "slayer.vampire")),
			Map.entry(Area.DUNGEONS, List.of("cata")),
			Map.entry(Area.CRIMSON, List.of("rep", "dojo", "trophies", "trophies.silver", "trophies.gold", "trophies.diamond")),
			Map.entry(Area.FORAGING, List.of("hotf", "skill.foraging")),
			Map.entry(Area.FARMING, List.of("garden", "skill.farming")),
			Map.entry(Area.FISHING, List.of("skill.fishing", "trophies")),
			Map.entry(Area.HUNTING, List.of("skill.hunting")),
			Map.entry(Area.RIFT, List.of("timecharms", "slayer.vampire")),
			Map.entry(Area.SKILLS, List.of("skillavg", "skill.farming", "skill.mining", "skill.combat", "skill.foraging", "skill.fishing", "skill.enchanting",
					"skill.alchemy", "skill.carpentry", "skill.taming", "skill.hunting")),
			Map.entry(Area.ACCESSORIES, List.of("ap")),
			Map.entry(Area.PETS, List.of("petscore", "skill.taming")),
			Map.entry(Area.ECONOMY, List.of("minions", "minionslots")));

	/** The numbers of an area, the most telling one first. */
	static List<String> numbers(Area a) {
		return NUMBERS.getOrDefault(a, List.of());
	}

	static Status of(Area a, CoachFacts f) {
		if (a == Area.SLAYER) { // the five bosses of Maddox together
			double sum = 0;
			boolean any = false;
			for (int i = 0; i < 5; i++) {
				double n = f.num("slayer." + CoachFacts.SLAYERS[i]);
				if (Double.isNaN(n)) continue;
				any = true;
				sum += Math.floor(n);
			}
			return any ? new Status((int) sum + " / 45", Math.min(1, sum / 45)) : new Status("", 0);
		}
		for (Mark m : MARKS.getOrDefault(a, List.of())) {
			double n = f.num(m.key());
			if (Double.isNaN(n)) continue;
			boolean part = m.key().equals("skillavg");
			return new Status(m.word() + " " + Need.number(part ? Math.floor(n * 10) / 10 : Math.floor(n)), Math.max(0, Math.min(1, n / m.max())));
		}
		return new Status("", 0);
	}

	/** What to open once so an area can be told: the hint of its first number that is not known; "" when there is none. */
	static String hint(Area a, CoachFacts f) {
		for (String k : numbers(a)) if (!f.knows(k)) return CoachKeys.hint(k);
		return "";
	}

	/** A number as its row shows it: "42", "34.2", "24 or more", "?" when nobody knows. */
	static String value(String key, CoachFacts f) {
		double n = f.num(key);
		if (!Double.isNaN(n)) return Need.number(key.equals("skillavg") ? Math.floor(n * 10) / 10 : Math.floor(n));
		double least = f.atLeast(key);
		return least > 0 ? Need.number(least) + " or more" : "?";
	}
}
