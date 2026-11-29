package dev.skyglass.board;

import java.util.Locale;

/**
 * Which SkyBlock island (or dungeon / instance) the player is on. The tab list's "Area: ..." line is the reliable source; the sidebar's
 * place name and title are only a fallback. Pure text logic, so it can be tested without a game.
 */
public enum Island {
	HUB("Hub"), PRIVATE("Private Island"), GARDEN("Garden"), FARMING("Farming Islands"), GOLD_MINE("Gold Mine"), DEEP_CAVERNS("Deep Caverns"),
	DWARVEN("Dwarven Mines"), HOLLOWS("Crystal Hollows"), MINESHAFT("Mineshaft"), SPIDER("Spider's Den"), END("The End"), CRIMSON("Crimson Isle"),
	DUNGEON_HUB("Dungeon Hub"), CATACOMBS("Dungeon"), KUUDRA("Kuudra"), WINTER("Jerry's Workshop"), PARK("The Park"), GALATEA("Galatea"),
	TORRHUS("Torrhus Canyon"), BAYOU("Backwater Bayou"), LOTUS("Lotus Atoll"), RIFT("The Rift"), DARK_AUCTION("Dark Auction"), SAFARI("Critter Safari"),
	UNKNOWN("");

	public final String display;

	Island(String display) {
		this.display = display;
	}

	/** Gold Mine, Deep Caverns and the three islands with the full mining system. */
	public boolean mining() {
		return this == GOLD_MINE || this == DEEP_CAVERNS || advancedMining();
	}

	/** Dwarven Mines (incl. Glacite Tunnels), Crystal Hollows, Mineshaft: commissions, powder, forge, HotM matter here. */
	public boolean advancedMining() {
		return this == DWARVEN || this == HOLLOWS || this == MINESHAFT;
	}

	public boolean cold() {
		return this == DWARVEN || this == MINESHAFT || this == SAFARI;
	}

	public boolean foraging() {
		return this == PARK || this == GALATEA || this == TORRHUS;
	}

	/**
	 * Islands where fishing is a real activity (hotspots, trophy fish, sea creatures) - Galatea (Moonglade Marsh) and the Crystal Hollows
	 * (lava, worms) as well since 1.57.0: the fishing lines of the board stayed empty there.
	 */
	public boolean fishing() {
		return this == BAYOU || this == LOTUS || this == CRIMSON || this == SPIDER || this == PARK || this == WINTER || this == TORRHUS || this == HUB
				|| this == GALATEA || this == HOLLOWS;
	}

	public boolean farming() {
		return this == GARDEN || this == FARMING;
	}

	public boolean combat() {
		return this == SPIDER || this == END || this == CRIMSON || this == KUUDRA || this == CATACOMBS || this == DUNGEON_HUB;
	}

	/** Detects the island from the tab list's area name, falling back to the sidebar place and title. */
	public static Island detect(String area, String place, String title) {
		Island i = byArea(lower(area));
		if (i != UNKNOWN) return i;
		String t = lower(title);
		if (t.contains("rift")) return RIFT;
		return byPlace(lower(place));
	}

	private static String lower(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).trim();
	}

	private static Island byArea(String a) {
		if (a.isEmpty()) return UNKNOWN;
		if (a.contains("dungeon hub")) return DUNGEON_HUB;
		if (a.contains("catacombs") || a.startsWith("dungeon") || a.contains("the catacombs")) return CATACOMBS;
		if (a.contains("kuudra")) return KUUDRA;
		if (a.contains("mineshaft")) return MINESHAFT;
		if (a.contains("dwarven") || a.contains("glacite")) return DWARVEN;
		if (a.contains("crystal hollows")) return HOLLOWS;
		if (a.contains("gold mine")) return GOLD_MINE;
		if (a.contains("deep caverns")) return DEEP_CAVERNS;
		if (a.contains("farming islands")) return FARMING;
		if (a.equals("garden") || a.contains("the garden")) return GARDEN;
		if (a.contains("spider")) return SPIDER;
		if (a.equals("the end") || a.equals("end")) return END;
		if (a.contains("crimson")) return CRIMSON;
		if (a.contains("jerry") || a.contains("winter")) return WINTER;
		if (a.equals("the park") || a.equals("park")) return PARK;
		if (a.contains("galatea") || a.contains("moonglade")) return GALATEA;
		if (a.contains("torrhus")) return TORRHUS;
		if (a.contains("backwater") || a.contains("bayou")) return BAYOU;
		if (a.contains("lotus")) return LOTUS;
		if (a.equals("the rift") || a.contains("rift")) return RIFT;
		if (a.contains("dark auction")) return DARK_AUCTION;
		if (a.contains("safari")) return SAFARI;
		if (a.equals("hub")) return HUB;
		if (a.contains("private island") || a.equals("your island")) return PRIVATE;
		return UNKNOWN;
	}

	private static boolean has(String p, String... words) {
		for (String w : words) if (p.contains(w)) return true;
		return false;
	}

	private static Island byPlace(String p) {
		if (p.isEmpty()) return UNKNOWN;
		if (has(p, "mineshaft")) return MINESHAFT;
		if (has(p, "dwarven", "glacite", "royal mines", "forge basin", "base camp", "royal palace", "great ice wall", "cliffside veins", "rampart", "upper mines", "lava springs", "the mist", "fossil research", "divan")) return DWARVEN;
		if (has(p, "nucleus", "goblin holdout", "goblin queen", "mithril deposits", "precursor", "magma fields", "khazad", "fairy grotto", "jungle", "dragon's lair")) return HOLLOWS;
		if (has(p, "the garden", "garden")) return GARDEN;
		if (has(p, "dragon's nest", "void sepulture", "void slate", "zealot bruiser", "the end")) return END;
		if (has(p, "crimson", "blazing fortress", "dragontail", "mystic marsh", "scarleton", "smoldering tomb", "the wasteland", "cathedral", "burning desert", "belly of the beast")) return CRIMSON;
		if (has(p, "spider", "arachne", "gravel mines", "grandma")) return SPIDER;
		if (has(p, "catacombs")) return CATACOMBS;
		if (has(p, "kuudra")) return KUUDRA;
		if (has(p, "birch park", "spruce woods", "savanna", "dark thicket", "howling cave", "the park")) return PARK;
		if (has(p, "moonglade")) return GALATEA;
		if (has(p, "torrhus")) return TORRHUS;
		if (has(p, "backwater", "bayou")) return BAYOU;
		if (has(p, "lotus")) return LOTUS;
		if (has(p, "jerry", "winter")) return WINTER;
		if (has(p, "village", "farm", "coal mine", "ruins", "forest", "graveyard", "wilderness", "high level", "mountain", "fashion", "bazaar", "auction", "library", "wizard tower", "colosseum", "museum")) return HUB;
		return UNKNOWN;
	}
}
