package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 15.12.2026: the time until -100 by the rules of the wiki ("Cold"). */
class ColdClockTest {
	/** Reads a cold that falls by one every {@code seconds}, from 1 to {@code to}; the time of the last step. */
	private static long fall(ColdClock c, double seconds, double more, int to) {
		long t = 1000;
		for (int i = 1; i <= to; i++) {
			c.read(i, more, t);
			c.read(i, more, t + 300); // read several times in between
			if (i < to) t += Math.round(seconds * 1000);
		}
		return t;
	}

	@Test
	void inTheTunnels() {
		ColdClock c = new ColdClock();
		long t = fall(c, 10, 0, 20); // 100 Cold Resistance: one every ten seconds
		assertEquals(800, c.left(0, -1, t), 0.5);
		assertEquals(795, c.left(0, -1, t + 5000), 0.5, "it runs down between two steps");
		assertEquals(-1, c.left(0, -1, t + 40_000), "it stands still at a campfire");
	}

	@Test
	void aHitDoesNotSpoilIt() {
		ColdClock c = new ColdClock();
		long t = fall(c, 10, 0, 20);
		c.read(23, 0, t + 1500); // Littlefoot: three at once
		assertEquals(770, c.left(0, -1, t + 1500), 0.5);
	}

	@Test
	void aMineshaftGetsColderFaster() {
		// 400 plain seconds: 150 at 1x, 150 at 1.25x (187.5), the last 62.5 at 1.5x
		assertEquals(150 + 150 + 62.5 / 1.5, ColdClock.spend(400, 0, 150), 1e-6);
		assertEquals(100, ColdClock.spend(100, 0, 150), 1e-6);
		assertEquals(80, ColdClock.spend(100, 0.25, -1), 1e-6);
		ColdClock c = new ColdClock();
		long t = fall(c, 8, 0.25, 30); // 10 s each outside, 8 s here
		assertTrue(c.left(0.25, 100, t) < 70 * 8, "sooner than at today's speed");
		assertEquals(ColdClock.spend(700, 0.25, 100), c.left(0.25, 100, t), 0.5);
	}

	@Test
	void warmingUpKeepsTheSpeed() {
		ColdClock c = new ColdClock();
		long t = fall(c, 10, 0, 40);
		c.read(5, 0, t + 1000); // a campfire
		assertEquals(950, c.left(0, -1, t + 1000), 0.5);
		c = new ColdClock();
		c.read(5, 0, t + 2000);
		assertEquals(-1, c.left(0, -1, t + 2000), "nothing measured yet");
	}
}
