package dev.skyglass.replay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SessionTest {
	/** Ten minutes: five of grinding from west to east, five of standing about. */
	static Session sample() {
		Session s = new Session();
		long t = 1_000_000;
		for (int i = 0; i <= 300; i++) {
			long now = t + i * 2000L;
			double x = Math.min(i, 150);
			s.step(now, "Dwarven Mines", x, Math.sin(x / 12) * 20);
			if (i <= 150 && i % 5 == 0) s.gain(now + 1, "MITHRIL", "Mithril", 10, 1000 + (x > 100 ? 3000 : 0));
			if (i == 120) s.gain(now + 2, "HEART", "Divan's Alloy", 1, 5_000_000);
		}
		return s;
	}

	@Test
	void whatCameInAndWhereTheMost() {
		Session s = sample();
		assertEquals(600_000, s.length());
		assertEquals("HEART", s.best(5).getFirst().id());
		assertEquals(120, s.spots("Dwarven Mines").getFirst().x(), Session.CELL);
		assertTrue(s.spots("Hub").isEmpty());
		assertEquals(s.total, s.until(600_000), 1);
		assertTrue(s.until(100_000) < 100_000);
	}

	@Test
	void standingAboutIsSeen() {
		boolean[] idle = sample().idle(100);
		assertFalse(idle[20]);
		assertTrue(idle[80]);
	}

	@Test
	void aDropToldTwiceCountsOnce() {
		Session s = new Session();
		s.step(1000, "Hub", 0, 0);
		s.gain(1100, "A", "A", 1, 50);
		s.gain(1110, "A", "A", 1, 50);
		assertEquals(50, s.total);
		s.gain(1500, "A", "A", 1, 50);
		assertEquals(100, s.total);
		s.gain(1700, "A", "A", -2, -100); // pressed into something better
		assertEquals(0, s.total);
		assertTrue(s.best(5).isEmpty());
	}

	@Test
	void aLongDayStaysSmall() {
		Session s = new Session();
		for (int i = 0; i < 40_000; i++) s.step(5000 + i * 2000L, "Hub", i % 50, 0);
		assertTrue(s.steps.size() <= Session.MOST);
		assertTrue(s.length() > 39_000 * 2000);
	}
}
