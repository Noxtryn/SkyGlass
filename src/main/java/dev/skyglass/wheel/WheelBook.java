package dev.skyglass.wheel;

import dev.skyglass.board.Island;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What stands on the Glass Wheel (SkyGlass 7, phase 4). Eight places, clockwise from the top. Five are the same everywhere, so the hand learns them; the
 * three at the right are what one needs on this island. A place set in the settings is always what was set there.
 */
public final class WheelBook {
	private WheelBook() {
	}

	public static final int PLACES = 8;

	private static final Map<String, Slot> ALL = new LinkedHashMap<>();

	private static void add(String id, String name, int sign, int rgb, String act) {
		ALL.put(id, new Slot(id, name, sign, rgb, act));
	}

	static {
		add("storage", "Storage", Signs.CHEST, Hues.MONEY, "storage");
		add("wardrobe", "Wardrobe", Signs.SHIELD, Hues.PERKS, "wardrobe");
		add("loadout", "Loadouts", Signs.PERSON, Hues.SKILL, "loadout");
		add("eq", "Equipment", Signs.KEY, Hues.ACCOUNT, "eq");
		add("pets", "Pets", Signs.PAW, Hues.EVENTS, "pets");
		add("home", "Island", Signs.LOC_ISLAND, Hues.ISLAND, "warp home");
		add("hub", "Hub", Signs.LOC_HUB, Hues.GOOD, "warp hub");
		add("dungeon_hub", "Dungeon Hub", Signs.LOC_DUNGEON, Hues.DUNGEON, "warp dungeon_hub");
		add("mines", "Dwarven Mines", Signs.LOC_DWARVEN, Hues.MINING, "warp mines");
		add("forge", "Forge", Signs.ANVIL, Hues.FORGE, "warp forge");
		add("base", "Base Camp", Signs.LOC_GLACITE, 0xA9E8FF, "warp base");
		add("crystals", "Crystal Hollows", Signs.LOC_HOLLOWS, Hues.POWDER, "warp crystals");
		add("deep", "Deep Caverns", Signs.LOC_DEEP_CAVERNS, Hues.OBJECTIVE, "warp deep");
		add("garden", "Garden", Signs.LOC_GARDEN, Hues.FARMING, "warp garden");
		add("barn", "The Barn", Signs.WHEAT, Hues.MONEY, "warp barn");
		add("desert", "Mushroom Desert", Signs.SUN, Hues.OBJECTIVE, "warp desert");
		add("park", "The Park", Signs.LOC_PARK, Hues.FORAGING, "warp park");
		add("galatea", "Galatea", Signs.LOC_GALATEA, Hues.WHISPERS, "warp galatea");
		add("torrhus", "Torrhus Canyon", Signs.SUN, Hues.FORGE, "warp torrhus");
		add("spider", "Spider's Den", Signs.LOC_SPIDER, Hues.SPIDER, "warp spider");
		add("arachne", "Arachne", Signs.TARANTULA, Hues.SLAYER, "warp arachne");
		add("end", "The End", Signs.LOC_END, Hues.END, "warp end");
		add("drag", "Dragon's Nest", Signs.END_DRAGON, Hues.RIFT, "warp drag");
		add("void", "Void Sepulture", Signs.MOON, Hues.PERKS, "warp void");
		add("isle", "Crimson Isle", Signs.LOC_CRIMSON, Hues.CRIMSON, "warp isle");
		add("smold", "Smoldering Tomb", Signs.FLAME, Hues.FORGE, "warp smold");
		add("castle", "Castle", Signs.CROWN, Hues.MONEY, "warp castle");
		add("museum", "Museum", Signs.TROPHY, Hues.ACCOUNT, "warp museum");
		add("bayou", "Backwater Bayou", Signs.LOC_BAYOU, Hues.FISHING, "warp bayou");
		add("maddox", "Call Maddox", Signs.MADDOX, Hues.SLAYER, "call maddox");
		add("hotm", "Heart of the Mountain", Signs.HEART, Hues.POWDER, "hotm");
		add("hotf", "Heart of the Forest", Signs.HEART, Hues.FORAGING, "hotf");
		add("sacks", "Sacks", Signs.BAG, Hues.OBJECTIVE, "sacks");
		add("skills", "Skills", Signs.CHART, Hues.SKILL, "skills");
		add("craft", "Crafting", Signs.GEAR, Hues.OBJECTIVE, "craft");
		add("sbmenu", "SkyBlock Menu", Signs.STAR, Hues.SESSION, "sbmenu");
		add("coach", "Coach", Signs.TARGET, Hues.SESSION, "@coach");
		add("items", "Item list", Signs.INFO, Hues.ISLAND, "@items");
		add("npcs", "NPC list", Signs.PEOPLE, Hues.MAYOR, "@npcs");
		add("photo", "Photo", Signs.SPARKLE, Hues.ACCOUNT, "@photo");
	}

