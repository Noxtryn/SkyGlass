package dev.skyglass.foraging;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the Safari's card and helpers are for the Safari itself, not for the place with its NPCs in the Torrhus Canyon. */
class SafariPlaceTest {
	private static final List<String> NOTHING = List.of("12/24/26 mini12A", "Purse: 1,000");

	@Test
	void inFrontOfItYouAreNotThere() {
		assertFalse(HuntingEsp.safari(Island.TORRHUS, "critter safari entrance", NOTHING), "at the Safari Manager");
		assertFalse(HuntingEsp.safari(Island.TORRHUS, "critter safari", NOTHING), "whatever the place is called there");
		assertFalse(HuntingEsp.safari(Island.UNKNOWN, "critter safari entrance", NOTHING), "and before the island is known");
		assertFalse(HuntingEsp.safari(Island.HUB, "village", NOTHING));
		assertFalse(HuntingEsp.safari(Island.UNKNOWN, "", List.of()));
	}

	@Test
	void inItYouAre() {
		assertTrue(HuntingEsp.safari(Island.SAFARI, "icy biome", NOTHING));
		assertTrue(HuntingEsp.safari(Island.SAFARI, "", List.of()));
		assertTrue(HuntingEsp.safari(Island.UNKNOWN, "critter safari", NOTHING), "the island is not known yet");
		assertTrue(HuntingEsp.safari(Island.UNKNOWN, "icy biome", List.of("Captured Mobs: 3")), "its own line on the board");
	}
}
