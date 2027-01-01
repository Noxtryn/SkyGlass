package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 31.12.2026: when the gemstone card comes, stays and goes. */
class GemFocusTest {
	private static void ores(GemFocus.Rule r, int n) {
		for (int i = 0; i < n; i++) r.other(5);
	}

	@Test void aFewOresOnTheWayChangeNothing() {
		var r = new GemFocus.Rule();
		assertFalse(r.on());
		r.gem();
		ores(r, 4);
		assertTrue(r.on());
		r.gem(); // the count begins anew
		ores(r, 4);
		assertTrue(r.on());
		ores(r, 1);
		assertFalse(r.on(), "five in a row: you mine ores now");
		r.gem();
		assertTrue(r.on(), "one gemstone brings it back");
	}

	@Test void aLateSackLineDoesNotBringItBack() {
		var r = new GemFocus.Rule();
		r.booked();
		assertTrue(r.on(), "an ability took the vein: no block was seen breaking");
		ores(r, 5);
		r.booked();
		assertFalse(r.on(), "the stones of half a minute ago");
		ores(r, 3);
		r.gem();
		assertTrue(r.on());
	}

	@Test void onlyOresNeverShowIt() {
		var r = new GemFocus.Rule();
		ores(r, 2);
		r.booked();
		assertFalse(r.on());
	}

	@Test void thePaceIsOfTheLastMinute() {
		var p = new GemFocus.Pace();
		long t = 1_000_000_000L;
		for (int i = 0; i < 30; i++) p.add(t + i * 1000);
		assertEquals(30, p.now(t + 30_000));
		assertEquals(0, p.now(t + 120_000));
		p.add(t + 120_000);
		assertEquals(1, p.now(t + 120_000));
		assertEquals(30, p.best());
	}
}
