package dev.skyglass.garden;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Rates;
import dev.skyglass.config.GlassConfig;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MedalDistance {
	private static final Pattern SCORE = Pattern.compile("^Collected: ([\\d,]{1,14})(?: (?:items|crops))?$");
	private static final Pattern CUTOFF = Pattern.compile("^(BRONZE|SILVER|GOLD|PLATINUM|DIAMOND) \\(Top [\\d.]{1,5}%\\): ([\\d,]{1,14})$", 2);

	private MedalDistance() {
	}

	private static Map<String, MedalDistance.Cutoffs> history() {
		GardenState garden = BoardTracker.garden();
		if (garden.medals == null) {
			garden.medals = new TreeMap<>();
		}

		return garden.medals;
	}

	static Map<MedalDistance.Medal, Long> cutoffs(List<String> lines) {
		Map<MedalDistance.Medal, Long> out = new EnumMap<>(MedalDistance.Medal.class);

		for (String line : lines) {
			Matcher m = CUTOFF.matcher(line.strip());
			if (m.matches()) {
				long value = number(m.group(2));
				if (value > 0L) {
					out.put(MedalDistance.Medal.valueOf(m.group(1).toUpperCase(Locale.ROOT)), value);
				}
			}
		}

		return out;
	}

	static void remember(String title, List<String> lore) {
		long at = ContestTimes.historicalStart(title);
		if (at >= 0L && at + 1200000L <= System.currentTimeMillis()) {
			Crop crop = null;

			for (String line : lore) {
				String text = line.strip();
				if (text.endsWith(" Contest")) {
					crop = Crop.byName(text.substring(0, text.length() - " Contest".length()));
					if (crop != null) {
						break;
					}
				}
			}

			if (crop != null) {
				Map<MedalDistance.Medal, Long> values = cutoffs(lore);
				Map<String, MedalDistance.Cutoffs> history = history();
				MedalDistance.Cutoffs previous = history.get(crop.name());
				if (!values.isEmpty() && (previous == null || previous.time < at)) {
					history.put(crop.name(), new MedalDistance.Cutoffs(at, values));
					BoardTracker.gardenChanged();
				}
			}
		}
	}

	public static MedalDistance.Goal current() {
		long now = System.currentTimeMillis();
		if (GlassConfig.get().jacobMedalTarget && Contests.next(now).running(now)) {
			List<String> lines = Contests.board();
			if (lines.isEmpty()) {
				return null;
			} else {
				Crop crop = Contests.crop(lines.getFirst());
				long score = -1L;

				for (String line : lines) {
					Matcher m = SCORE.matcher(line);
					if (m.matches()) {
						score = number(m.group(1));
					}
				}

				if (crop != null && score >= 0L) {
					Map<MedalDistance.Medal, Long> live = cutoffs(lines);
					if (!live.isEmpty()) {
						return goal(score, live, false);
					} else {
						MedalDistance.Cutoffs previous = history().get(crop.name());
						return previous == null ? null : goal(score, previous.values, true);
					}
				} else {
					return null;
				}
			}
		} else {
			return null;
		}
	}

	static MedalDistance.Goal goal(long score, Map<MedalDistance.Medal, Long> cutoffs, boolean historical) {
		MedalDistance.Medal highest = null;

		for (MedalDistance.Medal medal : MedalDistance.Medal.values()) {
			Long cutoff = cutoffs.get(medal);
			if (cutoff != null && cutoff > 0L) {
				if (score < cutoff) {
					return new MedalDistance.Goal(medal, cutoff - score, historical);
				}

				highest = medal;
			}
		}

		return highest == null ? null : new MedalDistance.Goal(highest, 0L, historical);
	}

	private static long number(String raw) {
		try {
			return Long.parseLong(raw.replace(",", ""));
		} catch (NumberFormatException var2) {
			return -1L;
		}
	}

	public record Cutoffs(long time, Map<MedalDistance.Medal, Long> values) {
	}

	public record Goal(MedalDistance.Medal medal, long remaining, boolean historical) {
		public String label() {
			String n = this.medal.name().toLowerCase(Locale.ROOT);
			return Character.toUpperCase(n.charAt(0)) + n.substring(1);
		}

		public String value() {
			return this.remaining == 0L ? "cutoff reached" : Rates.compact(this.remaining) + " to go";
		}
	}

	public static enum Medal {
		BRONZE,
		SILVER,
		GOLD,
		PLATINUM,
		DIAMOND;
	}
}
