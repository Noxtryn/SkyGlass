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
