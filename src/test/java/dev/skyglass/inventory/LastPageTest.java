package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** "/bp -" and "/ec -" (5.2): the last storage page. */
class LastPageTest {
	@Test void thePageFromTheTitle() {
		assertArrayEquals(new Object[] {"bp", 3}, LastPage.page("Large Backpack (Slot #3)"));
		assertArrayEquals(new Object[] {"bp", 12}, LastPage.page("Jumbo Backpack (Slot #12)"));
		assertArrayEquals(new Object[] {"ec", 2}, LastPage.page("Ender Chest (2/9)"));
		assertNull(LastPage.page("Forge Process (Slot #1)"), "ends in a slot, but is no backpack");
		assertNull(LastPage.page("Storage"));
	}

	@Test void theCommandSent() {
		assertEquals("bp 3", LastPage.expand("bp -", 3, 2));
		assertEquals("backpack 3", LastPage.expand("backpack -", 3, 2));
		assertEquals("ec 2", LastPage.expand("ec -", 3, 2));
		assertEquals("enderchest 2", LastPage.expand("EnderChest -", 3, 2));
		assertEquals("ec", LastPage.expand("ec -", 3, 0), "no page seen yet");
		assertEquals("bp 5", LastPage.expand("bp 5", 3, 2), "a page given stays");
		assertEquals("warp hub", LastPage.expand("warp hub", 3, 2));
	}
}
