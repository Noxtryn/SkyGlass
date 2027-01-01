package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 1.1.2027: a pristine find is known with and without the count of a mod that stacks chat lines. */
class PristineLineTest {
	@Test void aStackedLineCountsToo() {
		assertEquals(15, MiningFx.pristines("PRISTINE! You found \u2727 Flawed Topaz Gemstone x15!"));
		assertEquals(15, MiningFx.pristines("PRISTINE! You found \u2727 Flawed Topaz Gemstone x15! (6)"));
		assertEquals(0, MiningFx.pristines("Somebody: PRISTINE! You found nothing (6)"));
	}
}
