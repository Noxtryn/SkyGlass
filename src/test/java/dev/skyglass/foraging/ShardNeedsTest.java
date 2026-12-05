package dev.skyglass.foraging;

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
	void readsTheAttributeMenu() {
		// the Attribute Menu's lines (SkyAttribute's learn files from Hypixel, 28.11.2026)
		assertEquals(new ShardNeeds.Attr("Phanpyre", "COMMON", 8),
				ShardNeeds.attribute(List.of("Source: Phanpyre Shard (C4)", "Rarity: COMMON", "Enabled: Yes", "Attribute Level: 8")));
		assertEquals(new ShardNeeds.Attr("Glacite Walker", "EPIC", 10),
				ShardNeeds.attribute(List.of("Source: Glacite Walker Shard (E12)", "Rarity: EPIC", "Attribute Level: 10 (MAX!)")));
		assertEquals(new ShardNeeds.Attr("Crow", "", 0), ShardNeeds.attribute(List.of("Source: Crow Shard (C21)", "Syphon 1 shard to unlock!")),
				"not unlocked yet");
		assertNull(ShardNeeds.attribute(List.of("Attributes Found: 120/324", "Attributes Maxed: 15/324")), "the head item is no attribute");
		assertNull(ShardNeeds.attribute(List.of("Source: Crow Shard (C21)")), "without a level line nothing is known");
		assertTrue(ShardNeeds.TITLE.matcher("(1/12) Attribute Menu").matches());
		assertTrue(!ShardNeeds.TITLE.matcher("Attribute Menu Milestones").matches(), "David's Cloak's milestones are no Attribute Menu");
		assertTrue(!ShardNeeds.TITLE.matcher("Hunting Box").matches(), "the owner: not in the Hunting Box");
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
	void withoutSkyAttributeTheMenuPagesCount() {
		ShardNeeds.Lists l = ShardNeeds.fromPages(List.of(new ShardNeeds.Need("Crow", "COMMON", 0, -1, -1, -1, ""),
				new ShardNeeds.Need("Pike", "RARE", 10, -1, -1, -1, ""), new ShardNeeds.Need("Owl", "UNCOMMON", 4, -1, -1, -1, "")));
		assertEquals(List.of("Owl", "Crow"), names(l.levelUp()), "maxed left out, the highest level first");
		assertTrue(l.missing().isEmpty());
		assertTrue(!l.full());
		assertEquals("Uncommon", ShardNeeds.rarityWord("UNCOMMON"));
	}

	@Test
	void theQuestionForTheAi() {
		assertEquals("Wie bekomme ich diesen Shard: Grove?", ShardNeeds.question("Grove"));
	}
}
