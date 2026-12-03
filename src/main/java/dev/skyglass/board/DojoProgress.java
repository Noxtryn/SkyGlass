package dev.skyglass.board;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Personal bests read from Master Tao's menu, saved with the SkyBlock profile. */
final class DojoProgress {
	enum Trial {
		FORCE("Knock high-value mobs into lava. Avoid negative-point mobs."),
		STAMINA("Move through gaps in the walls before they reach you."),
		MASTERY("Red targets give 32 points, yellow 16 and green 8."),
		DISCIPLINE("Match sword to helmet. Use wood for leather."),
		SWIFTNESS("Follow the green blocks before the old blocks vanish."),
		CONTROL("Keep your crosshair on the moving skeleton."),
		TENACITY("Dodge fireballs and leave space to move as blocks break.");

		final String tip;
		Trial(String tip) { this.tip = tip; }
		String label() {
			return "Test of " + name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
		}
	}

	record Belt(String name, int points) { }
	private static final Belt[] BELTS = {new Belt("White", 0), new Belt("Yellow", 1000), new Belt("Green", 2000),
			new Belt("Blue", 4000), new Belt("Brown", 6000), new Belt("Black", 7000)};
	private static final Pattern SCORE = Pattern.compile(
			"(?i)^(?:(?:personal |your )?best(?: score)?|(?:your )?high ?score|(?:your )?score):\\s*([0-9][0-9,]*)\\s*(?:points?)?$");
	private static final Pattern RANK = Pattern.compile("(?i)^(?:best |your )?rank:\\s*([FDCBAS])$");
	record Result(int score, String rank) { }

	static boolean menu(String title) {
		return title.equals("dojo challenges") || title.equals("dojo") || title.equals("challenges");
	}

	static Map<Trial, Result> read(Map<Integer, MenuData.Item> items) {
		Map<Trial, Result> results = new EnumMap<>(Trial.class);
		for (var item : items.values()) {
			for (Trial trial : Trial.values()) {
				if (!trial.label().equalsIgnoreCase(item.name().strip())) continue;
				Integer score = null;
				String rank = "";
				for (String lore : item.lore()) {
					String row = lore.strip();
					var points = SCORE.matcher(row);
					if (points.matches()) score = CrimsonReputation.parseTotal(points.group(1));
					var grade = RANK.matcher(row);
					if (grade.matches()) rank = grade.group(1).toUpperCase(Locale.ROOT);
				}
				if (score != null && score <= 1_000_000) results.put(trial, new Result(score, rank));
				break;
			}
		}
		return results;
	}

	static void observe(Map<Integer, MenuData.Item> items) {
		var results = read(items);
		if (results.isEmpty()) return;
		var saved = BoardTracker.crimsonReputation().dojo;
		boolean changed = false;
		for (var entry : results.entrySet()) {
			var old = saved.get(entry.getKey());
			var result = entry.getValue();
			if (old == null || result.score() > old.score() || (result.score() == old.score() && old.rank().isEmpty() && !result.rank().isEmpty())) {
				saved.put(entry.getKey(), result);
				changed = true;
			}
		}
		if (changed) BoardTracker.crimsonChanged();
	}

	static Belt nextBelt(int score) {
		for (Belt belt : BELTS) if (belt.points() > score) return belt;
		return null;
	}

	private DojoProgress() { }
}
