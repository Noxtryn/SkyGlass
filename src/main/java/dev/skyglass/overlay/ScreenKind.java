package dev.skyglass.overlay;

import dev.skyglass.config.GlassConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Which SkyBlock menu a chest screen is, decided by its (regex configurable) title. */
public enum ScreenKind {
	ENDER_CHEST, BACKPACK, STORAGE_OVERVIEW, WARDROBE, EQUIPMENT, EQUIPMENT_SETS, LOADOUTS;

	/** Result of a successful title match, with the page numbers if the title carries them. */
	public record Match(ScreenKind kind, int page, int pages, String name) {
	}

	private static final Map<String, Pattern> CACHE = new HashMap<>();

	private static Pattern pattern(String regex) {
		return CACHE.computeIfAbsent(regex, r -> {
			try {
				return Pattern.compile(r);
			} catch (PatternSyntaxException e) {
				return Pattern.compile("(?!)"); // never matches
			}
		});
	}

	public static Match detect(String title) {
		GlassConfig c = GlassConfig.get();
		String t = title.strip();
		Matcher m;
		if ((m = pattern(c.enderChestTitle).matcher(t)).matches()) {
			return new Match(ENDER_CHEST, num(m, 1, 1), num(m, 2, 9), "Ender Chest");
		}
		if ((m = pattern(c.backpackTitle).matcher(t)).matches()) {
			String name = m.groupCount() >= 1 && m.group(1) != null ? m.group(1) : "Backpack";
			return new Match(BACKPACK, num(m, 2, 1), 18, name.isBlank() ? "Backpack" : name);
		}
		if (pattern(c.storageTitle).matcher(t).matches()) {
			return new Match(STORAGE_OVERVIEW, 1, 1, "Storage");
		}
		if ((m = pattern(c.wardrobeTitle).matcher(t)).matches()) {
			int a = num(m, 1, -1) > 0 ? 1 : 3;
			return new Match(WARDROBE, num(m, a, 1), num(m, a + 1, 1), "Wardrobe");
		}
		if (pattern(c.equipmentTitle).matcher(t).matches()) {
			return new Match(EQUIPMENT, 1, 1, "Equipment");
		}
		if ((m = pattern(c.equipmentSetsTitle).matcher(t)).matches()) {
			return new Match(EQUIPMENT_SETS, num(m, 1, 1), num(m, 2, 1), "Equipment Sets");
		}
		if ((m = pattern(c.loadoutTitle).matcher(t)).matches()) {
			return new Match(LOADOUTS, num(m, 1, 1), num(m, 2, 1), "Loadouts");
		}
		return null;
	}

	private static int num(Matcher m, int group, int fallback) {
		try {
			if (group > m.groupCount() || m.group(group) == null) return fallback;
			return Integer.parseInt(m.group(group));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
