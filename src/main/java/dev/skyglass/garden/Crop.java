package dev.skyglass.garden;

import java.util.Locale;

/**
 * The Garden's crops (5.2, phase 8): the name the game writes, the item whose price a crop has, the tools that farm it (by the start of
 * their SkyBlock id) and the short words a player types. The enum's names are the milestone keys of {@code data/garden.json}.
 */
public enum Crop {
	WHEAT("Wheat", "WHEAT", new String[] {"THEORETICAL_HOE_WHEAT"}),
	CARROT("Carrot", "CARROT_ITEM", new String[] {"THEORETICAL_HOE_CARROT"}, "carrots"),
	POTATO("Potato", "POTATO_ITEM", new String[] {"THEORETICAL_HOE_POTATO"}, "potatoes", "potatos"),
	MELON("Melon", "MELON", new String[] {"MELON_DICER"}, "melons", "melon slice", "melon slices"),
	PUMPKIN("Pumpkin", "PUMPKIN", new String[] {"PUMPKIN_DICER"}, "pumpkins"),
	SUGAR_CANE("Sugar Cane", "SUGAR_CANE", new String[] {"THEORETICAL_HOE_CANE"}, "cane", "sugarcane"),
	COCOA_BEANS("Cocoa Beans", "INK_SACK:3", new String[] {"COCO_CHOPPER"}, "cocoa", "cocoa bean", "beans"),
	CACTUS("Cactus", "CACTUS", new String[] {"CACTUS_KNIFE"}, "cacti"),
	MUSHROOM("Mushroom", "RED_MUSHROOM", new String[] {"FUNGI_CUTTER"}, "mushrooms", "shroom", "shrooms", "red mushroom", "brown mushroom"),
	NETHER_WART("Nether Wart", "NETHER_STALK", new String[] {"THEORETICAL_HOE_WARTS"}, "wart", "warts", "nether warts"),
	MOONFLOWER("Moonflower", "MOONFLOWER", new String[0], "moonflowers", "moon flower"),
	SUNFLOWER("Sunflower", "DOUBLE_PLANT", new String[] {"THEORETICAL_HOE_SUNFLOWER"}, "sunflowers", "sun flower"),
	WILD_ROSE("Wild Rose", "WILD_ROSE", new String[] {"THEORETICAL_HOE_WILD_ROSE"}, "rose", "roses", "wild roses");

	private final String label, item;
	private final String[] tools, words;

	Crop(String label, String item, String[] tools, String... words) {
		this.label = label;
		this.item = item;
		this.tools = tools;
		this.words = words;
	}

	/** The name the game writes ("Sugar Cane"). */
	public String label() {
		return label;
	}

	/** In the order of the crops. */
	private static final int[] COLORS = {0xF2C94C, 0xFF9F43, 0xE0B368, 0xFF6F7D, 0xFF8C2E, 0x9BE15D, 0xC98B5A, 0x4CD07D, 0xFF7B6B, 0xD8455A, 0xA79BFF, 0xFFD23F, 0xFF7AA8};

	/** The crop's colour on the cards (7.12.2026). */
	public int color() {
		return COLORS[ordinal()];
	}

	/** The item one crop is (for its price): "WHEAT", "INK_SACK:3". */
	public String item() {
		return item;
	}

	/** The crop of a name or a short word ("wheat", "Sugar Cane", "warts", "cocoa"); null for anything else. */
	public static Crop byName(String s) {
		if (s == null) return null;
		String n = s.strip().toLowerCase(Locale.ROOT).replace('_', ' ');
		if (n.isEmpty()) return null;
		for (Crop c : values()) {
			if (c.label.toLowerCase(Locale.ROOT).equals(n) || c.label.toLowerCase(Locale.ROOT).replace(" ", "").equals(n.replace(" ", ""))) return c;
			for (String w : c.words) if (w.equals(n)) return c;
		}
		return null;
	}

	/** Farming tools that are for no crop of their own (the SkyHanni-REPO's "extra_farming_tools", MIT), and the Daedalus Axe. */
	private static final java.util.Set<String> ANY_CROP = java.util.Set.of("BASIC_GARDENING_HOE", "ADVANCED_GARDENING_HOE", "BASIC_GARDENING_AXE",
			"ADVANCED_GARDENING_AXE", "ROOKIE_HOE", "BINGHOE", "DAEDALUS_AXE", "STARRED_DAEDALUS_AXE");

	/** 6.12.2026: whether an item is a farming tool at all - one for a crop, or one for any. */
	public static boolean farmingTool(String sbId) {
		return sbId != null && (ANY_CROP.contains(sbId) || ofTool(sbId) != null);
	}

	/** The crop a farming tool farms, by its SkyBlock id ("THEORETICAL_HOE_WHEAT_3" - Wheat); null for any other item. */
	public static Crop ofTool(String sbId) {
		if (sbId == null || sbId.isEmpty()) return null;
		for (Crop c : values()) for (String t : c.tools) if (sbId.startsWith(t)) return c;
		return null;
	}
}
