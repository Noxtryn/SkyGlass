package dev.skyglass.tooltip;

import dev.skyglass.ui.Signs;
import java.util.HashMap;
import java.util.Map;

/** The symbol and the colour of a stat in the tooltip's table. */
record StatLook(int sign, int rgb) {
	private static final Map<String, StatLook> KNOWN = new HashMap<>();
	private static final int RED = 0xFF6B5E, GREEN = 0x6BE08A, BLUE = 0x7C9CFF, AQUA = 0x62D6F5, GOLD = 0xFFC04D, YELLOW = 0xFFE066, PINK = 0xFF8AD8, VIOLET = 0xB79CFF, WHITE = 0xE6EAF2,
			TEAL = 0x5ED6C4;

	private static void put(int sign, int rgb, String... names) {
		for (String n : names) KNOWN.put(n, new StatLook(sign, rgb));
	}

	static {
		put(Signs.CHART, VIOLET, "Gear Score");
		put(Signs.SWORD, RED, "Damage");
		put(Signs.FLAME, RED, "Strength");
		put(Signs.TARGET, BLUE, "Crit Chance");
		put(Signs.SKULL, BLUE, "Crit Damage");
		put(Signs.BOLT, YELLOW, "Attack Speed", "Bonus Attack Speed", "Swing Range", "Shot Cooldown");
		put(Signs.AXE, RED, "Ferocity");
		put(Signs.SPARKLE, RED, "Ability Damage");
		put(Signs.HEART, RED, "Health", "Health Regen", "Vitality", "Mending");
		put(Signs.SHIELD, GREEN, "Defense");
		put(Signs.SHIELD, WHITE, "True Defense");
		put(Signs.SPARKLE, AQUA, "Intelligence");
		put(Signs.WARP, WHITE, "Speed");
		put(Signs.CROWN, GOLD, "Accessory Power", "Magical Power");
		put(Signs.STAR, AQUA, "Magic Find");
		put(Signs.PAW, PINK, "Pet Luck");
		put(Signs.PICKAXE, GOLD, "Mining Speed", "Mining Spread");
		put(Signs.GEM, GOLD, "Mining Fortune", "Gemstone Fortune", "Ore Fortune", "Block Fortune", "Dwarven Metal Fortune");
		put(Signs.SPARKLE, VIOLET, "Pristine", "Gemstone Spread");
		put(Signs.PICKAXE, GREEN, "Breaking Power");
		put(Signs.SNOW, AQUA, "Cold Resistance");
		put(Signs.FLAME, GOLD, "Heat Resistance");
		put(Signs.WHEAT, GOLD, "Farming Fortune", "Wheat Fortune", "Carrot Fortune", "Potato Fortune", "Pumpkin Fortune", "Melon Fortune", "Melon Slice Fortune", "Mushroom Fortune", "Cactus Fortune",
				"Sugar Cane Fortune", "Nether Wart Fortune", "Cocoa Beans Fortune", "Sunflower Fortune", "Moonflower Fortune", "Wild Rose Fortune", "Overbloom");
		put(Signs.BUG, TEAL, "Bonus Pest Chance", "Pest Kill Fortune");
		put(Signs.TREE, GREEN, "Foraging Fortune", "Fig Fortune", "Mangrove Fortune");
		put(Signs.AXE, GREEN, "Sweep");
		put(Signs.FISH, TEAL, "Sea Creature Chance", "Double Hook Chance");
		put(Signs.HOOK, AQUA, "Fishing Speed");
		put(Signs.TROPHY, GOLD, "Trophy Fish Chance", "Trophy Chance");
		put(Signs.CHEST, GOLD, "Treasure Chance");
		put(Signs.DROP, BLUE, "Respiration", "Pressure Resistance");
		put(Signs.EYE, GOLD, "Tracking", "Hunter Fortune", "Hunting Fortune", "Pull");
		put(Signs.SPROUT, GREEN, "Pet Growth", "Fear");
		put(Signs.PEOPLE, GOLD, "Social");
	}

	private static final StatLook WISDOM = new StatLook(Signs.INFO, AQUA), OTHER = new StatLook(Signs.DOT, 0x8E96A6);

	/** Whether this is the name of a stat SkyBlock has. */
	static boolean known(String name) {
		return KNOWN.containsKey(name) || name.endsWith(" Wisdom") || name.endsWith(" Fortune");
	}

	static StatLook of(String name) {
		StatLook s = KNOWN.get(name);
		return s != null ? s : name.endsWith(" Wisdom") ? WISDOM : name.endsWith(" Fortune") ? KNOWN.get("Farming Fortune") : OTHER;
	}
}
