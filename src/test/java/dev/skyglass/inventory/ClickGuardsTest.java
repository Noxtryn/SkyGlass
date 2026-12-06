package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.inventory.ClickGuards.Menu;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Guards against the wrong click: which menu it is, and what an item of your inventory is in it. */
class ClickGuardsTest {
	private static final List<String> TALISMAN = List.of("Grants +5 Speed.", "", "RARE ACCESSORY"), SWORD = List.of("Damage: +120", "", "LEGENDARY SWORD"),
			BOUND = List.of("Damage: +120", "", "* Co-op Soulbound *", "EPIC DUNGEON SWORD"), BAIT = List.of("Increases fishing speed.", "", "COMMON BAIT");

	@Test void theMenuByItsTitle() {
		assertEquals(Menu.AUCTION, ClickGuards.menu("Create BIN Auction", false));
		assertEquals(Menu.AUCTION, ClickGuards.menu("Create Auction", false));
		assertEquals(Menu.TRADE, ClickGuards.menu("You                  Alex", false));
		assertEquals(Menu.ACCESSORY_BAG, ClickGuards.menu("Accessory Bag (2/3)", false));
		assertEquals(Menu.ACCESSORY_BAG, ClickGuards.menu("Accessory Bag", false));
		assertEquals(Menu.NONE, ClickGuards.menu("Accessory Bag Thaumaturgy", false), "the power menu is no bag");
		assertEquals(Menu.SACK_OF_SACKS, ClickGuards.menu("Sack of Sacks", false));
		assertEquals(Menu.NPC_SELL, ClickGuards.menu("Farm Merchant", true));
		assertEquals(Menu.NONE, ClickGuards.menu("Farm Merchant", false));
		assertEquals(Menu.NONE, ClickGuards.menu("Storage", false));
	}

	@Test void theKindLineAndSoulbound() {
		assertEquals("RARE ACCESSORY", ClickGuards.kind(TALISMAN));
		assertEquals("EPIC DUNGEON SWORD", ClickGuards.kind(BOUND));
		assertEquals("", ClickGuards.kind(List.of("just words", "")));
		assertTrue(ClickGuards.soulbound(BOUND));
		assertFalse(ClickGuards.soulbound(SWORD));
	}

	@Test void whatBelongsWhere() {
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.ACCESSORY_BAG, "SPEED_TALISMAN", "player_head", TALISMAN, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.ACCESSORY_BAG, "X", "leather_helmet", List.of("", "EPIC HATCESSORY"), 0, 0));
		assertEquals(ClickGuards.DIMMED, ClickGuards.verdict(Menu.ACCESSORY_BAG, "HYPERION", "iron_sword", SWORD, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.TRADE, "X", "iron_sword", BOUND, 0, 0), "Co-op Soulbound goes to your co-op");
		assertEquals(ClickGuards.DIMMED, ClickGuards.verdict(Menu.TRADE, "X", "iron_sword", List.of("", "* Soulbound *", "EPIC SWORD"), 0, 0));
		assertEquals(ClickGuards.DIMMED, ClickGuards.verdict(Menu.AUCTION, "X", "iron_sword", BOUND, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.TRADE, "HYPERION", "iron_sword", SWORD, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.SACK_OF_SACKS, "LARGE_MINING_SACK", "player_head", List.of(), 0, 0));
		assertEquals(ClickGuards.DIMMED, ClickGuards.verdict(Menu.SACK_OF_SACKS, "HYPERION", "iron_sword", SWORD, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.POTION_BAG, "", "splash_potion", List.of(), 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.FISHING_BAG, "FISH_BAIT", "player_head", BAIT, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.QUIVER, "FLINT_ARROW", "arrow", List.of(), 0, 0));
		assertEquals(ClickGuards.DIMMED, ClickGuards.verdict(Menu.QUIVER, "HYPERION", "iron_sword", SWORD, 0, 0));
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.NONE, "HYPERION", "iron_sword", BOUND, 9e9, 1));
	}

	@Test void aValuableItemIsNotSoldToAShop() {
		// worth a lot, the shop pays next to nothing: guarded
		assertEquals(ClickGuards.GUARDED, ClickGuards.verdict(Menu.NPC_SELL, "HYPERION", "iron_sword", SWORD, 900_000_000, 1));
		// worth little: sold as always
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.NPC_SELL, "COBBLESTONE", "cobblestone", List.of(), 640, 64));
		// worth a lot, but the shop pays about the same (a stack of something the market does not want): sold as always
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.NPC_SELL, "ENCHANTED_DIAMOND_BLOCK", "diamond_block", List.of(), 200_000, 190_000));
		// no price known at all: nothing to guard
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.NPC_SELL, "", "stick", List.of(), 0, 0));
		// a soulbound item is not dimmed in a shop - only its value counts there
		assertEquals(ClickGuards.FINE, ClickGuards.verdict(Menu.NPC_SELL, "X", "iron_sword", BOUND, 0, 0));
	}

	@Test void miningToolsAndWrongExperimentClicks() {
		assertTrue(ClickGuards.miningTool("", "diamond_pickaxe"));
		assertTrue(ClickGuards.miningTool("TITANIUM_DRILL_4", "prismarine_shard"));
		assertTrue(ClickGuards.miningTool("GEMSTONE_GAUNTLET", "player_head"));
		assertFalse(ClickGuards.miningTool("HYPERION", "iron_sword"));
		// Ultrasequencer: number -> slot. After two right clicks number 3 (slot 14) is next
		Map<Integer, Integer> order = Map.of(1, 10, 2, 12, 3, 14, 4, 16);
		assertFalse(Experiments.wrongNumber(order, 2, 14), "the next one");
		assertTrue(Experiments.wrongNumber(order, 2, 16), "a later one");
		assertTrue(Experiments.wrongNumber(order, 2, 10), "one that is done");
		assertFalse(Experiments.wrongNumber(order, 2, 49), "the close button is no number");
		assertFalse(Experiments.wrongNumber(order, 4, 10), "all done: nothing is expected any more");
	}

	/** 6.12.2026: Craft Item's quick crafting slots (recorded: 16, 25, 34; empty ones are "Quick Crafting Slot" panes). */
	@Test void quickCrafting() {
		java.util.Set<String> fine = java.util.Set.of("Enchanted Diamond", "Enchanted Fig Log");
		assertFalse(ClickGuards.rareQuickCraft("Enchanted Diamond", fine), "on the list: a plain click crafts it");
		assertTrue(ClickGuards.rareQuickCraft("Aspect of the End", fine), "a weapon is seldom quick crafted");
		assertFalse(ClickGuards.rareQuickCraft("Quick Crafting Slot", fine), "an empty slot");
		assertFalse(ClickGuards.rareQuickCraft("Aspect of the End", java.util.Set.of()), "no list read: nothing is held back");
		assertEquals(java.util.Set.of(16, 25, 34), ClickGuards.QUICK_SLOTS);
	}
}
