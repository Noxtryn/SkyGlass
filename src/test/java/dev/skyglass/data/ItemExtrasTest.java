package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tooltip extras (5.2): every item below is one seen on the server (Personal Deletor 7000, Moby-Duck, Storm's Chestplate). */
class ItemExtrasTest {
	@Test void whatADeletorHoldsInTheOrderOfItsSlots() {
		Map<String, String> data = new HashMap<>();
		data.put("personal_deletor_4", "END_BOOTS");
		data.put("personal_deletor_2", "GOLD_ORE");
		data.put("personal_deletor_10", "END_CHESTPLATE");
		data.put("personal_deletor_0", "PREMIUM_FLESH");
		data.put("id", "PERSONAL_DELETOR_7000");
		data.put("uuid", "f526eabb");
		assertEquals(List.of("PREMIUM_FLESH", "GOLD_ORE", "END_BOOTS", "END_CHESTPLATE"), ItemExtras.setIn(data), "slot 10 after slot 4, not after slot 1");
		Map<String, String> compactor = Map.of("personal_compact_2", "ENCHANTED_FIG_LOG", "personal_compact_0", "SLIME_BLOCK", "id", "PERSONAL_COMPACTOR_5000");
		assertEquals(List.of("SLIME_BLOCK", "ENCHANTED_FIG_LOG"), ItemExtras.setIn(compactor));
		assertTrue(ItemExtras.setIn(Map.of("id", "PERSONAL_DELETOR_5000")).isEmpty());
	}

	@Test void namesWrappedIntoShortLines() {
		List<String> lines = ItemExtras.wrap(List.of("Premium Flesh", "Glacite Boots", "Gold Ore", "Chum", "End Boots", "Signal Enhancer"), 38);
		assertEquals(List.of("Premium Flesh, Glacite Boots,", "Gold Ore, Chum, End Boots,", "Signal Enhancer"), lines);
		for (String l : lines) assertTrue(l.length() <= 38);
	}

	@Test void hexOfAColour() {
		assertEquals("#1793C4", ItemExtras.hex(1545156), "Storm's Chestplate");
		assertEquals("#000000", ItemExtras.hex(0));
		assertEquals("#034150", ItemExtras.hex(213328));
	}

	@Test void timeHeldAndLeft() {
		assertEquals("10d 4h", ItemExtras.time(881_670));
		assertEquals("3h 12m", ItemExtras.time(3 * 3600 + 12 * 60 + 5));
		assertEquals("45m", ItemExtras.time(45 * 60));
		assertEquals("under a minute", ItemExtras.time(30));
		List<String> moby = List.of("Consume to boost your ☯ Fishing", "Wisdom for 60m.", "", "Keep this item in your inventory to", "increase the bonus up to +30☯",
				"Fishing Wisdom, at which point the item", "evolves!", "", "Current Bonus: +24.4☯ Fishing Wisdom");
		long left = ItemExtras.left(881_670, moby);
		// +24.4 after 244.9 hours: +5.6 more takes about 56 hours
		assertTrue(Math.abs(left - 56.2 * 3600) < 600, "about 56 hours, was " + left / 3600.0);
		assertEquals("2d 8h", ItemExtras.time(left));
		assertEquals(-1, ItemExtras.left(881_670, List.of("Consume to gain +30☯ Fishing Wisdom", "for 60m!")), "an evolved one says no bonus");
		assertEquals(-1, ItemExtras.left(0, moby));
	}

	@Test void filletOfATrophyFish() {
		ItemExtras.load(Map.of("sulphurskitter", Map.of("bronze", 40, "gold", 80), "goldenfish", Map.of("diamond", 1300), "soulfish", Map.of("silver", 48)));
		assertEquals(80, ItemExtras.fillet("SULPHUR_SKITTER_GOLD"));
		assertEquals(1300, ItemExtras.fillet("GOLDEN_FISH_DIAMOND"));
		assertEquals(48, ItemExtras.fillet("SOUL_FISH_SILVER"));
		assertEquals(0, ItemExtras.fillet("GIANT_FRAGMENT_DIAMOND"), "a diamond that is no fish");
		assertEquals(0, ItemExtras.fillet("BULLFROG_GOLD"), "trophy frogs give no fillet");
		assertEquals(0, ItemExtras.fillet("HYPERION"));
		assertEquals(0, ItemExtras.fillet("SULPHUR_SKITTER"));
	}
}
