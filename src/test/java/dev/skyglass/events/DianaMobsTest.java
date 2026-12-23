package dev.skyglass.events;

import static dev.skyglass.events.DianaMobs.ShurikenStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DianaMobsTest {
	@Test void readsBothShurikenGlyphsOnTheFourRareMobs() {
		for (String mob : new String[] {"Minos Inquisitor", "Sphinx", "King Minos", "Manticore"}) {
			String tag = mob + " 12.5M/50M❤";
			assertEquals(MISSING, DianaMobs.shurikenStatus(tag));
			assertEquals(TAGGED, DianaMobs.shurikenStatus(tag + " \uE01A"));
			assertEquals(TAGGED, DianaMobs.shurikenStatus(tag + " ✯"));
		}
	}

	@Test void zeroHpAndOtherMobsHideTheHudEvenWhenTagged() {
		assertEquals(INACTIVE, DianaMobs.shurikenStatus("Manticore 0/50M❤ ✯"));
		assertEquals(INACTIVE, DianaMobs.shurikenStatus("Manticore 0❤ ✯"));
		assertEquals(INACTIVE, DianaMobs.shurikenStatus("Sphinx"));
		assertEquals(INACTIVE, DianaMobs.shurikenStatus("Minos Champion 2M/10M❤ ✯"));
	}

	@Test void kingMinosShieldKeepsShowingTheStatus() {
		assertEquals(MISSING, DianaMobs.shurikenStatus("King Minos 8 Hits"));
		assertEquals(TAGGED, DianaMobs.shurikenStatus("King Minos 3 Hits \uE01A"));
		assertEquals(TAGGED, DianaMobs.shurikenStatus("King Minos 20M / 50M \uE01A"));
		assertEquals(MISSING, DianaMobs.shurikenStatus("8 Hits"), "his name is not in it at that time");
		assertEquals(INACTIVE, DianaMobs.shurikenStatus("Green Jerry 3 Hits"));
	}

	/** The marked mobs: which name tags tell that one is there. */
	@Test
	void whatAMarkedMobIsKnownBy() {
		assertEquals("Minos Inquisitor", DianaMobs.marked("[Lv750] \uE07A Exalted Minos Inquisitor 40M/40M❤", false));
		assertEquals("Gaia Construct", DianaMobs.marked("Gaia Construct 300k/300k❤", false));
		assertEquals("King Minos", DianaMobs.marked("8 Hits", false));
		assertEquals("Sphinx", DianaMobs.marked("Sphinx", false), "she asks her riddle first");
		assertEquals("Manticore", DianaMobs.marked("Manticore", true), "the mob itself");
		org.junit.jupiter.api.Assertions.assertNull(DianaMobs.marked("Manticore", false), "a sign with its name");
		org.junit.jupiter.api.Assertions.assertNull(DianaMobs.marked("Green Jerry 3 Hits", false));
		org.junit.jupiter.api.Assertions.assertNull(DianaMobs.marked("Zealot 13k/13k❤", false));
	}

	@Test
	void confirmedZeroHealth() {
		org.junit.jupiter.api.Assertions.assertTrue(DianaMobs.zeroHealth("[Lv100] Sphinx 0/10M❤", "Sphinx"));
		org.junit.jupiter.api.Assertions.assertTrue(DianaMobs.zeroHealth("Minotaur 0❤", "Minotaur"));
		org.junit.jupiter.api.Assertions.assertFalse(DianaMobs.zeroHealth("Sphinx 0.1/10M❤", "Sphinx"));
		org.junit.jupiter.api.Assertions.assertFalse(DianaMobs.zeroHealth("Sphinx 10/10M❤", "Sphinx"));
		org.junit.jupiter.api.Assertions.assertFalse(DianaMobs.zeroHealth("Sphinx 0%", "Sphinx"));
		org.junit.jupiter.api.Assertions.assertFalse(DianaMobs.zeroHealth("King Minos 0 Hits", "King Minos"));
	}
}
