package dev.skyglass.board;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** What the Hypixel SkyBlock sidebar says right now, sorted into fields (pure data, no Minecraft classes). */
public final class BoardState {
	/** Numbers the sidebar shows as "Label: value". */
	public enum Stat {
		PURSE("Purse", "Purse", 0xFFB347, false),
		PIGGY("Piggy", "Piggy", 0xFFB347, false),
		BITS("Bits", "Bits", 0x55E6E6, false),
		MOTES("Motes", "Motes", 0xFF7FE0, false),
		COPPER("Copper", "Copper", 0xE8924F, false),
		NORTH_STARS("North Stars", "North Stars", 0x7FD4FF, false),
		GEMS("Gems", "Gems", 0x6BE68A, false),
		SOWDUST("Sowdust", "Sowdust", 0xD9B77A, false),
		PELTS("Pelts", "Pelts", 0xC99A6B, false),
		WHISPERS("Whispers", "Whispers", 0x6FE3A8, false),
		HOTF("HOTF", "HOTF", 0x8EE07C, false),
		TOKENS("Tokens", "Tokens", 0xFFD76B, false),
		HEAT("Heat", "Heat", 0xFF6A5C, false),
		COLD("Cold", "Cold", 0x7FD8FF, false),
		MITHRIL("Mithril Powder", "Mithril", 0x3FD08A, true),
		GEMSTONE("Gemstone Powder", "Gemstone", 0xFF7AD9, true),
		GLACITE("Glacite Powder", "Glacite", 0x76D8FF, true);

		/** Exactly as the sidebar writes it. */
		public final String label;
		/** Shorter text for the panel. */
		public final String shown;
		public final int color;
		public final boolean powder;

		Stat(String label, String shown, int color, boolean powder) {
			this.label = label;
			this.shown = shown;
			this.color = color;
			this.powder = powder;
		}

		public static Stat byLabel(String s) {
			for (Stat st : values()) if (st.label.equalsIgnoreCase(s)) return st;
			// the older powder lines are written without "Powder"
			if (s.equalsIgnoreCase("Mithril") || s.equalsIgnoreCase("Gemstone") || s.equalsIgnoreCase("Glacite")) return byLabel(s + " Powder");
			return null;
		}
	}

	/** One stat: the value as written ("1,234,567") and the gain the server printed behind it, if any ("+250"). */
	public record Entry(String value, String gain) {
	}

	public String title = "";
	/** "11/25/26" and the lobby code ("m113B"). */
	public String date = "";
	public String lobby = "";
	/** "Late Autumn 14th" and "10:40pm" (+ the sun / moon symbol). */
	public String skyblockDate = "";
	public String time = "";
	/** "Village" and the symbol before it (the zone sign, or the Rift's). */
	public String location = "";
	public String locationIcon = "";
	public final Map<Stat, Entry> stats = new EnumMap<>(Stat.class);
	/** Slayer quest: boss name, status text ("Slay the boss!", "(12/100) Combat XP") and the progress if the status has numbers. */
	public String slayerBoss = "";
	public String slayerStatus = "";
	public double slayerCurrent = -1;
	public double slayerNeeded = -1;
	public final List<String> objective = new ArrayList<>();
	/** Every non-empty line, cleaned, in sidebar order (the modules look for what they know with regexes). */
	public final List<String> lines = new ArrayList<>();
	/** "Dragon Essence" -> its entry (dungeon / event boards). */
	public final Map<String, Entry> essence = new java.util.LinkedHashMap<>();
	/** Everything the parser did not recognise (events, dungeon lines, ...), in sidebar order. */
	public final List<String> extras = new ArrayList<>();
	public String footer = "";
	/** The sidebar looks like SkyBlock's (title, or date + time lines). */
	public boolean skyblock;

	/** The first line that matches, or null. */
	public java.util.regex.Matcher find(java.util.regex.Pattern p) {
		for (String l : lines) {
			java.util.regex.Matcher m = p.matcher(l);
			if (m.find()) return m;
		}
		return null;
	}

	public boolean hasSlayer() {
		return !slayerBoss.isEmpty() || !slayerStatus.isEmpty();
	}
}
