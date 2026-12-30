package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 24.12.2026: which island the tab list and the scoreboard speak of. */
class IslandTest {
	@Test
	void byItsNameInTheTabList() {
		assertEquals(Island.GOLD_MINE, Island.detect("Gold Mine", "", "SKYBLOCK"));
		assertEquals(Island.GOLD_MINE, Island.detect("Golemforge", "", "SKYBLOCK"), "what stands there since SkyBlock 0.28");
		assertEquals(Island.DEEP_CAVERNS, Island.detect("Deep Caverns", "", "SKYBLOCK"));
		assertEquals(Island.DWARVEN, Island.detect("Dwarven Mines", "The Forge", "SKYBLOCK"));
		assertEquals(Island.MINESHAFT, Island.detect("Mineshaft", "Glacite Mineshafts", "SKYBLOCK"));
		assertEquals(Island.GALATEA, Island.detect("Galatea", "", "SKYBLOCK"));
	}

	@Test
	void whereThereIsNothingToGoBy() {
		assertEquals(Island.UNKNOWN, Island.detect("", "", ""));
		assertEquals(Island.UNKNOWN, Island.detect(null, null, null));
		assertEquals(Island.RIFT, Island.detect(null, null, "The Rift"));
	}
}
