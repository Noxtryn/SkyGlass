package dev.skyglass.foraging;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 6.12.2026 (the owner: "der balken schon aber der title nicht beim raus ziehen"): REEL wins over the bar over the same mob. */
class LassoHudTest {
	@Test
	void theReelTag() {
		assertTrue(LassoHud.isReel("REEL"));
		assertTrue(LassoHud.isReel("REEL!"));
		assertTrue(LassoHud.isReel("⇧ REEL ⇧"));
		assertFalse(LassoHud.isReel("Reel"), "a mob's name in small letters");
		assertFalse(LassoHud.isReel("REELS"));
		assertFalse(LassoHud.isReel("--------"), "the bar");
		assertFalse(LassoHud.isReel(""));
	}

	@Test
	void reelBeatsTheBarOverTheSameMob() {
		// the bar 3 blocks away, REEL half a block above it - farther from you, so the old scan showed the bar
		assertTrue(LassoHud.reelWins(true, 3 * 3, true, 3.4 * 3.4, 0.5 * 0.5));
		assertTrue(LassoHud.reelWins(false, 0, true, 10 * 10, Double.MAX_VALUE), "no bar: REEL alone");
		assertTrue(LassoHud.reelWins(true, 6 * 6, true, 2 * 2, 8 * 8), "a REEL nearer than your bar");
		assertFalse(LassoHud.reelWins(true, 3 * 3, true, 12 * 12, 10 * 10), "another hunter's REEL far from your mob");
		assertFalse(LassoHud.reelWins(true, 3 * 3, false, 0, Double.MAX_VALUE), "no REEL: the bar");
	}
}
