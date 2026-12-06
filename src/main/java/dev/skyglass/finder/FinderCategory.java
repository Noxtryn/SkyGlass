package dev.skyglass.finder;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The skill an item belongs to in the item finder (6.12.2026, the owner: "alle items in skill kategorien"). SkyGlass's own reading of an
 * item: a pet by its "Mining Pet" line, gear by the type at the end of its lore ("LEGENDARY DRILL") and, for armour and equipment, by the
 * stats it gives (Mining Speed, Farming Fortune, Sea Creature Chance ...), materials by the collection their id names. Pure - tested.
 */
public enum FinderCategory {
	COMBAT("Combat"), MINING("Mining"), FARMING("Farming"), FISHING("Fishing"), FORAGING("Foraging"), HUNTING("Hunting"),
	ENCHANTING("Enchanting"), ALCHEMY("Alchemy"), ACCESSORIES("Accessories"), OTHER("Other");

	public final String title;

	FinderCategory(String title) {
		this.title = title;
	}

	/** "Mining Pet", "Combat Pet": a pet's skill, in the first lines of its lore. */
	private static final Pattern PET = Pattern.compile("^(Combat|Mining|Farming|Fishing|Foraging|Enchanting|Alchemy|Hunting|Taming) Pet\\b");
	/** The rarity at the start of the type line ("a LEGENDARY DRILL a" when recombobulated). */
	private static final Pattern TYPE = Pattern.compile("^(?:a\\s+)?(?:VERY SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|SUPREME|ADMIN)\\b\\s*([A-Z ]*?)\\s*(?:\\ba)?$");

	private static final String[] MINING_STATS = {"Mining Speed:", "Mining Fortune:", "Pristine:", "Mining Spread:", "Gemstone Fortune:", "Ore Fortune:",
			"Block Fortune:", "Heat Resistance:", "Cold Resistance:"};
	private static final String[] FARMING_STATS = {"Farming Fortune:", "Wheat Fortune:", "Carrot Fortune:", "Potato Fortune:", "Pumpkin Fortune:",
			"Melon Fortune:", "Mushroom Fortune:", "Cactus Fortune:", "Sugar Cane Fortune:", "Nether Wart Fortune:", "Cocoa Beans Fortune:",
			"Sunflower Fortune:", "Moonflower Fortune:", "Wild Rose Fortune:", "Bonus Pest Chance:"};
	private static final String[] FISHING_STATS = {"Sea Creature Chance:", "Fishing Speed:", "Trophy Fish Chance:", "Double Hook Chance:", "Treasure Chance:"};
	private static final String[] FORAGING_STATS = {"Foraging Fortune:", "Sweep:", "Foraging Wisdom:"};
	private static final String[] HUNTING_STATS = {"Hunter Fortune:"};

	// materials: the collection their id names, word for word ("ENCHANTED_COAL" -> COAL -> Mining); checked in this order
	private static final Set<String> MINING_WORDS = Set.of("COAL", "IRON", "GOLD", "DIAMOND", "LAPIS", "EMERALD", "REDSTONE", "QUARTZ", "OBSIDIAN",
			"GLOWSTONE", "GRAVEL", "FLINT", "ICE", "NETHERRACK", "SAND", "MITHRIL", "TITANIUM", "GEMSTONE", "RUBY", "AMBER", "SAPPHIRE", "JADE",
			"AMETHYST", "TOPAZ", "JASPER", "OPAL", "ONYX", "CITRINE", "AQUAMARINE", "PERIDOT", "COBBLESTONE", "STONE", "GLACITE", "UMBER", "TUNGSTEN",
			"MYCEL", "ORE", "STARFALL", "SORROW", "SCRAP");
	private static final Set<String> FISHING_WORDS = Set.of("FISH", "SALMON", "CLOWNFISH", "PUFFERFISH", "PRISMARINE", "CLAY", "LILY", "INK", "SPONGE",
			"SHARK", "MAGMAFISH");
	private static final Set<String> FORAGING_WORDS = Set.of("LOG", "WOOD", "OAK", "SPRUCE", "BIRCH", "JUNGLE", "ACACIA", "MANGROVE", "FIG", "SAPLING",
			"LUSHLILAC");
	private static final Set<String> FARMING_WORDS = Set.of("WHEAT", "CARROT", "POTATO", "PUMPKIN", "MELON", "SEEDS", "MUSHROOM", "COCOA", "CACTUS",
			"CANE", "SUGAR", "FEATHER", "LEATHER", "PORK", "PORKCHOP", "CHICKEN", "MUTTON", "RABBIT", "STALK", "WART", "HAY", "COMPOST", "SUNFLOWER",
			"ROSE", "MOONFLOWER", "BREAD", "CROPIE", "SQUASH", "FERMENTO", "EGG");
	private static final Set<String> COMBAT_WORDS = Set.of("FLESH", "BONE", "STRING", "SPIDER", "EYE", "SULPHUR", "PEARL", "GHAST", "SLIME", "BLAZE",
			"MAGMA", "CHILI", "TARANTULA", "REVENANT", "WOLF", "ENDER", "NULL");

