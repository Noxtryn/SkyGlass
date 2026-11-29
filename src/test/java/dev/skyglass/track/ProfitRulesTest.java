package dev.skyglass.track;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.track.ProfitRules.Activity;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Real SkyBlock grinds (2.2): for each, what lands in your inventory or sacks while you do it - what must count, and what must not (moved
 * gear, bait, other skills' materials, menus). The Bazaar list is a snapshot of the Bazaar's products (src/test/resources).
 */
class ProfitRulesTest {
	private static ProfitRules rules;
	private static Set<String> BAZAAR;

	@BeforeAll
	static void load() throws Exception {
		Set<String> bz = new HashSet<>();
		try (BufferedReader r = new BufferedReader(new InputStreamReader(ProfitRulesTest.class.getResourceAsStream("/bazaar_ids.txt"), StandardCharsets.UTF_8))) {
			for (String l; (l = r.readLine()) != null;) if (!l.isBlank()) bz.add(l.strip());
		}
		BAZAAR = bz;
		rules = new ProfitRules(bz::contains);
	}

	private static void check(Activity a, List<String> yes, List<String> no) {
		List<String> wrong = new ArrayList<>();
		// a typo in the test would pass for nothing: every id must be a real item (the item data or the Bazaar knows it)
		for (List<String> l : List.of(yes, no)) for (String id : l) {
			if (!id.equals("POTION") && !id.equals("SKYBLOCK_COIN") && !dev.skyglass.planner.ForgeData.known(ProfitRules.norm(id)) && !BAZAAR.contains(id)) wrong.add("unknown id " + id);
		}
		for (String id : yes) if (!rules.fits(a, id)) wrong.add("missing " + id);
		for (String id : no) if (rules.fits(a, id)) wrong.add("wrongly counted " + id);
		assertTrue(wrong.isEmpty(), a + ": " + wrong);
	}

	/** Never profit, in any grind. */
	private static final List<String> NEVER = List.of("SKYBLOCK_MENU", "FISH_BAIT", "MINNOW_BAIT", "WHALE_BAIT", "POTION", "ABIPHONE_XIII_PRO_GIGA",
			"HUB_CRYPTS_TRAVEL_SCROLL", "ATTRIBUTE_SHARD_LILY_PUNCHER;1", "SKYBLOCK_COIN");

	private static List<String> plus(List<String> a, String... b) {
		List<String> out = new ArrayList<>(a);
		out.addAll(List.of(b));
		return out;
	}

	@Test
	void dwarvenMinesAndCrystalHollows() {
		check(Activity.MINING,
				List.of("MITHRIL_ORE", "ENCHANTED_MITHRIL", "REFINED_MITHRIL", "TITANIUM_ORE", "ENCHANTED_TITANIUM", "REFINED_TITANIUM", "HARD_STONE", "ENCHANTED_HARD_STONE",
						"CONCENTRATED_STONE", "ROUGH_RUBY_GEM", "FLAWED_RUBY_GEM", "FINE_AMBER_GEM", "FLAWLESS_JADE_GEM", "PERFECT_TOPAZ_GEM", "TREASURITE", "STARFALL",
						"GOBLIN_EGG", "GOBLIN_EGG_BLUE", "SLUDGE_JUICE", "OIL_BARREL", "JUNGLE_HEART", "WISHING_COMPASS", "ASCENSION_ROPE", "PICKONIMBUS", "PREHISTORIC_EGG",
						"CONTROL_SWITCH", "FTX_3070", "SYNTHETIC_HEART", "DIVAN_FRAGMENT", "GEMSTONE_MIXTURE", "GLOSSY_GEMSTONE", "ENCHANTED_GOLD", "ENCHANTED_COBBLESTONE",
						"INK_SACK:4", "ENCHANTED_LAPIS_LAZULI", "BOB_OMB", "YOGGIE"),
				plus(NEVER, "WHEAT", "ENCHANTED_CARROT", "ROTTEN_FLESH", "ENCHANTED_ENDER_PEARL", "LOG", "FIG_LOG", "RAW_FISH", "MITHRIL_PICKAXE", "DIVAN_DRILL",
						"MITHRIL_COAT", "COAL_GENERATOR_1", "LARGE_MINING_SACK", "ASPECT_OF_THE_END", "TITANIUM_ARTIFACT", "GRIZZLY_BAIT"));
	}

	@Test
	void glaciteTunnelsAndMineshafts() {
		check(Activity.MINING,
				List.of("GLACITE", "ENCHANTED_GLACITE", "UMBER", "ENCHANTED_UMBER", "TUNGSTEN", "ENCHANTED_TUNGSTEN", "ROUGH_ONYX_GEM", "FINE_AQUAMARINE_GEM",
						"FLAWED_CITRINE_GEM", "ROUGH_PERIDOT_GEM", "GLACITE_JEWEL", "BEJEWELED_HANDLE", "SKELETON_KEY", "UMBER_KEY", "TUNGSTEN_KEY", "SUSPICIOUS_SCRAP",
						"CLAW_FOSSIL", "HELIX", "TUSK_FOSSIL", "MITHRIL_PLATE", "TUNGSTEN_PLATE", "UMBER_PLATE"),
				plus(NEVER, "DWARVEN_HANDWARMERS", "PORTABLE_CAMPFIRE", "FROZEN_SCYTHE", "ROTTEN_FLESH"));
	}

	@Test
	void gardenFarmingWithPests() {
		check(Activity.FARMING,
				List.of("WHEAT", "SEEDS", "ENCHANTED_WHEAT", "ENCHANTED_HAY_BALE", "BOX_OF_SEEDS", "CARROT_ITEM", "ENCHANTED_CARROT", "ENCHANTED_GOLDEN_CARROT",
						"POTATO_ITEM", "ENCHANTED_BAKED_POTATO", "PUMPKIN", "POLISHED_PUMPKIN", "MELON", "ENCHANTED_MELON_BLOCK", "SUGAR_CANE", "ENCHANTED_SUGAR_CANE",
						"CACTUS", "ENCHANTED_CACTUS", "INK_SACK:3", "ENCHANTED_COCOA", "NETHER_STALK", "MUTANT_NETHER_STALK", "RED_MUSHROOM", "ENCHANTED_RED_MUSHROOM",
						"DOUBLE_PLANT", "COMPOST", "ENCHANTED_COMPOST", "HONEY_JAR", "DUNG", "PLANT_MATTER", "CHEESE_FUEL", "JELLY", "CROPIE", "SQUASH", "FERMENTO",
						"OVERCLOCKER_3000", "VINYL_BEETLE", "ATMOSPHERIC_FILTER", "BURROWING_SPORES", "WILD_ROSE", "MOONFLOWER"),
				plus(NEVER, "MITHRIL_ORE", "ENCHANTED_ROTTEN_FLESH", "CACTUS_HELMET", "WHEAT_GENERATOR_1", "HOT_POTATO_BOOK", "LARGE_AGRONOMY_SACK", "PEST_REPELLENT",
						"FARMER_BOOTS", "MELON_DICER", "ENCHANTED_COBBLESTONE", "LOG", "FERMENTO_HELMET"));
	}

	@Test
	void foragingParkAndGalatea() {
		check(Activity.FORAGING,
				List.of("LOG", "LOG-1", "LOG-2", "LOG_2", "LOG_2-1", "ENCHANTED_OAK_LOG", "ENCHANTED_DARK_OAK_LOG", "FIG_LOG", "ENCHANTED_FIG_LOG", "MANGROVE_LOG",
						"ENCHANTED_MANGROVE_LOG", "HELIX_LOG", "SEA_LUMIES", "ENCHANTED_SEA_LUMIES", "LUSHLILAC", "VINESAP", "TENDER_WOOD", "SAPLING", "SAPLING-3", "APPLE",
						"STRETCHING_STICKS"),
				plus(NEVER, "FIG_AXE", "TREECAPITATOR_AXE", "JUNGLE_AXE", "WHEAT", "COAL", "OAK_GENERATOR_1", "LEAFLET_HELMET", "LARGE_FORAGING_SACK"));
	}

	@Test
	void fishingWaterAndLava() {
		check(Activity.FISHING,
				List.of("RAW_FISH", "RAW_FISH:1", "ENCHANTED_RAW_FISH", "ENCHANTED_COOKED_FISH", "SPONGE", "ENCHANTED_SPONGE", "PRISMARINE_SHARD", "PRISMARINE_CRYSTALS",
						"CLAY_BALL", "ENCHANTED_CLAY_BALL", "INK_SACK", "WATER_LILY", "MAGMA_FISH", "NURSE_SHARK_TOOTH", "RADIOACTIVE_VIAL", "MAGMA_LORD_FRAGMENT",
						"LOTUS", "ENCHANTED_WATER_LILY"),
				plus(NEVER, "MITHRIL_ORE", "WHEAT", "LOG", "ENCHANTED_CARROT", "DARK_BAIT", "SPIKED_BAIT", "HOTSPOT_BAIT"));
	}

	@Test
	void combatAndSlayers() {
		List<String> other = plus(NEVER, "WHEAT", "MITHRIL_ORE", "ENCHANTED_MITHRIL", "LOG", "ENCHANTED_OAK_LOG", "ENCHANTED_CARROT", "ROUGH_RUBY_GEM", "ENCHANTED_ENDSTONE");
		List<String> drops = List.of("ROTTEN_FLESH", "ENCHANTED_ROTTEN_FLESH", "ENDER_PEARL", "ENCHANTED_ENDER_PEARL", "SUMMONING_EYE", "CRYSTAL_FRAGMENT",
				"REVENANT_FLESH", "FOUL_FLESH", "UNDEAD_CATALYST", "WOLF_TOOTH", "GRIZZLY_BAIT", "HAMSTER_WHEEL", "TARANTULA_WEB", "TOXIC_ARROW_POISON", "NULL_SPHERE",
				"DERELICT_ASHE", "MOLTEN_POWDER", "ENCHANTED_BLAZE_POWDER", "BONE", "ENCHANTED_BONE", "STRING", "SPIDER_EYE", "ENCHANTED_INK_SACK");
		check(Activity.COMBAT, drops, other);
		check(Activity.SLAYER, drops, other);
	}

	@Test
	void craftsAreFollowedByTheirRecipe() {
		// a compactor: 160 Diamonds out, an Enchanted Diamond in - the diamonds went into it
		var c = ProfitRules.crafts(new java.util.HashMap<>(java.util.Map.of("DIAMOND", -160L, "ENCHANTED_DIAMOND", 1L)));
		assertTrue(c.fromInventory().equals(java.util.Map.of("DIAMOND", 160L)) && c.fromSacks().isEmpty(), "compactor: " + c);
		// two at once, with diamonds left over (the rest was picked up)
		c = ProfitRules.crafts(new java.util.HashMap<>(java.util.Map.of("DIAMOND", -330L, "ENCHANTED_DIAMOND", 2L)));
		assertTrue(c.fromInventory().equals(java.util.Map.of("DIAMOND", 320L)), "two: " + c);
		// picked up: nothing of the recipe left the inventory - no craft
		c = ProfitRules.crafts(new java.util.HashMap<>(java.util.Map.of("ENCHANTED_DIAMOND", 1L)));
		assertTrue(c.fromInventory().isEmpty() && c.fromSacks().isEmpty(), "pickup: " + c);
		// not enough left for the craft: a pickup while some diamonds went elsewhere - no craft
		c = ProfitRules.crafts(new java.util.HashMap<>(java.util.Map.of("DIAMOND", -64L, "ENCHANTED_DIAMOND", 1L)));
		assertTrue(c.fromInventory().isEmpty(), "too few: " + c);
		// a Box of Seeds from Enchanted Seeds in the inventory
		c = ProfitRules.crafts(new java.util.HashMap<>(java.util.Map.of("ENCHANTED_SEEDS", -160L, "BOX_OF_SEEDS", 1L)));
		assertTrue(c.fromInventory().equals(java.util.Map.of("ENCHANTED_SEEDS", 160L)), "box of seeds: " + c);
		// gemstones: 80 Rough out, a Flawed in
		c = ProfitRules.crafts(new java.util.HashMap<>(java.util.Map.of("ROUGH_RUBY_GEM", -80L, "FLAWED_RUBY_GEM", 1L)));
		assertTrue(c.fromInventory().equals(java.util.Map.of("ROUGH_RUBY_GEM", 80L)), "gem: " + c);
	}
}
