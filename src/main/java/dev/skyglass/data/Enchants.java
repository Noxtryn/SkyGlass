package dev.skyglass.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * SkyBlock's enchantments: for each the level that counts as good, the highest level, and for stacking enchantments (Compact, Expertise, ...)
 * the counter they grow with and its steps. The list is SkyHanni's: constants/Enchants.json of the SkyHanni-REPO
 * (github.com/hannibal002/SkyHanni-REPO, MIT licence, Copyright (c) 2022 hannibal2), bundled as assets/skyglass/data/enchants.json with that
 * licence next to it. A newer copy is loaded once per start while on Hypixel and kept in config/skyglass/enchants.json.
 */
public final class Enchants {
	private Enchants() {
	}

	public static final String URL = "https://raw.githubusercontent.com/hannibal002/SkyHanni-REPO/main/constants/Enchants.json";

	public enum Kind {
		NORMAL, ULTIMATE, STACKING
	}

	/**
	 * One enchantment. {@code counter}: the custom-data key a stacking enchantment counts in ("compact_blocks"), {@code steps}: the count each
	 * level starts at (level 1 at steps[0]); both empty for the others.
	 */
	public record Ench(String name, String nbt, Kind kind, int good, int max, String counter, long[] steps) {
	}

	/** Lower-case name as the lore shows it ("ultimate wise") -> enchantment. */
	private static volatile Map<String, Ench> byName = Map.of();
	/** Name in the item data ("ultimate_wise") -> enchantment. */
	private static volatile Map<String, Ench> byNbt = Map.of();
	private static Path cache;

	public static void init() {
		cache = GlassConfig.dir().resolve("enchants.json");
		if (Files.exists(cache)) {
			try (Reader r = Files.newBufferedReader(cache, StandardCharsets.UTF_8)) {
				if (parse(JsonParser.parseReader(r))) return;
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Could not read {}: {}", cache, e.toString());
			}
		}
		bundled();
	}

	/** The list that ships with the mod (also what the tests read). */
	static void bundled() {
		try (InputStream in = Enchants.class.getResourceAsStream("/assets/skyglass/data/enchants.json")) {
			if (in != null) parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read the bundled enchantment list: {}", e.toString());
		}
	}

	public static Ench byName(String loreName) {
		return byName.get(key(loreName));
	}

	public static Ench byNbt(String nbt) {
		return byNbt.get(nbt.toLowerCase(Locale.ROOT));
	}

	public static boolean loaded() {
		return !byName.isEmpty();
	}

	private static String key(String s) {
		return s.replace('’', '\'').strip().toLowerCase(Locale.ROOT);
	}

	/** A fresh list from the repository: used when it parses, then kept for the next start. */
	static void read(JsonElement json) {
		if (!parse(json) || cache == null) return;
		try {
			Files.writeString(cache, json.toString(), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
	}

	private static boolean parse(JsonElement json) {
		if (json == null || !json.isJsonObject()) return false;
		Map<String, Ench> names = new HashMap<>();
		Map<String, Ench> nbts = new HashMap<>();
		for (Map.Entry<String, JsonElement> cat : json.getAsJsonObject().entrySet()) {
			Kind kind;
			try {
				kind = Kind.valueOf(cat.getKey().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				continue;
			}
			if (!cat.getValue().isJsonObject()) continue;
			for (Map.Entry<String, JsonElement> e : cat.getValue().getAsJsonObject().entrySet()) {
				if (!e.getValue().isJsonObject()) continue;
				JsonObject o = e.getValue().getAsJsonObject();
				String lore = str(o, "loreName", e.getKey());
				String nbt = str(o, "nbtName", "");
				long[] steps = new long[0];
				if (o.has("stackLevel") && o.get("stackLevel").isJsonArray()) {
					var arr = o.getAsJsonArray("stackLevel");
					steps = new long[arr.size()];
					for (int i = 0; i < steps.length; i++) steps[i] = arr.get(i).getAsLong();
				}
				Ench en = new Ench(lore, nbt, kind, num(o, "goodLevel"), num(o, "maxLevel"), str(o, "nbtNum", ""), steps);
				names.put(key(lore), en);
				if (!nbt.isEmpty()) nbts.put(nbt.toLowerCase(Locale.ROOT), en);
			}
		}
		if (names.size() < 20) return false; // not the list we expect
		byName = names;
		byNbt = nbts;
		return true;
	}

	private static String str(JsonObject o, String k, String def) {
		return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def;
	}

	private static int num(JsonObject o, String k) {
		return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsInt() : 0;
	}
}
