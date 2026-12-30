package dev.skyglass.seal;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * What SkyGlass has measured about the beach balls in your own games (kept in config/skyglass/beach.json): how they are pulled down and slowed, at which height
 * they bounce off you, and how the place you hit them at decides where they fly. Nothing of it is written down anywhere, so every flight and every bounce adds to it.
 */
final class BallMemory {
	/** What each tick leaves of the speed, up and down and sideways. */
	double drag = 1, glide = 1;
	/** What each tick takes from the speed upwards, as the last flight had it: the ball gets quicker with every bounce. 0 until one was measured. */
	double pull;
	/** By the ball's body ("armor_stand", "giant_armor_stand" ...): where it bounces, and how. */
	Map<String, Touch> touch = new HashMap<>();
	/** How high over your feet it has been at most. */
	double high;
	/** Your games: the most bounces, and in the year they belong to how many balls and treats. */
	int best, year, balls, treats;

	/** Between which heights over your feet a body's own place is when it bounces off your head, and how you push it. */
	static final class Touch {
		double low, high;
		/** How strongly it is pulled down in the first flight of a game. */
		double pull;
		Push push = new Push();

		double height() {
			return (low + high) / 2;
		}

		/** It was at {@code low} when it bounced, and one tick before still at {@code high}, where it did not yet. */
		void saw(double low, double high) {
			if (!(high > low) || high - low > 4) return;
			double l = Math.max(this.low, low), h = Math.min(this.high, high);
			boolean fits = l < h && this.high - this.low < 3;
			this.low = fits ? l : low;
			this.high = fits ? h : high;
		}
	}

	private static final int STEPS = 31;
	private transient double[] up, side;

	/** After it was read: nothing in it may be missing or make no sense. */
	BallMemory tidy() {
		if (!(drag >= 0.85 && drag <= 1)) drag = 1;
		if (!(glide >= 0.85 && glide <= 1)) glide = 1;
		if (!(pull > 0 && pull < 1)) pull = 0;
		if (!(high > 0 && high < 60)) high = 0;
		if (touch == null) touch = new HashMap<>();
		touch.values().removeIf(t -> t == null || !(t.high > t.low) || !(t.pull >= 0 && t.pull < 1) || t.push == null || !t.push.sound());
		return this;
	}

	/** The body of a kind; one nobody has seen bounce yet is taken to touch your head with its lower edge. */
	Touch touch(String body, double guess) {
		return touch.computeIfAbsent(body, k -> {
			Touch t = new Touch();
			t.low = guess - 1.6;
			t.high = guess + 1.6;
			return t;
		});
	}

	private static double step(int i) {
		return 0.85 + i * 0.005;
	}

	/** A flight is over: how the ball is slowed is what fits all flights so far best. */
	void learn(BallFlight f) {
		if (f.size() < 8) { // too few places to tell how it is slowed
			if (f.known()) pull = f.pull();
			return;
		}
		if (up == null) {
			up = new double[STEPS];
			side = new double[STEPS];
		}
		for (int i = 0; i < STEPS; i++) {
			up[i] = up[i] * 0.9 + f.misfit(step(i));
			side[i] = side[i] * 0.9 + f.sideMisfit(step(i));
		}
		drag = better(up, drag);
		glide = better(side, glide);
		double p = f.ownPull(drag);
		if (p > 0.001 && p < 1) pull = p;
	}

	/** The best step, if it is clearly better than the one so far. */
	private static double better(double[] sum, double now) {
		int best = 0;
		for (int i = 1; i < STEPS; i++) if (sum[i] < sum[best]) best = i;
		int is = (int) Math.round((now - 0.85) / 0.005);
		return sum[best] < 0.7 * sum[is] - 1e-4 ? step(best) : now;
	}

	/**
	 * How a bounce sends the ball sideways: {@code out = turn * off + keep * in}, where {@code off} is how far the ball was beside your middle and {@code in} its speed
	 * before. Both numbers come from your own bounces, and only count while they told the last ones well.
	 */
	static final class Push {
		double oo, oi, ii, ou, iu;
		int seen;
		/** The last errors, as a part of the speed the ball had. */
		double miss = 1;

		boolean sound() {
			return Double.isFinite(oo + oi + ii + ou + iu + miss);
		}

		private double det() {
			return (oo + 0.002) * (ii + 0.002) - oi * oi;
		}

		double turn() {
			return (ou * (ii + 0.002) - iu * oi) / det();
		}

		double keep() {
			return (iu * (oo + 0.002) - ou * oi) / det();
		}

		void learn(Vec3 off, Vec3 in, Vec3 out) {
			if (seen >= 3) {
				double t = turn(), k = keep(), ex = out.x - t * off.x - k * in.x, ez = out.z - t * off.z - k * in.z;
				miss = 0.7 * miss + 0.3 * Math.min(2, Math.hypot(ex, ez) / Math.max(0.02, Math.hypot(out.x, out.z)));
			}
			double old = 0.97;
			oo = oo * old + off.x * off.x + off.z * off.z;
			oi = oi * old + off.x * in.x + off.z * in.z;
			ii = ii * old + in.x * in.x + in.z * in.z;
			ou = ou * old + off.x * out.x + off.z * out.z;
			iu = iu * old + in.x * out.x + in.z * out.z;
			seen++;
		}

		boolean trusted() {
			return seen >= 6 && miss < 0.4 && Math.abs(turn()) > 0.03;
		}

		/** How far beside your middle the ball has to come down so that it leaves with the speed {@code want}; nothing while that is not known. */
		Vec3 aim(Vec3 in, Vec3 want) {
			if (!trusted()) return Vec3.ZERO;
			double t = turn(), k = keep(), x = (want.x - k * in.x) / t, z = (want.z - k * in.z) / t, far = Math.hypot(x, z), most = 0.3;
			return far <= most ? new Vec3(x, 0, z) : new Vec3(x * most / far, 0, z * most / far);
		}
	}
}
