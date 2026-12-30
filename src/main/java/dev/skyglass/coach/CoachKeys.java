package dev.skyglass.coach;

import dev.skyglass.planner.ForgeData;
import java.util.LinkedHashMap;
import java.util.Map;

/** The numbers of the coach in words: what a key is called, and which menu shows it while it is not known. */
final class CoachKeys {
	private CoachKeys() {
	}

	/** A number: its name, and what to open once so SkyGlass reads it. */
	private record Key(String name, String hint) {
	}

	private static final Map<String, Key> KEYS = new LinkedHashMap<>();
	private static final Map<String, String> ISLANDS = new LinkedHashMap<>();

	private static void key(String key, String name, String hint) {
		KEYS.put(key, new Key(name, hint));
	}

	static {
		String skills = "Open Your Skills once";
		key("level", "SkyBlock Level", "Open the SkyBlock Menu once");
		key("skillavg", "Skill average", skills);
		for (String s : CoachFacts.SKILLS) key("skill." + s, title(s), skills);
		key("skill.runecrafting", "Runecrafting", skills);
		key("skill.social", "Social", skills);
		for (String s : CoachFacts.SLAYERS) key("slayer." + s, title(s) + " Slayer", s.equals("vampire") ? "Open the Slayer menu in the Rift once" : "Open Maddox's Slayer menu once");
		key("hotm", "Heart of the Mountain", "Open Heart of the Mountain once");
		key("hotf", "Heart of the Forest", "Open Heart of the Forest once");
		key("ap", "Accessory Power", "Open your Accessory Bag once");
		key("power", "A power at Maxwell", "Open your bags once");
		key("minions", "Unique minions", "Open Crafted Minions once");
		key("minionslots", "Minion slots", "Open Crafted Minions once");
		key("cata", "Catacombs", "Not in a menu SkyGlass reads: click to type it");
		key("garden", "Garden", "Go to your Garden once");
		key("collections", "Collections", "Open the SkyBlock Menu once");
		key("bestiary", "Bestiary Milestone", "Open Bestiary Milestones once");
		key("rep", "Faction reputation", "Go to the Crimson Isle once");
		key("dojo", "Dojo points", "Open the Dojo's menu once");
		key("trophies", "Trophy fish", "Open Odger's menu once");
		key("trophies.silver", "Silver trophy fish", "Open Odger's menu once");
		key("trophies.gold", "Gold trophy fish", "Open Odger's menu once");
		key("trophies.diamond", "Diamond trophy fish", "Open Odger's menu once");
		key("timecharms", "Timecharms", "Tick them in the Rift gallery (/sg rift gallery)");
		key("museum", "Museum items", "Open your Museum once");
		key("petscore", "Pet score", "Open your Pets menu once");
		for (String[] i : new String[][] {{"garden", "The Garden"}, {"deep", "The Deep Caverns"}, {"dwarven", "The Dwarven Mines"},
				{"hollows", "The Crystal Hollows"}, {"mineshaft", "A Mineshaft"}, {"end", "The End"}, {"crimson", "The Crimson Isle"},
				{"catacombs", "The Catacombs"}, {"park", "The Park"}, {"galatea", "Galatea"}, {"torrhus", "Torrhus Canyon"},
				{"bayou", "The Backwater Bayou"}, {"lotus", "The Lotus Atoll"}, {"rift", "The Rift"}, {"safari", "The Critter Safari"},
				{"spider", "The Spider's Den"}, {"winter", "Jerry's Workshop"}, {"farming", "The Farming Islands"},
				{"dungeon_hub", "The Dungeon Hub"}, {"kuudra", "Kuudra"}, {"gold", "The Golemforge"}}) ISLANDS.put(i[0], i[1]);
	}

	static boolean known(String key) {
		return KEYS.containsKey(key);
	}

	static boolean isIsland(String key) {
		return ISLANDS.containsKey(key);
	}

	/** "skill.mining" -> "Mining", "hotm" -> "Heart of the Mountain". */
	static String name(String key) {
		Key k = KEYS.get(key);
		return k == null ? key : k.name();
	}

	/** What to open once so the number is known. */
	static String hint(String key) {
		Key k = KEYS.get(key);
		return k == null ? "" : k.hint();
	}

	static String island(String key) {
		return ISLANDS.getOrDefault(key, title(key));
	}

	static String item(String id) {
		return ForgeData.known(id) ? ForgeData.name(id) : title(id);
	}

	/** "SCATHA", "LEGENDARY" -> "Legendary Scatha pet". */
	static String pet(String type, String rarity) {
		return (rarity.isEmpty() ? "" : title(rarity) + " ") + title(type) + " pet";
	}

	/** "ENCHANTED_COAL" -> "Enchanted Coal". */
	static String title(String id) {
		StringBuilder b = new StringBuilder();
		for (String w : id.toLowerCase(java.util.Locale.ROOT).split("_")) {
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}
}
