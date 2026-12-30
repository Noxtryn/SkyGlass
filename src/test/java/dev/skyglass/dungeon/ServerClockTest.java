package dev.skyglass.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServerClockTest {
	private static final long TICK = 50_000_000;

	/** Runs ticks of the server, each with its ping packet, the world time every 20th. */
	private static long run(ServerClock c, long from, int ticks, long each) {
		for (int i = 1; i <= ticks; i++) {
			c.ping(from + i * each);
			if (i % 20 == 0) c.time(from + i * each + 1000);
		}
		return from + ticks * each;
	}

	@Test
	void withoutPacketsFiftyMillisecondsAreATick() {
		ServerClock c = new ServerClock();
		assertFalse(c.counts());
		assertEquals(80, c.at(180 * TICK) - c.at(100 * TICK), 1e-6);
	}

	@Test
	void theServersTicksCountOnceTheyFitTheWorldTime() {
		ServerClock c = new ServerClock();
		long t = run(c, 0, 60, TICK);
		assertTrue(c.counts());
		double a = c.at(t);
		t = run(c, t, 80, TICK * 3 / 2); // the server lags: 80 of its ticks take 120
		assertEquals(80, c.at(t) - a, 1.01);
	}

	@Test
	void itNeverGoesBackAndNeverJumps() {
		ServerClock c = new ServerClock();
		double last = c.at(0);
		long now = 0;
		for (int i = 1; i <= 400; i++) {
			boolean pings = i < 150 || i > 260; // in between the server sends none: the wall's clock takes over
			long arrival = i * TICK + (i * 7919L % 13) * 1_000_000; // they come a little unevenly
			for (; now < arrival; now += 4_000_000) {
				double v = c.at(now);
				assertTrue(v >= last - 1e-9, "back at tick " + i);
				assertTrue(v - last < 1.7, "a jump at tick " + i + ": " + (v - last));
				last = v;
			}
			if (pings) c.ping(arrival);
			if (i % 20 == 0) c.time(arrival);
		}
	}

	@Test
	void aServerThatStandsStillStopsTheClock() {
		ServerClock c = new ServerClock();
		long t = run(c, 0, 60, TICK);
		double a = c.at(t);
		assertEquals(1, c.at(t + 30 * TICK) - a, 1e-6);
	}

	@Test
	void otherPacketsInBetweenAreNotBelieved() {
		ServerClock c = new ServerClock();
		for (int i = 1; i <= 100; i++) {
			c.ping(i * TICK);
			c.ping(i * TICK + 1000);
			if (i % 20 == 0) c.time(i * TICK + 2000);
		}
		assertFalse(c.counts());
	}
}
