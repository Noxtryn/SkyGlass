package dev.skyglass.board;

import dev.skyglass.SkyGlass;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class MaxwellSimulator {
	static final int MAX_POWER = 9999;
	static final List<String> TUNABLE = List.of("Health", "Defense", "Speed", "Strength", "Intelligence", "Crit Chance", "Crit Damage", "Attack Speed");
	static final List<Power> POWERS = catalog();

	record Power(String name, String stone, int combat, Map<String, Double> scaling, Map<String, Double> fixed) {
		double bonus(String stat, int ap) {
			double factor = multiplier(ap);
			if (!stone.equals("-")) factor /= multiplier(250);
			return scaling.getOrDefault(stat, 0.0) * factor + fixed.getOrDefault(stat, 0.0);
		}
	}

	private MaxwellSimulator() { }

	static double multiplier(int ap) { return 29.97 * Math.pow(Math.log1p(Math.max(0, ap) * 0.0019), 1.2); }
	static int budget(int ap) { return Math.clamp(ap, 0, MAX_POWER) / 10; }
	static double tuning(String stat, int points) { return Math.max(0, points) * MenuData.perPoint(stat); }

	static int index(String name) {
		for (int i = 0; i < POWERS.size(); i++) if (POWERS.get(i).name().equalsIgnoreCase(name)) return i;
		return -1;
	}

	static Map<String, Integer> fit(Map<String, Integer> tuning, int ap) {
		Map<String, Integer> result = new LinkedHashMap<>();
		int remaining = budget(ap);
		for (String stat : TUNABLE) {
			int points = Math.clamp(tuning.getOrDefault(stat, 0), 0, remaining);
			if (points > 0) result.put(stat, points);
			remaining -= points;
		}
		return result;
	}

	private static List<Power> catalog() {
		List<Power> powers = new ArrayList<>();
		try (var input = MaxwellSimulator.class.getResourceAsStream("/assets/skyglass/data/maxwell.tsv")) {
			if (input == null) throw new IOException("Missing Maxwell data");
			try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
				for (String line; (line = reader.readLine()) != null;) {
					if (line.isBlank() || line.startsWith("#")) continue;
					String[] row = line.split("\t");
					powers.add(new Power(row[0], row[1], Integer.parseInt(row[2]), values(row[3]), values(row[4])));
				}
			}
		} catch (IOException | RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not read Accessory Powers", e);
		}
		powers.sort(Comparator.comparing(Power::name));
		return List.copyOf(powers);
	}

	private static Map<String, Double> values(String input) {
		Map<String, Double> result = new LinkedHashMap<>();
		if (!input.equals("-")) for (String pair : input.split(";")) {
			String[] entry = pair.split("=", 2);
			result.put(entry[0], Double.parseDouble(entry[1]));
		}
		return Map.copyOf(result);
	}
}
