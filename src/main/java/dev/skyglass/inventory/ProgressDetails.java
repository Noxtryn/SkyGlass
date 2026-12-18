package dev.skyglass.inventory;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ProgressDetails {
	private static final Pattern START = Pattern.compile("must have ([0-9,]+) (?:organic matter|fuel) stored", 2);

	private ProgressDetails() {
	}

	public static String read(String name, List<String> lore) {
		for (int i = 0; i < lore.size(); i++) {
			String line = lore.get(i).strip();
			if (line.startsWith("Stored: ")) {
				long[] f = MenuNumbers.fraction(line);
				if (f != null && f[1] > 0L) {
					if (MenuNumbers.full(lore)) {
						return "Sack full";
					}

					return "Free capacity · " + approximate(line) + Math.max(0L, f[1] - f[0]);
				}
			} else {
				if (line.startsWith("Current Tier: ")) {
					return remaining(line, "upgrade tiers");
				}

				if (line.startsWith("Syphon ")) {
					int[] shard = MenuNumbers.shard(lore);
					if (shard[0] >= 0 && shard[1] > 0) {
						int delta = shard[0] - shard[1];
						return delta < 0 ? "Missing shards · " + -delta : "After syphon · " + delta + " shards";
					}
				} else if (line.startsWith("Progress to ") || line.startsWith("Total Progress:")) {
					int next = i + 1;
					if (next < lore.size() && lore.get(next).isBlank()) {
						next++;
					}

					if (next < lore.size()) {
						String value = lore.get(next).strip();
						if (line.startsWith("Progress to Tier ") && lore.stream().anyMatch(l -> l.startsWith("Kills:"))) {
							return remaining(value, "kills");
						}

						if (line.startsWith("Progress to Milestone ") && name.startsWith("Bestiary Milestone")) {
							return remaining(value, "tiers");
						}

						if (value.endsWith(" XP")) {
							if (line.startsWith("Progress to Level Up:")) {
								return remaining(value, "level XP");
							}

							if (line.startsWith("Progress to Complete Category:")) {
								return remaining(value, "category XP");
							}
						}

						if (line.startsWith("Total Progress:") && lore.contains("Click to select!") && !value.endsWith(" XP")) {
							return remaining(value, "tasks");
						}
					}
				}
			}
		}

		if (name.equals("Fuel Meter") || name.equals("Crop Meter")) {
			Matcher start = START.matcher(String.join(" ", lore).replaceAll("\\s+", " "));
			if (!start.find()) {
				return null;
			}

			long cost = Long.parseLong(start.group(1).replace(",", ""));

			for (String line : lore) {
				long[] f = MenuNumbers.fraction(line);
				if (f != null && cost > 0L) {
					return f[0] < cost ? "To start · " + (cost - f[0]) + " more" : "At start cost · " + f[0] / cost + " batches";
				}
			}
		}

		return null;
	}

	private static String approximate(String line) {
		return line.matches(".*[0-9][kKmMbB].*") ? "≈ " : "";
	}

	private static String remaining(String text, String unit) {
		long[] f = MenuNumbers.fraction(text.replaceFirst(" XP$", ""));
		return f != null && f[1] > f[0] ? "Remaining · " + approximate(text) + (f[1] - f[0]) + " " + unit : null;
	}
}
