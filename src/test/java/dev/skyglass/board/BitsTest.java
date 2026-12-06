package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 1): bits still to farm, from the Booster Cookie menu as recorded. */
class BitsTest {
	@Test
	void theBoosterCookieMenu() {
		List<String> bits = List.of("Bits are earned from booster", "", "Bits Purse: 16,452", "", "Bits Available: 61,678/82,080",
				"Eligible to farm while you have", "the cookie buff.", "", "Bits Multiplier: 1.9x", "Per Cookie: +9,120 bits available");
		assertArrayEquals(new long[] {61_678, 9_120}, Bits.menu(bits));
		assertArrayEquals(new long[] {-1, -1}, Bits.menu(List.of("Bits Purse: 16,452")));
	}

	@Test
	void countedDownWithEachGain() {
		assertEquals(61_578, Bits.after(61_678, 9_120, 16_452, 16_552), "100 bits farmed");
		assertEquals(61_678, Bits.after(61_678, 9_120, 16_452, 14_952), "1,500 bits spent: nothing farmed");
		assertEquals(0, Bits.after(50, 9_120, 100, 400), "never below 0");
		assertEquals(9_020, Bits.after(0, 9_120, 100, 200), "a gain at 0: a cookie was eaten");
		assertEquals(0, Bits.after(0, -1, 100, 200), "what a cookie adds unknown: stays 0 until the menu is seen");
	}
}
