package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 31.12.2026: the way from one mineshaft to the next. */
class ShaftHuntTest {
	private static final long T = 1_000_000;
	private final ShaftHunt.State s = new ShaftHunt.State();

	@Test void aPortalYouEnter() {
		s.found(T);
		s.found(T + 40); // the line twice
		assertEquals(1, s.found);
		assertEquals(30, s.left(T));
		assertEquals(10, s.left(T + 20_000));
		s.newWorld(T + 25_000); // loading
		assertEquals(0, s.left(T + 25_100));
		s.look(T + 27_000);
		s.began(T + 28_000);
		s.look(T + 90_000);
		assertEquals(0, s.missed);
	}

	@Test void aPortalYouMissCountsOnce() {
		s.found(T);
		s.look(T + 31_000);
		assertEquals(0, s.missed, "the click may have come in the last second");
		s.look(T + 40_000);
		s.look(T + 50_000);
		assertEquals(1, s.missed);
	}

	@Test void anotherLobbyLosesItAndEndsThePause() {
		s.found(T);
		assertEquals(T + 60_000, s.pausedUntil);
		s.newWorld(T + 5_000);
		assertEquals(0, s.pausedUntil);
		s.look(T + 14_000);
		assertEquals(1, s.missed);
	}

	@Test void whatAVisitBrought() {
		s.gain(9e6); // in the tunnels
		s.began(T);
		s.gain(3e6);
		s.gain(-800_000); // a key
		s.ended(true);
		s.gain(5e6);
		assertEquals(2.2e6, s.last, 1);
		s.began(T);
		s.ended(false); // in and straight out
		s.began(T);
		s.gain(4.2e6);
		s.ended(true);
		assertEquals(2, s.visits);
		assertEquals(3.2e6, s.average(), 1);
		assertEquals(4.2e6, s.best, 1);
		assertFalse(s.in);
	}

	/** Sixteen of eight a minute beat twelve of ten: what counts is what was measured. */
	@Test void theFastestStoneIsMeasured() {
		double pity = 0;
		s.search("Ruby", 0, true, pity);
		for (int i = 0; i < 3; i++) s.search("Ruby", 60_000, true, pity += 128);
		assertNull(s.fastest(), "one stone is no comparison");
		for (int i = 0; i < 3; i++) s.search("Onyx", 60_000, true, pity += 120);
		assertEquals("Ruby", s.fastest());
		assertEquals(128, s.perMinute("Ruby", 0), 0.01);
		assertEquals(10, s.minutes("Onyx", 800, 2000));
		assertEquals(-1, s.minutes("Jade", 800, 2000));
		assertEquals(-1, s.minutes("Onyx", 2000, 2000));
	}

	@Test void aResetOrAMissingTabListAddsNothing() {
		s.search("Ruby", 60_000, true, 1900);
		s.search("Ruby", 60_000, true, 0); // the portal came
		s.search("Ruby", 60_000, true, Double.NaN);
		s.search("Ruby", 60_000, true, 500);
		assertEquals(0, s.perMinute("Ruby", 0));
		s.search("Ruby", 60_000, true, 620);
		assertTrue(s.perMinute("Ruby", 0) > 0);
	}

	@Test void theSearchIsTimedAtWorkOnly() {
		s.search("Ruby", 600_000, true, 10);
		s.search("Ruby", 600_000, false, 10);
		s.found(T);
		assertEquals(600_000, s.each());
	}
}
