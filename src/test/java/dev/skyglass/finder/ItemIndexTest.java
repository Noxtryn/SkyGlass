package dev.skyglass.finder;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** 6.12.2026: the item list's places - how it names and keeps them, the museum's sections, amounts and ages as the dashboard shows them. */
class ItemIndexTest {
	@Test
	void sourcesByCacheKey() {
		assertEquals(ItemIndex.Source.STORAGE, ItemIndex.Source.of("bp:3"));
		assertEquals(ItemIndex.Source.STORAGE, ItemIndex.Source.of("ec:9"));
		assertEquals(ItemIndex.Source.WARDROBE, ItemIndex.Source.of("wardrobe:2"));
		assertEquals(ItemIndex.Source.PETS, ItemIndex.Source.of("pets:1"));
		assertEquals(ItemIndex.Source.ISLAND, ItemIndex.Source.of("chest:1,70,-5"));
		assertEquals(ItemIndex.Source.MUSEUM, ItemIndex.Source.of("museum:combat:1"));
		assertNull(ItemIndex.Source.of("loadout:1"), "sets are no place items lie in");
		assertNull(ItemIndex.Source.of("eqsets:1"));
	}

	@Test
	void placeNames() {
		assertEquals("Backpack 3, slot 12", ItemIndex.label(ItemIndex.Source.STORAGE, "bp:3", 20), "the top row is the menu's: slot 9 is the first");
		assertEquals("Ender Chest 9, slot 1", ItemIndex.label(ItemIndex.Source.STORAGE, "ec:9", 9));
		assertEquals("Pets page 2", ItemIndex.label(ItemIndex.Source.PETS, "pets:2", 10));
		assertEquals("Island double chest at 12, 70, -5", ItemIndex.label(ItemIndex.Source.ISLAND, "chest:12,70,-5;13,70,-5", 0));
		assertEquals("Island chest at 1, 64, 2", ItemIndex.label(ItemIndex.Source.ISLAND, "chest:1,64,2", 0));
		assertEquals("Wardrobe #14 — Boots", ItemIndex.label(ItemIndex.Source.WARDROBE, "wardrobe:2", 31), "page two, fifth column, boots row");
		assertEquals("Museum Special Items", ItemIndex.label(ItemIndex.Source.MUSEUM, "museum:special_items:1", 4));
		assertEquals("Hotbar slot 3", ItemIndex.inventoryLabel(2));
		assertEquals("Inventory slot 1", ItemIndex.inventoryLabel(9));
		assertEquals("Equipped helmet", ItemIndex.inventoryLabel(39));
		assertEquals("Equipped boots", ItemIndex.inventoryLabel(36));
	}

	@Test
	void museumSections() {
		assertEquals("museum:combat:1", IslandChests.museumKey("Museum ➜ Combat"));
		assertEquals("museum:special_items:2", IslandChests.museumKey("(2/3) Museum ➜ Special Items"));
		assertEquals("museum:mining:3", IslandChests.museumKey("Museum ➜ Mining (3/4)"));
		assertNull(IslandChests.museumKey("Your Museum"));
		assertEquals("Special Items", IslandChests.museumSection("museum:special_items:2"));
		assertEquals(2, ItemIndex.page("museum:special_items:2"));
	}

	@Test
	void aLargeChestHasOneKey() {
		BlockPos a = new BlockPos(13, 70, -5), b = new BlockPos(12, 70, -5);
		assertEquals(IslandChests.chest(a, b), IslandChests.chest(b, a), "the same chest, clicked on either half");
		assertEquals("chest:1,64,2", IslandChests.chest(new BlockPos(1, 64, 2), null));
		List<BlockPos> blocks = IslandChests.blocks(IslandChests.chest(a, b));
		assertEquals(2, blocks.size());
		assertTrue(blocks.contains(a) && blocks.contains(b));
		assertArrayEquals(new int[] {1, 64, 2}, IslandChests.posOf("chest:1,64,2"));
		assertTrue(IslandChests.blocks("bp:3").isEmpty());
	}

	@Test
	void alikeItemsShareAGroup() {
		assertEquals("i:ENCHANTED_COAL|Enchanted Coal", ItemIndex.group("", "ENCHANTED_COAL", "Enchanted Coal"));
		assertEquals("u:abc", ItemIndex.group("abc", "HYPERION", "Hyperion"), "a unique item stands alone");
	}

	@Test
	void amountsAndAges() {
		assertEquals("", ItemFinderScreen.compact(1));
		assertEquals("999", ItemFinderScreen.compact(999));
		assertEquals("1k", ItemFinderScreen.compact(1000));
		assertEquals("4.8k", ItemFinderScreen.compact(4_890), "cut, not rounded");
		assertEquals("1.5m", ItemFinderScreen.compact(1_500_000));
		assertEquals("12m", ItemFinderScreen.compact(12_900_000));
		long now = 10_000_000_000L;
		assertEquals("Live", ItemFinderScreen.seen(0, now));
		assertEquals("Seen just now", ItemFinderScreen.seen(now - 30_000, now));
		assertEquals("Seen 5m ago", ItemFinderScreen.seen(now - 5 * 60_000, now));
		assertEquals("Seen 3h ago", ItemFinderScreen.seen(now - 3 * 3_600_000, now));
		assertEquals("Seen 2d ago", ItemFinderScreen.seen(now - 2 * 86_400_000L, now));
	}
}
