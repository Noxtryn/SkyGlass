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
		put(Signs.ST_STRENGTH, RED, "Strength");
		put(Signs.ST_CRIT_CHANCE, BLUE, "Crit Chance");
		put(Signs.ST_CRIT_DAMAGE, BLUE, "Crit Damage");
		put(Signs.BOLT, YELLOW, "Attack Speed", "Bonus Attack Speed", "Swing Range", "Shot Cooldown");
		put(Signs.ST_FEROCITY, RED, "Ferocity");
		put(Signs.SPARKLE, RED, "Ability Damage");
		put(Signs.ST_HEALTH, RED, "Health", "Health Regen", "Vitality", "Mending");
		put(Signs.ST_DEFENSE, GREEN, "Defense");
		put(Signs.ST_DEFENSE, WHITE, "True Defense");
		put(Signs.ST_MANA, AQUA, "Intelligence");
		put(Signs.ST_SPEED, WHITE, "Speed");
		put(Signs.CROWN, GOLD, "Accessory Power", "Magical Power");
		put(Signs.ST_MAGIC_FIND, AQUA, "Magic Find");
		put(Signs.ST_PET_LUCK, PINK, "Pet Luck");
		put(Signs.ST_MINING_SPEED, GOLD, "Mining Speed", "Mining Spread");
		put(Signs.ST_MINING_FORTUNE, GOLD, "Mining Fortune", "Gemstone Fortune", "Ore Fortune", "Block Fortune", "Dwarven Metal Fortune");
		put(Signs.ST_PRISTINE, VIOLET, "Pristine", "Gemstone Spread");
		put(Signs.ST_BREAKING_POWER, GREEN, "Breaking Power");
		put(Signs.SNOW, AQUA, "Cold Resistance");
		put(Signs.FLAME, GOLD, "Heat Resistance");
		put(Signs.ST_FARMING_FORTUNE, GOLD, "Farming Fortune", "Wheat Fortune", "Carrot Fortune", "Potato Fortune", "Pumpkin Fortune", "Melon Fortune", "Melon Slice Fortune", "Mushroom Fortune", "Cactus Fortune",
				"Sugar Cane Fortune", "Nether Wart Fortune", "Cocoa Beans Fortune", "Sunflower Fortune", "Moonflower Fortune", "Wild Rose Fortune", "Overbloom");
		put(Signs.BUG, TEAL, "Bonus Pest Chance", "Pest Kill Fortune");
		put(Signs.TREE, GREEN, "Foraging Fortune", "Fig Fortune", "Mangrove Fortune");
		put(Signs.AXE, GREEN, "Sweep");
		put(Signs.ST_SEA_CREATURE, TEAL, "Sea Creature Chance", "Double Hook Chance");
		put(Signs.HOOK, AQUA, "Fishing Speed");
		put(Signs.TROPHY_FISH, GOLD, "Trophy Fish Chance", "Trophy Chance");
		put(Signs.CHEST, GOLD, "Treasure Chance");
		put(Signs.DROP, BLUE, "Respiration", "Pressure Resistance");
		put(Signs.LASSO, GOLD, "Tracking", "Hunter Fortune", "Hunting Fortune", "Pull");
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
