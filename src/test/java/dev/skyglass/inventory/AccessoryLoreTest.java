package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 4.39: what counts as an accessory in the bag, with the lore Hypixel shows there (recorded 4.12.2026). */
class AccessoryLoreTest {
	@Test void theRarityLineMayHaveLinesUnderIt() {
		assertTrue(Accessories.accessory(List.of("Starter Game Stage", "", "Accessory Power: +5", "", "Take 5% less  Damage from ", "Skeletal mobs.", "",
				"a UNCOMMON ACCESSORY a", "", "Left-click to remove!")), "in the bag");
		assertTrue(Accessories.accessory(List.of("Gain +2 Health Regen while burning.", "", "* Soulbound *", "a UNCOMMON ACCESSORY a", "                 ")));
		assertTrue(Accessories.accessory(List.of("Something", "RARE ACCESSORY")), "as it always was");
		assertFalse(Accessories.accessory(List.of("Intermediate Game Stage", "", "Earned through Trophy Fishing on", "the  Lotus Atoll.")), "one the game lists as missing");
		assertFalse(Accessories.accessory(List.of("Damage: +10", "", "RARE SWORD")));
	}
}
