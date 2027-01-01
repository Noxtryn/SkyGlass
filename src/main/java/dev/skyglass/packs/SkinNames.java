package dev.skyglass.packs;

import dev.skyglass.util.Rx;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Which menu button gets which SkyGlass icon (4.20), read from data/menu_skins.tsv. Pure - no Minecraft, tested. */
public final class SkinNames {
	private SkinNames() {
	}

	private static final class Table {
		/** Icons of the Auction House and the Bazaar (third column "market"). */
		static final java.util.Set<String> MARKET = new java.util.HashSet<>();
		/** Names that are only the beginning of a button's name ("duration:" of "Duration: 6 Hours"). */
		static final Map<String, String> STARTS = new LinkedHashMap<>();
		/** Names that carry a level after them ("farming" of "Farming LX"). */
		static final Map<String, String> LEVELLED = new LinkedHashMap<>();
		/** Stats as the menus write them, with their symbol in front and sometimes the number behind ("Strength" of "\ue00d Strength 573.75"). */
		static final Map<String, String> STATS = new LinkedHashMap<>();
		static final Map<String, String> BY_NAME = read();
	}

	/** Menu button name in small letters -> icon file. */
	static Map<String, String> all() {
		return Table.BY_NAME;
	}

	/** The icon for a button of this name (colour codes and spaces at the ends do not count), or null. */
	public static String of(String name) {
		if (name == null || name.isEmpty()) return null;
		String plain = Rx.noCodes(name).strip().toLowerCase(Locale.ROOT);
		String icon = Table.BY_NAME.get(plain);
		if (icon != null) return icon;
		Map<String, String> stats = Table.STATS;
		if (plain.length() > 2 && plain.charAt(1) == ' ' && !Character.isLetterOrDigit(plain.charAt(0)) && plain.charAt(0) != '☠') return stats.get(VALUE.matcher(plain.substring(2)).replaceFirst("").strip());
		if (!plain.isEmpty() && Character.isDigit(plain.charAt(0))) { // an event by its year: "540th Spooky Festival"
			String event = Table.BY_NAME.get(YEAR.matcher(plain).replaceFirst(""));
			if (event != null) return event;
		}
		for (Map.Entry<String, String> e : Table.STARTS.entrySet()) if (plain.startsWith(e.getKey())) return e.getValue();
		int space = plain.lastIndexOf(' ');
		if (space > 0 && level(plain, space + 1)) return Table.LEVELLED.get(plain.substring(0, space));
		return null;
	}

	/** The number behind a stat's name, and the count before an event's. */
	private static final java.util.regex.Pattern VALUE = java.util.regex.Pattern.compile(" [+-]?[\\d.,]+%?$"), YEAR = java.util.regex.Pattern.compile("^[\\d,]+(?:st|nd|rd|th) ");

	/** The first step of a skill still at level 0 ("Progress to Level I: 0%"; "Level 1" with numbers instead of Roman ones). */
	private static final java.util.regex.Pattern FIRST_STEP = java.util.regex.Pattern.compile("^Progress to Level (?:I|1):");

	/**
	 * A skill still at level 0 (the owner, 6.12.2026: Alchemy): its button is named without a level ("Alchemy"), which alone could be a
	 * loadout's name - the lore says it is a skill on the way to Level I. The skill's icon, or null.
	 */
	public static String atZero(String name, java.util.List<String> lore) {
		if (name == null || lore == null || lore.isEmpty()) return null;
		String icon = Table.LEVELLED.get(Rx.noCodes(name).strip().toLowerCase(Locale.ROOT));
		if (icon == null || !icon.startsWith("skill_")) return null;
		for (String l : lore) if (FIRST_STEP.matcher(Rx.noCodes(l).strip()).find()) return icon;
		return null;
	}

	private static final java.util.regex.Pattern LEVEL = java.util.regex.Pattern.compile("[0-9]{1,3}|(?=[ivxl])(?:xl|l?x{0,3})(?:ix|iv|v?i{0,3})");

	/** Whether the rest of the name from {@code from} is a level: digits, or a Roman number. */
	private static boolean level(String s, int from) {
		if (from >= s.length() || s.length() - from > 7) return false;
		// a Roman number up to 89 (no skill goes higher): "mix" and "mild" are words, not levels
		return LEVEL.matcher(s).region(from, s.length()).matches();
	}

	/** Whether this icon belongs to the Auction House or the Bazaar. */
	static boolean market(String icon) {
		return !Table.BY_NAME.isEmpty() && Table.MARKET.contains(icon);
	}

	private static Map<String, String> read() {
		Map<String, String> out = new LinkedHashMap<>();
		try (InputStream in = SkinNames.class.getResourceAsStream("/assets/skyglass/data/menu_skins.tsv")) {
			if (in == null) return out;
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			for (String line; (line = reader.readLine()) != null;) {
				if (line.isBlank() || line.startsWith("#")) continue;
				String[] f = line.split("\t");
				if (f.length < 2) continue;
				if (f.length > 2 && f[2].strip().equals("market")) Table.MARKET.add(f[0].strip());
				for (String n : f[1].split("\\|")) {
					String key = n.strip().toLowerCase(Locale.ROOT);
					if (key.startsWith("~")) Table.STATS.put(key.substring(1), f[0].strip());
					else if (key.endsWith(" #")) Table.LEVELLED.put(key.substring(0, key.length() - 2), f[0].strip());
					else if (key.endsWith("*")) Table.STARTS.put(key.substring(0, key.length() - 1), f[0].strip());
					else out.put(key, f[0].strip());
				}
			}
		} catch (IOException e) {
			throw new IllegalStateException("menu_skins.tsv could not be read", e);
		}
		return out;
	}
}