	/** By place: null where the island decides. */
	private static final String[] FIXED = {"storage", null, null, null, "hub", "home", "pets", "wardrobe"};

	/** What an island offers, the most needed first; what is on the wheel already is passed over. */
	private static List<String> here(Island i) {
		return switch (i) {
			case HUB -> List.of("dungeon_hub", "mines", "castle");
			case PRIVATE -> List.of("garden", "mines", "craft");
			case GARDEN -> List.of("eq", "barn", "sacks");
			case FARMING -> List.of("garden", "desert", "sacks");
			case GOLD_MINE, DEEP_CAVERNS -> List.of("mines", "deep", "hotm");
			case DWARVEN, MINESHAFT -> List.of("forge", "base", "hotm");
			case HOLLOWS -> List.of("mines", "forge", "hotm");
			case SPIDER -> List.of("arachne", "maddox", "eq");
			case END -> List.of("drag", "void", "maddox");
			case CRIMSON -> List.of("smold", "isle", "maddox");
			case DUNGEON_HUB, CATACOMBS, KUUDRA -> List.of("loadout", "eq", "dungeon_hub");
			case PARK, GALATEA, TORRHUS -> List.of("galatea", "torrhus", "hotf");
			case SAFARI -> List.of("torrhus", "galatea", "hotf");
			case BAYOU, LOTUS -> List.of("eq", "sacks", "bayou");
			default -> List.of("eq", "skills", "sbmenu");
		};
	}

	private static final List<String> SPARE = List.of("eq", "loadout", "skills", "sacks", "craft", "sbmenu", "coach", "items", "npcs", "photo", "garden", "mines");

	/** Everything one can put on it: SkyGlass's list, then your own shortcuts ("/h"). */
	public static List<Slot> choices(Map<String, String> shortcuts) {
		List<Slot> out = new ArrayList<>(ALL.values());
		if (shortcuts != null) for (var e : new TreeMap<>(shortcuts).entrySet()) if (e.getKey() != null && e.getValue() != null && !e.getValue().isBlank()) out.add(own(e.getKey(), e.getValue()));
		return out;
	}

	private static Slot own(String word, String command) {
		String c = command.strip();
		return new Slot("/" + word, "/" + word, Signs.BOLT, Hues.ACCOUNT, c.startsWith("/") ? c.substring(1) : c);
	}

	private static Slot find(String id, Map<String, String> shortcuts) {
		if (id == null || id.isEmpty()) return null;
		if (id.startsWith("/")) { // a shortcut that was removed: the place is free again
			String c = shortcuts == null ? null : shortcuts.get(id.substring(1));
			return c == null || c.isBlank() ? null : own(id.substring(1), c);
		}
		return ALL.get(id);
	}

	/** The eight places for this island; {@code chosen}: what the settings say, "" for "by itself". */
	public static List<Slot> on(Island island, List<String> chosen, Map<String, String> shortcuts) {
		Slot[] out = new Slot[PLACES];
		Set<String> there = new HashSet<>();
		for (int i = 0; i < PLACES; i++) {
			out[i] = find(chosen != null && i < chosen.size() ? chosen.get(i) : "", shortcuts);
			if (out[i] != null) there.add(out[i].id());
		}
		for (int i = 0; i < PLACES; i++) if (out[i] == null && FIXED[i] != null && there.add(FIXED[i])) out[i] = ALL.get(FIXED[i]);
		List<String> free = new ArrayList<>(here(island));
		free.addAll(SPARE);
		int at = 0;
		for (int i = 0; i < PLACES; i++) while (out[i] == null) {
			String id = free.get(at++);
			if (there.add(id)) out[i] = ALL.get(id);
		}
		return List.of(out);
	}

	/** The place a point lies in, seen from the middle, or -1 near it: there one lets go to do nothing. */
	public static int at(float dx, float dy, float still) {
		if (dx * dx + dy * dy < still * still) return -1;
		double turn = (Math.atan2(dy, dx) / (2 * Math.PI) + 0.25 + 1) * PLACES; // the top is the first
		return (int) Math.floor(turn + 0.5) % PLACES;
	}
}
