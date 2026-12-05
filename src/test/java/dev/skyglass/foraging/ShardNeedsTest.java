package dev.skyglass.foraging;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 5.2 (asked for): the list of the shards you still need beside the Hunting Box - the box's lines, SkyAttribute's list split into
 * "Level up" (ready ones first, then the fewest to the next level) and "Missing", and the question its "?" asks.
 */
class ShardNeedsTest {
	@Test
	void readsTheBoxLines() {
		// seen in the game (a shard in a menu): no level number before the attribute is unlocked, "Syphon 1 more to level up!"
		assertArrayEquals(new int[] {0, 1, 0, 0}, ShardNeeds.lore(List.of("Bird and Trash Lover Family", "", "Fig Sharpening (Foraging)",
				"Grants 0→+5 Sweep", "", "Owned: 0 Shards", "Syphon 1 more to level up!")));
		assertArrayEquals(new int[] {7, 4, 3, 0}, ShardNeeds.lore(List.of("Fig Sharpening III (Foraging)", "Owned: 7 Shards", "Syphon 4 shards to level up!")));
		assertArrayEquals(new int[] {1204, -1, 10, 1}, ShardNeeds.lore(List.of("Forest Fishing X (Fishing)", "Owned: 1,204 Shards", "Attribute Maxed!")));
		assertNull(ShardNeeds.lore(List.of("Click to go back")), "no shard without the Owned line");
	}

	@Test
	void romanNumbers() {
		assertEquals(4, ShardNeeds.roman("IV"));
		assertEquals(9, ShardNeeds.roman("IX"));
		assertEquals(10, ShardNeeds.roman("X"));
		assertEquals(8, ShardNeeds.roman("VIII"));
	}

	private static Map<String, Object> shard(String name, String rarity, int level, int owned, int toNext, int toMax, String where, boolean syphonable) {
		Map<String, Object> m = new HashMap<>();
		m.put("name", name);
		m.put("rarity", rarity);
		m.put("level", level);
		m.put("owned", owned);
		m.put("toNext", toNext);
		m.put("toMax", toMax);
		m.put("where", where);
		m.put("syphonable", syphonable);
		return m;
	}

	private static List<String> names(List<ShardNeeds.Need> l) {
		return l.stream().map(ShardNeeds.Need::name).toList();
	}

	@Test
	void skyAttributesListSplitsAndSorts() {
		ShardNeeds.Lists l = ShardNeeds.fromBridge(List.of(
				shard("Newt", "UNCOMMON", 2, 1, 2, 50, "", true),
				shard("Verdant", "RARE", 1, 0, 1, 47, "", true),
				shard("Grove", "COMMON", 3, 6, 0, 80, "", true), // enough for the next level
				shard("Crow", "COMMON", 0, 0, 1, 96, "Hunting · Galatea", true), // never had
				shard("Ladybug", "LEGENDARY", 0, 0, 1, 24, "Fusion only", true),
				shard("Basilisk", "EPIC", 10, 3, 0, 0, "", true), // maxed: in neither list
				shard("Chameleon", "LEGENDARY", 0, 2, 1, 24, "", false))); // the box cannot level it
		assertEquals(List.of("Grove", "Verdant", "Newt"), names(l.levelUp()), "ready first, then the fewest to the next level");
		assertEquals(List.of("Crow", "Ladybug"), names(l.missing()), "never had, common first");
		assertEquals(1, l.ready());
		assertTrue(l.full());
	}

	@Test
	void withoutSkyAttributeThePagesCount() {
		ShardNeeds.Lists l = ShardNeeds.fromPages(List.of(new ShardNeeds.Need("Crow", "", 0, 0, 1, -1, ""),
				new ShardNeeds.Need("Pike", "", 10, 40, 0, -1, ""), new ShardNeeds.Need("Owl", "", 4, 2, -1, -1, "")));
		assertEquals(List.of("Crow"), names(l.levelUp()), "maxed and unknown left out");
		assertTrue(l.missing().isEmpty());
	}

	@Test
	void theQuestionForTheAi() {
		assertEquals("Wie bekomme ich diesen Shard: Grove?", ShardNeeds.question("Grove"));
	}
}
