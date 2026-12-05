package dev.skyglass.fishing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Phase 13 (5.2): the bait slot's lore and the cocoon line (from the owner's logs). */
class Phase13Test {
	@Test void theBait() {
		assertArrayEquals(new Object[] {"Whale Bait", 12}, FishingAlerts.bait(List.of("Active Bait: Whale Bait (12)", "Click to change!")));
		assertArrayEquals(new Object[] {"Fish Bait", 2304}, FishingAlerts.bait(List.of("Active Bait: Fish Bait (2,304)")));
		assertArrayEquals(new Object[] {"", 0}, FishingAlerts.bait(List.of("Active Bait: None")), "no bait");
		assertNull(FishingAlerts.bait(List.of("Active Arrow: Flint Arrow (2,304)")));
	}

	@Test void aCocoon() {
		assertEquals("Crypt Ghoul", FishingAlerts.cocooned("CAUGHT! You cocooned a Crypt Ghoul!"));
		assertEquals("Empyrean Minos Hunter", FishingAlerts.cocooned("CAUGHT! You cocooned a Empyrean Minos Hunter!"));
		assertNull(FishingAlerts.cocooned("YOU COCOONED YOUR SLAYER BOSS"));
	}
}
