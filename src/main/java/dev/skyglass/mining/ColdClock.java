package dev.skyglass.mining;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * How long until the cold reaches -100 (15.12.2026, asked for: exact). The cold falls by one every 5 s x (1 + Cold Resistance / 100), and in
 * a Glacite Mineshaft a quarter faster after every 150 seconds in it (wiki "Cold"). So the time between two steps is measured - the middle one
 * of the last nine, so a mob's hit does not spoil it -, the mineshaft's share is taken out, and the steps still to come are added up one
 * stretch after the other. Before, the mean of the last half minute was used: late, and far too long in a mineshaft.
 */
final class ColdClock {
	static final double STRETCH = 150, MORE = 0.25;

	/** Seconds per step without the mineshaft's share, the latest ones. */
	private final ArrayDeque<Double> steps = new ArrayDeque<>();
	private int cold;
	private long at;
	/** The middle of the last ones, kept when you warm up: your Cold Resistance stays the same. 0: not known yet. */
	private double perStep;

	/** The cold as read now (0 to 100); {@code more}: how much faster the mineshaft makes it (0, 0.25, 0.5 ...). */
	void read(int now, double more, long ms) {
		if (now == cold) return;
		// the first reading and a warming up say nothing about the speed
		if (now > cold && cold > 0 && at > 0) {
			double s = (ms - at) / 1000.0 / (now - cold) * (1 + more);
			if (s > 0.8 && s < 60) {
				steps.addLast(s);
				if (steps.size() > 9) steps.pollFirst();
				double[] a = steps.stream().mapToDouble(Double::doubleValue).toArray();
				Arrays.sort(a);
				perStep = a[a.length / 2];
			}
		}
		cold = now;
		at = ms;
	}

	/** Another world or out of the cold: the last step's time no longer counts, the speed does. */
	void pause() {
		cold = 0;
		at = 0;
	}

	/**
	 * Seconds until -100, or -1 while it is not known or the cold does not fall; {@code next}: seconds until the mineshaft makes it faster
	 * again (negative: not in one).
	 */
	double left(double more, double next, long ms) {
		if (cold <= 0 || perStep <= 0) return -1;
		double since = (ms - at) / 1000.0;
		if (since > perStep / (1 + more) * 2.5 + 2) return -1; // it stands still: a campfire, or it is thawing
		double need = (100 - cold) * perStep - since * (1 + more); // in seconds at the plain speed
		return Math.max(0, spend(need, more, next));
	}

	/** How long {@code need} plain seconds take when every stretch runs a quarter faster than the one before. */
	static double spend(double need, double more, double next) {
		if (next < 0) return need / (1 + more);
		double t = 0;
		while (need > next * (1 + more)) {
			need -= next * (1 + more);
			t += next;
			more += MORE;
			next = STRETCH;
		}
		return t + need / (1 + more);
	}
}