	/** The category of an item: its SkyBlock id ("" when it has none), its plain name and its plain lore lines. */
	public static FinderCategory of(String id, String name, List<String> lore) {
		if (name.startsWith("[Lvl ")) { // a pet: "Mining Pet" stands in its first lines
			for (int i = 0; i < Math.min(4, lore.size()); i++) {
				Matcher m = PET.matcher(lore.get(i).strip());
				if (m.find()) return m.group(1).equals("Taming") ? OTHER : valueOf(m.group(1).toUpperCase(Locale.ROOT));
			}
			return OTHER;
		}
		String type = type(lore);
		if (is(type, "ACCESSORY", "HATCESSORY")) return ACCESSORIES;
		if (is(type, "FISHING ROD", "FISHING WEAPON", "FISHING NET")) return FISHING;
		if (is(type, "DRILL", "PICKAXE", "GAUNTLET", "CHISEL")) return MINING;
		if (is(type, "HOE", "VACUUM")) return FARMING;
		if (is(type, "LASSO")) return HUNTING;
		if (is(type, "AXE")) return stats(lore) == FARMING ? FARMING : FORAGING; // a dicer is an axe with Farming Fortune
		if (is(type, "SWORD", "LONGSWORD", "BOW", "WAND", "DEPLOYABLE")) return COMBAT;
		if (is(type, "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET")) {
			FinderCategory s = stats(lore);
			return s == null ? COMBAT : s;
		}
		if (id.equals("ENCHANTED_BOOK") || id.startsWith("EXP_BOTTLE") || id.endsWith("_EXP_BOTTLE")) return ENCHANTING;
		if (id.equals("POTION") || id.endsWith("_POTION") || id.contains("_POTION_") || is(type, "POTION")) return ALCHEMY;
		if (id.startsWith("SHARD_") || id.endsWith("_SHARD")) return HUNTING;
		FinderCategory m = material(id);
		return m == null ? OTHER : m;
	}

	/** What the item is, from its type line ("DRILL", "DUNGEON SWORD"); "" when the line names only the rarity or there is none. */
	static String type(List<String> lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = lore.get(i).strip();
			int k = 0;
			while (k < line.length() && !Character.isLetter(line.charAt(k))) k++; // drop symbols and obfuscated characters in front
			Matcher m = TYPE.matcher(line.substring(k));
			if (m.matches()) return m.group(1).strip();
		}
		return "";
	}

	/** Whether the type is one of the words, alone or at its end ("DUNGEON SWORD" is a SWORD, a PICKAXE is no AXE). */
	private static boolean is(String type, String... words) {
		for (String w : words) if (type.equals(w) || type.endsWith(" " + w)) return true;
		return false;
	}

	/** The skill the stats of a piece of armour or equipment serve; null for none (combat stats). */
	static FinderCategory stats(List<String> lore) {
		int mining = 0, farming = 0, fishing = 0, foraging = 0, hunting = 0;
		for (String raw : lore) {
			String l = raw.strip();
			mining += count(l, MINING_STATS);
			farming += count(l, FARMING_STATS);
			fishing += count(l, FISHING_STATS);
			foraging += count(l, FORAGING_STATS);
			hunting += count(l, HUNTING_STATS);
		}
		int best = Math.max(Math.max(mining, farming), Math.max(Math.max(fishing, foraging), hunting));
		if (best == 0) return null;
		return best == mining ? MINING : best == farming ? FARMING : best == fishing ? FISHING : best == foraging ? FORAGING : HUNTING;
	}

	private static int count(String line, String[] stats) {
		for (String s : stats) if (line.startsWith(s)) return 1;
		return 0;
	}

	/** A material's skill by the collection word in its id ("ENCHANTED_COAL", "RAW_FISH", "ENCHANTED_OAK_LOG"); null for none. */
	static FinderCategory material(String id) {
		if (id.isEmpty()) return null;
		String[] words = id.split("_");
		for (String w : words) if (MINING_WORDS.contains(w)) return MINING;
		for (String w : words) if (FISHING_WORDS.contains(w)) return FISHING;
		for (String w : words) if (FORAGING_WORDS.contains(w)) return FORAGING;
		for (String w : words) if (FARMING_WORDS.contains(w)) return FARMING;
		for (String w : words) if (COMBAT_WORDS.contains(w)) return COMBAT;
		return null;
	}
}
