package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The honest chain counter (23.12.2026): a burrow moves its own chain on, a chain nobody goes on with is forgotten. */
class DianaChainsTest {
	@Test void aChainOpensMovesOnAndCloses() {
		DianaChains c = new DianaChains();
		long t = 1_000_000;
		assertEquals(0, c.open(t));
		c.dug(1, 4, t); // a first burrow opens one
		assertEquals(1, c.open(t));
		c.dug(1, 4, t); // a second chain
		assertEquals(2, c.open(t));
		c.dug(2, 4, t); // moves one of them on, opens nothing
		assertEquals(2, c.open(t));
		c.dug(4, 4, t); // a last burrow closes one
		assertEquals(1, c.open(t));
		c.dug(4, 4, t);
		assertEquals(0, c.open(t));
	}

	@Test void aSingleBurrowChainNeverCounts() {
		DianaChains c = new DianaChains();
		long t = 1_000_000;
		c.dug(1, 1, t); // "(1/1)": opens and closes at once
		assertEquals(0, c.open(t));
	}

	@Test void aChainLeftLyingIsForgotten() {
		DianaChains c = new DianaChains();
		long t = 1_000_000;
		c.dug(1, 4, t);
		assertEquals(1, c.open(t + DianaChains.FORGET_MS - 1));
		assertEquals(0, c.open(t + DianaChains.FORGET_MS + 1)); // nobody went on with it
	}

	@Test void aMiddleBurrowWithoutAnOpenerStillOpensAChain() {
		DianaChains c = new DianaChains();
		long t = 1_000_000;
		c.dug(3, 6, t); // one from before SkyGlass counted, or one that was forgotten
		assertEquals(1, c.open(t));
		c.clear();
		assertEquals(0, c.open(t));
	}
}
