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

	private Island(String display) {
		this.display = display;
	}

	/** The same for the name on the sidebar ("Tarantula Broodfather V"). */
	public boolean supportsSlayer(String boss) {
		return supportsSlayer(SlayerCalc.typeOf(boss));
	}

	/**
	 * Whether this quest can be what you do here (27.12.2026): the one answer for the sidebar, the cards, the titles and the profit. It is where its mobs
	 * live; in the Hub, where you take every quest; and on your own island or where SkyGlass does not know the place, there the kills alone say it.
	 * Elsewhere other mobs fill an old quest and nobody does slayer: the wolves among the Glacite mobs, everything that dies in a dungeon.
	 */
	public boolean supportsSlayer(SlayerCalc.Type type) {
		if (this == HUB || this == PRIVATE || this == UNKNOWN) return true;
		return type == null ? !run() && !mining() && !farming() : slayerMobs(type); // null: a boss SkyGlass does not know yet
	}

	/** Whether the mobs of this quest live here, and with them its boss. */
	public boolean slayerMobs(SlayerCalc.Type type) {
		return type != null && switch (type) {
			case REVENANT -> this == HUB;
			case TARANTULA -> this == SPIDER || this == CRIMSON; // the Flaming Spiders of the Burning Desert
			case SVEN -> this == HUB || this == PARK;
			case VOID -> this == END;
			case INFERNO -> this == CRIMSON;
			case VAMPIRE -> this == RIFT;
		};
	}

	/** A run of its own, a dungeon or Kuudra: the cards of what you did before stay away there. */
	public boolean run() {
		return this == CATACOMBS || this == KUUDRA;
	}

	public boolean mining() {
		return this == GOLD_MINE || this == DEEP_CAVERNS || this.advancedMining();
	}

	public boolean advancedMining() {
		return this == DWARVEN || this == HOLLOWS || this == MINESHAFT;
	}

	public boolean cold() {
		return this == DWARVEN || this == MINESHAFT || this == SAFARI;
	}

	public boolean foraging() {
		return this == PARK || this == GALATEA || this == TORRHUS;
	}

	public boolean fishing() {
		return this == BAYOU
			|| this == LOTUS
			|| this == CRIMSON
			|| this == SPIDER
			|| this == PARK
			|| this == WINTER
			|| this == TORRHUS
			|| this == HUB
			|| this == GALATEA
			|| this == HOLLOWS;
	}

	public boolean farming() {
		return this == GARDEN || this == FARMING;
	}

	public boolean combat() {
		return this == SPIDER || this == END || this == CRIMSON || this == KUUDRA || this == CATACOMBS || this == DUNGEON_HUB;
	}

	public static Island detect(String area, String place, String title) {
		Island i = byArea(lower(area));
		if (i != UNKNOWN) {
			return i;
		} else {
			String t = lower(title);
			return t.contains("rift") ? RIFT : byPlace(lower(place));
		}
	}

	private static String lower(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).trim();
	}

	private static Island byArea(String a) {
		if (a.isEmpty()) {
			return UNKNOWN;
		} else if (a.contains("dungeon hub")) {
			return DUNGEON_HUB;
		} else if (a.contains("catacombs") || a.startsWith("dungeon") || a.contains("the catacombs")) {
			return CATACOMBS;
		} else if (a.contains("kuudra")) {
			return KUUDRA;
		} else if (a.contains("mineshaft")) {
			return MINESHAFT;
		} else if (a.contains("dwarven") || a.contains("glacite")) {
			return DWARVEN;
		} else if (a.contains("crystal hollows")) {
			return HOLLOWS;
		} else if (a.contains("gold mine") || a.contains("golemforge")) { // 24.12.2026: the Golemforge took the Gold Mine's place
			return GOLD_MINE;
		} else if (a.contains("deep caverns")) {
			return DEEP_CAVERNS;
		} else if (a.contains("farming islands")) {
			return FARMING;
		} else if (a.equals("garden") || a.contains("the garden")) {
			return GARDEN;
		} else if (a.contains("spider")) {
			return SPIDER;
		} else if (a.equals("the end") || a.equals("end")) {
			return END;
		} else if (a.contains("crimson")) {
			return CRIMSON;
		} else if (a.contains("jerry") || a.contains("winter")) {
			return WINTER;
		} else if (a.equals("the park") || a.equals("park")) {
			return PARK;
		} else if (a.contains("galatea") || a.contains("moonglade")) {
			return GALATEA;
		} else if (a.contains("torrhus")) {
			return TORRHUS;
		} else if (a.contains("backwater") || a.contains("bayou")) {
			return BAYOU;
		} else if (a.contains("lotus")) {
			return LOTUS;
		} else if (a.equals("the rift") || a.contains("rift")) {
			return RIFT;
		} else if (a.contains("dark auction")) {
			return DARK_AUCTION;
		} else if (a.contains("safari")) {
			return SAFARI;
		} else if (a.equals("hub")) {
			return HUB;
		} else {
			return !a.contains("private island") && !a.equals("your island") ? UNKNOWN : PRIVATE;
		}
	}

	private static boolean has(String p, String... words) {
		for (String w : words) {
			if (p.contains(w)) {
				return true;
			}
		}

		return false;
	}

	private static Island byPlace(String p) {
		if (p.isEmpty()) {
			return UNKNOWN;
		} else if (has(p, "mineshaft")) {
			return MINESHAFT;
		} else if (has(
			p,
			"dwarven",
			"glacite",
			"royal mines",
			"forge basin",
			"base camp",
			"royal palace",
			"great ice wall",
			"cliffside veins",
			"rampart",
			"upper mines",
			"lava springs",
			"the mist",
			"fossil research",
			"divan"
		)) {
			return DWARVEN;
		} else if (has(
			p, "nucleus", "goblin holdout", "goblin queen", "mithril deposits", "precursor", "magma fields", "khazad", "fairy grotto", "jungle", "dragon's lair"
		)) {
			return HOLLOWS;
		} else if (has(p, "the garden", "garden")) {
			return GARDEN;
		} else if (has(p, "dragon's nest", "void sepulture", "void slate", "zealot bruiser", "the end")) {
			return END;
		} else if (has(
			p,
			"crimson",
			"blazing fortress",
			"dragontail",
			"mystic marsh",
			"scarleton",
			"smoldering tomb",
			"the wasteland",
			"cathedral",
			"burning desert",
			"belly of the beast"
		)) {
			return CRIMSON;
		} else if (has(p, "spider", "arachne", "gravel mines", "grandma")) {
			return SPIDER;
		} else if (has(p, "catacombs")) {
			return CATACOMBS;
		} else if (has(p, "kuudra")) {
			return KUUDRA;
		} else if (has(p, "birch park", "spruce woods", "savanna", "dark thicket", "howling cave", "the park")) {
			return PARK;
		} else if (has(p, "moonglade")) {
			return GALATEA;
		} else if (has(p, "torrhus")) {
			return TORRHUS;
		} else if (has(p, "backwater", "bayou")) {
			return BAYOU;
		} else if (has(p, "lotus")) {
			return LOTUS;
		} else if (has(p, "jerry", "winter")) {
			return WINTER;
		} else {
			return has(
					p,
					"village",
					"farm",
					"coal mine",
					"ruins",
					"forest",
					"graveyard",
					"wilderness",
					"high level",
					"mountain",
					"fashion",
					"bazaar",
					"auction",
					"library",
					"wizard tower",
					"colosseum",
					"museum"
				)
				? HUB
				: UNKNOWN;
		}
	}
}
