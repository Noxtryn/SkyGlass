package dev.skyglass.seal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The keys that bring you to a spot: there in time, standing on it, and never two against each other. */
class BallStepsTest {
	private static final double SLIP = 0.546;

	/** Walks for so many ticks and says how far from the spot you end up. */
	private static double walk(double speed, double fast, double yaw, double tx, double tz, int ticks, int[] pressed) {
		double x = 0, z = 0, vx = 0, vz = 0;
		boolean stands = false;
		for (int i = 0; i < ticks; i++) {
			BallSteps.Body b = new BallSteps.Body(x, z, vx, vz, yaw, speed * 0.98, fast, SLIP);
			int k = BallSteps.keys(b, tx, tz, ticks - i, BallSteps.near(speed * 0.98, stands));
			stands = k == 0;
			assertTrue((k & 3) != 3 && (k & 12) != 12, "two keys against each other: " + k);
			if (k != 0) pressed[0] = i + 1;
			double[] push = b.push(k);
			vx += push[0];
			vz += push[1];
			x += vx;
			z += vz;
			vx *= SLIP;
			vz *= SLIP;
		}
		return Math.hypot(tx - x, tz - z);
	}

	@Test
	void bringThemThereAndStop() {
		for (double speed : new double[] {0.1, 0.2, 0.32, 0.45}) for (double fast : new double[] {1, 1.3}) for (int yaw = -170; yaw <= 180; yaw += 35) {
			int[] last = new int[1];
			double off = walk(speed, fast, yaw, 1.7, -2.4, 40, last);
			// quick feet cannot place a step finer than what one key moves them
			assertTrue(off < BallSteps.near(speed, true) + 0.01, "speed " + speed + " yaw " + yaw + ": " + off);
			assertTrue(last[0] < 26, "speed " + speed + " yaw " + yaw + ": still pressing after " + last[0]);
		}
	}

	@Test
	void nothingWhenTheyStandRight() {
		assertEquals(0, BallSteps.keys(new BallSteps.Body(0, 0, 0, 0, 40, 0.098, 1, SLIP), 0.05, -0.04, 20, 0.08));
		// already on the way there and fast enough: let go and slide in
		assertEquals(0, BallSteps.keys(new BallSteps.Body(0, 0, 0.2, 0, 40, 0.098, 1, SLIP), 0.2 / (1 - SLIP), 0, 20, 0.08));
	}

	/** One press is half a block at Speed 250: who stands in the ring already does not dance to and fro for the last bit. */
	@Test
	void quickFeetDoNotDance() {
		for (double speed : new double[] {0.2, 0.25, 0.4}) for (int a = 0; a < 360; a += 15) {
			BallSteps.Body b = new BallSteps.Body(0, 0, 0, 0, 25, speed * 0.98, 1, SLIP);
			assertEquals(0, BallSteps.keys(b, 0.18 * Math.cos(Math.toRadians(a)), 0.18 * Math.sin(Math.toRadians(a)), 20, BallSteps.near(speed * 0.98, true)), "speed " + speed + " to " + a);
		}
	}

	/** On and off with every small step, the view would pump: sprinting is for a long way, or for one that walking would not make in time. */
	@Test
	void sprintsOnlyWhereItHelps() {
		double pace = 0.196 / (1 - SLIP); // Speed 200
		assertFalse(BallWalk.rush(0.4, 1, pace));
		assertFalse(BallWalk.rush(2, 30, pace));
		assertTrue(BallWalk.rush(2, 4, pace));
		assertTrue(BallWalk.rush(3, 30, pace));
	}

	/** Yaw 0 looks along +z, and left of that is +x. */
	@Test
	void theKeysAreMinecrafts() {
		BallSteps.Body b = new BallSteps.Body(0, 0, 0, 0, 0, 0.098, 1, SLIP);
		assertEquals(BallSteps.FORWARD, BallSteps.keys(b, 0, 5, 40, 0.08));
		assertEquals(BallSteps.BACK, BallSteps.keys(b, 0, -5, 40, 0.08));
		assertEquals(BallSteps.LEFT, BallSteps.keys(b, 5, 0, 40, 0.08));
		assertEquals(BallSteps.RIGHT, BallSteps.keys(b, -5, 0, 40, 0.08));
		assertEquals(BallSteps.FORWARD | BallSteps.LEFT, BallSteps.keys(b, 5, 5, 40, 0.08));
	}
}
