package dev.skyglass.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 6.12.2026: the big number of a card. Up to 5.2 one that was too long lost its last digits - "1,240,800" crops an hour read "1,240,8". */
class WidgetTest {
	@Test
	void aBigNumberGetsSmallerInsteadOfShorter() {
		assertEquals(2f, Widget.heroScale(38, 89), "999,999 crops/h: as big as ever");
		float s = Widget.heroScale(46, 89); // 1,240,800 crops/h on the farming card
		assertTrue(s < 2f && s > 1.9f, "a touch smaller: " + s);
		assertTrue(46 * s <= 89.01f, "and all of it fits");
		assertEquals(1f, Widget.heroScale(200, 89), "never smaller than the other text (then it ends in three dots)");
		assertEquals(2f, Widget.heroScale(0, 89), "nothing to show");
	}
}
