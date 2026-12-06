package dev.skyglass.garden;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/**
 * Farming weight (6.12.2026, asked for): what your crops are worth in the one number farmers compare, Elite's farming weight. How many
 * crops one weight takes is from Elite's own package "farming-weight" (MIT; {@code data/farming_weight.json}, the licence beside it), so
 * the weight you farm - per hour and since the start - is worked out on your computer, without asking anyone.
 * <p>
 * Your total and your rank need Elite's site ({@link EliteRanks}). The mushrooms a Mooshroom Cow adds while you farm another crop are not
 * in here: the tool's counter does not see them.
 */
public final class FarmWeight {
	private FarmWeight() {
	}

	private static final Map<Crop, Double> PER = load();
	/** The crops farmed since the game started, and what they weigh. */
	private static final Map<Crop, Long> FARMED = new EnumMap<>(Crop.class);
	private static volatile double session;

	private static Map<Crop, Double> load() {
		Map<Crop, Double> out = new EnumMap<>(Crop.class);
		try (InputStream in = FarmWeight.class.getResourceAsStream("/assets/skyglass/data/farming_weight.json")) {
			if (in == null) return out;
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("crops_per_weight");
			for (Map.Entry<String, JsonElement> e : o.entrySet()) out.put(Crop.valueOf(e.getKey()), e.getValue().getAsDouble());
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Farming weight data could not be read: {}", e.toString());
		}
		return out;
	}

	/** What so many of a crop weigh; 0 for no crop. */
	static double of(Crop c, double crops) {
		Double per = c == null ? null : PER.get(c);
		return per == null || per <= 0 ? 0 : crops / per;
	}

	/** {@code crops} more came in (the tool's counter grew). */
	static void add(Crop c, long crops) {
		if (c == null || crops <= 0) return;
		FARMED.merge(c, crops, Long::sum);
		session += of(c, crops);
	}

	/** The weight farmed since the game started. */
	static double session() {
		return session;
	}

	/** The crops of one kind farmed since the game started. */
	static long farmed(Crop c) {
		return FARMED.getOrDefault(c, 0L);
	}

	/** The weight an hour brings at the rate you farm right now; 0 while you do not. */
	static double perHour() {
		return of(FarmingHud.crop(), FarmingHud.perHour());
	}
}
