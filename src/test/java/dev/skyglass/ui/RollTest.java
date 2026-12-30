package dev.skyglass.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RollTest {
	@Test
	void onlyTheDigitsThatChangedMove() {
		assertFalse(Roll.moves("124", "120", 0));
		assertTrue(Roll.moves("124", "120", 2));
		assertTrue(Roll.moves("100", "99", 0)); // a new digit in front
		assertEquals(19.5, Roll.number("~19.5"), 1e-9);
		assertEquals(0, Roll.number("--"));
	}

	@Test
	void theLiquidIsNeverShorterThanItIsHigh() {
		assertEquals(0, Liquid.length(80, 8, 0));
		assertEquals(0, Liquid.length(80, 8, Float.NaN));
		assertEquals(8, Liquid.length(80, 8, 0.01f)); // something is always seen once it began, and its front is round
		assertEquals(40, Liquid.length(80, 8, 0.5f), 1e-4);
		assertEquals(80, Liquid.length(80, 8, 1.4f));
		assertEquals(4, Liquid.length(4, 8, 0.5f));
	}
}
