package dev.skyglass.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 3.1: the ghost card counts every gemstone in Fine ones, so the Personal Compactor's Rough → Flawed → Fine adds up right. */
class GhostGemsTest {
	@Test
	void qualitiesInFine() {
		assertEquals(1, GhostGems.asFine("FINE", 1));
		assertEquals(1, GhostGems.asFine("FLAWED", 80));
		assertEquals(1, GhostGems.asFine("ROUGH", 6400));
		assertEquals(80, GhostGems.asFine("FLAWLESS", 1));
		assertEquals(400, GhostGems.asFine("PERFECT", 1));
	}

	@Test
	void compactingChangesNothing() {
		// 80 Flawed come in, the compactor takes them (-80) and makes 1 Fine (+1): still one Fine
		double after = GhostGems.asFine("FLAWED", 80) + GhostGems.asFine("FLAWED", -80) + GhostGems.asFine("FINE", 1);
		assertEquals(1, after, 1e-9);
	}

	@Test
	void ids() {
		assertEquals("ROUGH_JADE_GEM", GhostGems.id("ROUGH_JADE_GEM", "Rough Jade Gemstone"));
		assertEquals("ROUGH_JADE_GEM", GhostGems.id("ROUGH_JADE_GEMSTONE", "Rough Jade Gemstone")); // from the sacks' line
		assertEquals("FLAWED_AMBER_GEM", GhostGems.id("SOMETHING", "§6☘ Flawed Amber Gemstone"));
		assertEquals("FINE_RUBY_GEM", GhostGems.id(null, "Fine Ruby Gemstones"));
		// 3.2: as the chat tells a ghost's gemstone drop - a glyph of Hypixel's font in front of the name
		assertEquals("FINE_PERIDOT_GEM", GhostGems.id(null, " Fine Peridot Gemstone"));
		assertEquals("FLAWED_JADE_GEM", GhostGems.id(null, "☘ Flawed Jade Gemstone"));
		assertNull(GhostGems.id(null, "Volta"));
		assertNull(GhostGems.id("VOLTA", "Volta"));
		assertNull(GhostGems.id("PLASMA", "Plasma"));
	}

	@Test
	void label() {
		assertEquals("12", GhostGems.fineCount(12.0));
		assertEquals("1,200", GhostGems.fineCount(1200.0));
		assertEquals("2.4", GhostGems.fineCount(2.4));
		assertEquals("0.3", GhostGems.fineCount(0.3));
		assertEquals("0.05", GhostGems.fineCount(0.05));
		assertEquals("0.01", GhostGems.fineCount(1 / 6400.0)); // one Rough: a tiny part, never "0"
		assertEquals("0", GhostGems.fineCount(-1));
	}
}
