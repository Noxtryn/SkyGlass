package dev.skyglass.garden;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The Garden's numbers (5.2, phase 8): the crops each crop milestone takes, tier by tier, and every visitor's rarity - from
 * {@code data/garden.json} (the SkyHanni-REPO's, MIT, licence beside it). Read once, when first asked.
 */
public final class GardenData {
	private GardenData() {
	}

	private static final class Table {
		static final Map<String, long[]> MILESTONES = new HashMap<>();
		static final Map<String, String> RARITY = new HashMap<>();

		static {
			try (InputStream in = GardenData.class.getResourceAsStream("/assets/skyglass/data/garden.json")) {
				if (in != null) {
					JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
					for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("crop_milestones").entrySet()) {
						var a = e.getValue().getAsJsonArray();
						long[] steps = new long[a.size()];
						for (int i = 0; i < steps.length; i++) steps[i] = a.get(i).getAsLong();
						MILESTONES.put(e.getKey(), steps);
					}
					for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("visitors").entrySet())
						RARITY.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue().getAsString().toUpperCase(Locale.ROOT));
				}
			} catch (Exception e) {
				dev.skyglass.SkyGlass.LOGGER.warn("Garden data could not be read: {}", e.toString());
			}
		}
	}

	/** The crops each tier of a crop's milestone takes (index 0: to tier 1); empty when not known. */
	public static long[] milestones(Crop c) {
		long[] s = c == null ? null : Table.MILESTONES.get(c.name());
		return s == null ? new long[0] : s;
	}

	/** A visitor's rarity ("UNCOMMON", "LEGENDARY") by its name; null when the visitor is not known. */
	public static String rarity(String visitor) {
		if (visitor == null) return null;
		String n = dev.skyglass.util.Rx.noCodes(visitor).strip().toLowerCase(Locale.ROOT);
		String r = Table.RARITY.get(n);
		if (r == null) { // a mark after the name in the tab list ("Jerry ✔"): the name alone
			int end = n.length();
			while (end > 0 && !Character.isLetterOrDigit(n.charAt(end - 1)) && n.charAt(end - 1) != '.') end--;
			r = Table.RARITY.get(n.substring(0, end).strip());
		}
		return r;
	}

	/** The colour of a visitor's rarity, -1 when it is not known. */
	public static int rarityColor(String visitor) {
		String r = rarity(visitor);
		if (r == null) return -1;
		return switch (r) {
			case "UNCOMMON" -> 0x55FF55;
			case "RARE" -> 0x5555FF;
			case "LEGENDARY" -> 0xFFAA00;
			case "MYTHIC" -> 0xFF55FF;
			case "SPECIAL" -> 0xFF5555;
			default -> 0xFFFFFF;
		};
	}
}
