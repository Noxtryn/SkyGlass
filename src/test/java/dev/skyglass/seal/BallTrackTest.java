package dev.skyglass.seal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The ball's flight and the way under it. How Hypixel's ball flies is not written down anywhere, so they have to hold with very different ones: quick and slow, slowed by
 * the air or not, sent off sideways a little or a lot - and over a line that is slow, stutters, or only tells every third place ({@link BeachSim}).
 */
class BallTrackTest {
	/** What a tick takes from the speed upwards, what it leaves of it, the same sideways, and how fast it leaves a head. */
	private static final double[][] BALLS = {{0.04, 1, 1, 0.75}, {0.0784, 0.98, 0.91, 1.0}, {0.03, 0.99, 0.99, 0.6}, {0.05, 0.98, 0.98, 0.9}, {0.02, 1, 1, 0.5}};
	private static final double[] TURNS = {-0.15, 0.08, 0.2, 0.5}, SPEEDS = {0.1, 0.25, 0.45};
	private static final int GAMES = 60;

	/** The game of this number: every one of them another ball, another line, another player. */
	private static BeachSim game(int i) {
		BeachSim s = new BeachSim(i);
		double[] b = BALLS[i % BALLS.length];
		s.pull = b[0];
		s.drag = b[1];
		s.glide = b[2];
		s.up = b[3];
		s.keep = i % 2 * 0.6;
		s.turn = TURNS[i % TURNS.length];
		s.speed = SPEEDS[i % SPEEDS.length];
		s.line = 1 + i / 2 % 3;
		s.every = i % 7 < 3 ? 3 : 1;
		s.yaw = i * 31 % 360;
		return s;
	}

	@Test
	void everyTreatWithEveryBall() {
		List<String> lost = new ArrayList<>();
		double off = 0;
		for (int i = 0; i < GAMES; i++) {
			BeachSim s = game(i);
			s.jitter = i % 4 * 0.1;
			int n = s.play(BeachText.ENOUGH + 10);
			if (n < BeachText.ENOUGH + 10) lost.add("game " + i + " ended after " + n);
			off += s.sum / Math.max(1, s.bounces);
		}
		assertTrue(lost.isEmpty(), () -> String.join("\n", lost));
		assertTrue(off / GAMES < 0.1, "beside the middle on average: " + off / GAMES);
	}

	/** Every flight is a little shorter than the one before, and the next ball starts slowly again. */
	@Test
	void theBallGetsQuicker() {
		for (int i = 0; i < GAMES; i++) {
			BeachSim s = game(i);
			s.grow = 1;
			s.quick = 1.015;
			s.wind = 0.05;
			for (int ball = 1; ball <= 2; ball++) assertEquals(BeachText.ENOUGH, s.play(BeachText.ENOUGH), "game " + i + ", ball " + ball);
		}
	}

	/** Where the server's ticks cannot be counted, a place counts for the tick it came in. */
	@Test
	void withoutTheServersTicks() {
		for (int i = 0; i < GAMES; i += 4) {
			BeachSim s = game(i);
			s.pings = false;
			assertEquals(BeachText.ENOUGH, s.play(BeachText.ENOUGH), "game " + i);
		}
	}

	@Test
	void saysWhereItComesDown() {
		int told = 0;
		double sum = 0;
		for (int i = 0; i < GAMES; i += 3) {
			BeachSim s = game(i);
			s.every = 1;
			s.play(BeachText.ENOUGH);
			told += s.told;
			sum += s.toldSum;
			assertTrue(s.toldWorst < 0.35, "game " + i + ": half a second before, the place was " + s.toldWorst + " off");
		}
		assertTrue(told > 400 && sum / told < 0.03, told + " places told, " + sum / told + " off on average");
	}

	/** The other side of it: who stands still loses such a ball, so the games above are won by the steps. */
	@Test
	void standingStillIsNotEnough() {
		int lost = 0;
		for (int i = 2; i < GAMES; i += 4) { // the ones that leave a head to the side it was hit at
			BeachSim s = game(i);
			s.walks = false;
			if (s.play(BeachText.ENOUGH) < BeachText.ENOUGH) lost++;
		}
		assertTrue(lost >= 12, lost + " of 15 lost");
	}
}
