package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Phase 9 (5.2): the pest lines from the owner's logs, the tab list's times, the vacuum's lore from his cached items. */
class Phase9Test {
	@Test void pestsByName() {
		assertEquals(Pest.DRAGONFLY, Pest.of("ൠ Dragonfly 1❤"));
		assertEquals(Pest.FLY, Pest.of("ൠ Fly 1❤"), "a Fly is no Dragonfly");
		assertEquals(Pest.PRAYING_MANTIS, Pest.of("Praying Mantis"));
		assertEquals(Pest.SLUG, Pest.of("Slow and Groovy (Slug)"));
		assertEquals(Crop.MUSHROOM, Pest.SLUG.crop());
		assertNull(Pest.FIELD_MOUSE.crop());
		assertNull(Pest.of("Zombie"));
	}

	@Test void theSpawnLine() {
		assertArrayEquals(new String[] {"3", "1"}, GardenAlerts.spawned("YUCK! 3  Pest have spawned in Plot - 1!"));
		assertArrayEquals(new String[] {"1", "12"}, GardenAlerts.spawned("EWW! 1  Pest have spawned in Plot - 12!"));
		assertNull(GardenAlerts.spawned("There are not any Pests on your Garden right now! Keep farming!"));
	}

	@Test void times() {
		assertEquals(72, GardenAlerts.seconds("1m 12s"));
		assertEquals(45, GardenAlerts.seconds("45s"));
		assertEquals(3723, GardenAlerts.seconds("1h 2m 3s"));
		assertEquals(-1, GardenAlerts.seconds("INACTIVE"));
		assertEquals(-1, GardenAlerts.seconds(null));
		assertEquals("3m 12s ago", GardenAlerts.ago(192_000));
	}

	@Test void theVacuum() {
		List<String> lore = List.of("Ability: Stereo Harmony SNEAK LEFT CLICK", "Now Playing: Slow and Groovy (Slug)", "", "Vacuum Bag: 15,886 Pests");
		assertEquals(15_886, GardenAlerts.bag(lore));
		assertEquals(Pest.SLUG, GardenAlerts.playing(lore));
		assertEquals(-1, GardenAlerts.bag(List.of("Farming Tool")));
	}

	@Test void theContestsCrop() {
		assertEquals(Crop.CACTUS, GardenAlerts.contestCrop(List.of("Purse: 88,100", "Jacob's Contest", "Cactus 18m left", "Collected: 43,210")));
		assertEquals(Crop.NETHER_WART, GardenAlerts.contestCrop(List.of("Jacob's Contest", "○ Nether Wart 3m")));
		assertNull(GardenAlerts.contestCrop(List.of("Purse: 88,100")));
	}

	@Test void aTrapThatFills() {
		assertTrue(GardenAlerts.changedToSome("None", "#2"));
		assertFalse(GardenAlerts.changedToSome(null, "#2"), "not on the first look");
		assertFalse(GardenAlerts.changedToSome("#2", "#2, #3"), "only from None");
		assertFalse(GardenAlerts.changedToSome("None", "None"));
	}
}
