package dev.skyglass.seal;

/**
 * Which of W, A, S and D bring somebody to a spot and let them stop on it (27.12.2026). Walking in Minecraft slides on after a key is let go, and one press at a time
 * is all a keyboard has, so the next few ticks are played through beforehand: every way to press the keys in them, and the one that ends closest to the spot counts.
 */
final class BallSteps {
	private BallSteps() {
	}

	static final int FORWARD = 1, BACK = 2, LEFT = 4, RIGHT = 8;
	/** Nothing, the four keys and the four pairs. */
	private static final int[] KEYS = {0, FORWARD, BACK, LEFT, RIGHT, FORWARD | LEFT, FORWARD | RIGHT, BACK | LEFT, BACK | RIGHT};
	/** Further ahead than this nothing changes any more: by then you have stopped. */
	private static final int AHEAD = 14;
	/** What a press costs more for every tick it is put off: else the last step would always be the next tick's. */
	private static final double LATER = 0.004;

	/**
	 * Somebody on their feet.
	 *
	 * @param vx the speed they still have, in blocks per tick
	 * @param yaw which way they look, in degrees
	 * @param add what one key adds to the speed in a tick
	 * @param fast how much more it is forwards (sprinting: 1.3)
	 * @param slip what a tick leaves of the speed on this ground
	 */
	record Body(double x, double z, double vx, double vz, double yaw, double add, double fast, double slip) {
		/** The same with the sprint on. */
		Body sprinting() {
			return new Body(x, z, vx, vz, yaw, add, 1.3, slip);
		}

		/** How far a speed of one carries in so many ticks. */
		double slide(int ticks) {
			return slip > 0.9999 ? ticks : (1 - Math.pow(slip, ticks)) / (1 - slip);
		}

		/** What these keys add to the speed in one tick: x, z. */
		double[] push(int keys) {
			int f = ((keys & FORWARD) != 0 ? 1 : 0) - ((keys & BACK) != 0 ? 1 : 0), s = ((keys & LEFT) != 0 ? 1 : 0) - ((keys & RIGHT) != 0 ? 1 : 0);
			if (f == 0 && s == 0) return new double[2];
			// the game lets two keys at once be a touch quicker than one: 1 instead of 0.98
			double a = (f != 0 && s != 0 ? add / 0.98 / Math.sqrt(2) : add) * (f > 0 ? fast : 1), sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw));
			return new double[] {(s * cos - f * sin) * a, (f * cos + s * sin) * a};
		}
	}

	/**
	 * How close is close enough, in blocks: quick feet cannot place a step as finely, at Speed 250 one press is half a block. Who stands already stays for a hand's
	 * breadth more - no trembling on the spot. Always less than half a player: whatever Hypixel takes for a hit, that is one.
	 *
	 * @param add what one key adds to the speed in a tick
	 */
	static double near(double add, boolean stands) {
		return stands ? Math.clamp(0.95 * add, 0.12, 0.28) : Math.clamp(0.5 * add, 0.06, 0.28);
	}

	/** What it costs to end so far beside the spot: hardly anything while that is close enough, or quick feet would dance to and fro for the last bit. */
	private static double miss(double off, double free) {
		return off <= free ? 0.1 * off : off - 0.9 * free;
	}

	/** Asked for some hundred times a tick: Math.hypot is exact to the last digit, and slow. */
	private static double far(double x, double z) {
		return Math.sqrt(x * x + z * z);
	}

	/**
	 * The keys to hold in this tick.
	 *
	 * @param ticks how many are left until they have to be there
	 * @param near close enough, in blocks
	 * @return {@link #FORWARD} and the others together, 0 for none
	 */
	static int keys(Body b, double tx, double tz, int ticks, double near) {
		int n = Math.clamp(ticks, 1, AHEAD);
		double r = b.slide(n), ex = tx - b.x - b.vx * r, ez = tz - b.z - b.vz * r, off = far(ex, ez);
		if (off <= near) return 0;
		double[][] push = new double[KEYS.length][];
		for (int i = 0; i < KEYS.length; i++) push[i] = b.push(KEYS[i]);
		int deep = off > 3 * b.add * b.fast * r ? 1 : Math.min(3, n);
		// what one more tick with a key down has to bring, in blocks, and how far beside the spot is as good as on it: slow feet place their steps finely
		double press = Math.clamp(0.1 * b.add, 0.012, 0.03), free = Math.clamp(0.9 * (b.add - 0.1), 0, 0.12);
		double r1 = n > 1 ? b.slide(n - 1) : 0, r2 = n > 2 ? b.slide(n - 2) : 0, best = miss(off, free);
		int first = 0;
		for (int i = 0; i < KEYS.length; i++) {
			double x1 = ex - push[i][0] * r, z1 = ez - push[i][1] * r, c1 = i == 0 ? 0 : press;
			double e1 = miss(far(x1, z1), free) + c1;
			if (e1 < best - 1e-9) {
				best = e1;
				first = i;
			}
			if (deep < 2) continue;
			for (int j = 0; j < KEYS.length; j++) {
				double x2 = x1 - push[j][0] * r1, z2 = z1 - push[j][1] * r1, c2 = c1 + (j == 0 ? 0 : press + LATER);
				double e2 = miss(far(x2, z2), free) + c2;
				if (e2 < best - 1e-9) {
					best = e2;
					first = i;
				}
				if (deep < 3) continue;
				for (int k = 1; k < KEYS.length; k++) {
					double e3 = miss(far(x2 - push[k][0] * r2, z2 - push[k][1] * r2), free) + c2 + press + 2 * LATER;
					if (e3 < best - 1e-9) {
						best = e3;
						first = i;
					}
				}
			}
		}
		return KEYS[first];
	}
}
