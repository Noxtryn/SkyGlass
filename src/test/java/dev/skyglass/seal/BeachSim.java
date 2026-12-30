package dev.skyglass.seal;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * A beach ball game to play against, without the game: a server that throws the ball and lets it bounce off a head, and a player on the other end of a slow line.
 * Nobody knows Hypixel's numbers, so the tests play with many different ones.
 */
final class BeachSim {
	/** The ball: what a tick takes from its speed upwards, what it leaves of it, how fast it leaves a head and how much quicker each time. */
	double pull = 0.04, drag = 1, glide = 1, up = 0.75, grow = 1.01;
	/** How much shorter each flight is than the one before: Hypixel's ball gets quicker until it flies through you (187 bounces are the most, says the wiki). */
	double quick = 1;
	/** How the place it is hit at sends it sideways, how much of its speed sideways it keeps, and how far beside the middle it still counts. */
	double turn = 0.2, keep = 0, reach = 0.8, wind;
	/** Ticks on the way from the server to the player, how the server rounds places, and every how many ticks it sends one. */
	int line = 1, every = 1;
	/** How often a tick of the server comes a tick late, and how much of the time the player has no key down. */
	double jitter, lazy;
	/** Whether the server's ticks can be counted (Hypixel's pings); without them a place counts for the tick it came in. */
	boolean pings = true;
	double round = 1 / 32.0;
	/** The player's speed (0.1 is 100%), which way they look, and whether SkyGlass picks their keys. */
	double speed = 0.1, yaw;
	boolean walks = true;
	/** Where the ball's own place is over the feet when it touches the head. */
	double touch = 0.4, guess = 0.8;

	final Random random;
	final BallMemory memory = new BallMemory();
	BallTrack track;
	int bounces, ticks;
	/** How far beside the middle each hit was. */
	double worst, sum;
	/** The place told ten ticks before each bounce, against the real one. */
	double toldWorst, toldSum, tickWorst;
	int told;

	private Vec3 ball, v;
	private double px, pz, vx, vz;
	private final Deque<Vec3> way = new ArrayDeque<>();
	private final Deque<double[]> sent = new ArrayDeque<>();
	private BallFlight.Landing said;
	private boolean resting, stands;
	private Vec3 seen = Vec3.ZERO;
	private double[] before;
	private int tick;

	BeachSim(long seed) {
		random = new Random(seed);
	}

	/** Plays until the ball is on the ground or has bounced {@code most} times. */
	int play(int most) {
		ball = new Vec3(0.15, touch + 0.6, -0.1);
		v = new Vec3((random.nextDouble() - 0.5) * 0.08, up, (random.nextDouble() - 0.5) * 0.08);
		px = pz = vx = vz = 0;
		bounces = 0;
		track = new BallTrack(memory, memory.touch("test", guess));
		track.exact = pings;
		way.clear();
		sent.clear();
		before = null;
		for (ticks = 0; ticks < 40_000 && bounces < most; ticks++) {
			if (server()) break;
			player();
		}
		return bounces;
	}

	private double rounded(double d) {
		return Math.round(d / round) * round;
	}

	/** One tick of the server. True when the ball is down. */
	private boolean server() {
		way.addLast(new Vec3(px, 0, pz));
		while (way.size() > line + 1) way.removeFirst();
		Vec3 me = way.getFirst();
		ball = ball.add(v);
		v = new Vec3(v.x * glide, v.y * drag - pull * Math.pow(quick, 2 * bounces), v.z * glide);
		double ox = ball.x - me.x, oz = ball.z - me.z, off = Math.hypot(ox, oz);
		if (v.y < 0 && ball.y <= touch && off <= reach) {
			bounces++;
			sum += off;
			worst = Math.max(worst, off);
			if (said != null) {
				double miss = Math.hypot(said.at().x - ball.x, said.at().z - ball.z);
				toldWorst = Math.max(toldWorst, miss);
				tickWorst = Math.max(tickWorst, Math.abs(said.tick() - (ticks + line)));
				toldSum += miss;
				told++;
				said = null;
			}
			v = new Vec3(turn * ox + keep * v.x + (random.nextDouble() - 0.5) * 2 * wind, up * Math.pow(grow * quick, bounces), turn * oz + keep * v.z + (random.nextDouble() - 0.5) * 2 * wind);
		} else if (ball.y < -1.2) return true;
		double at = ticks + line + (random.nextDouble() < jitter ? 1 : 0);
		if (!sent.isEmpty()) at = Math.max(at, sent.getLast()[0]);
		if (ticks % every == 0) seen = new Vec3(rounded(ball.x), rounded(ball.y), rounded(ball.z));
		sent.addLast(new double[] {at, ticks + line, seen.x + 1e-13 * (ticks % every), seen.y - 1e-13 * (ticks % every), seen.z}); // the game glides there and ends a hair beside it
		return false;
	}

	private void step(int at, Vec3 here, double[] s) {
		tick = at;
		track.me(at, here);
		track.add(at, new Vec3(s[2], s[3], s[4]), 2 * line);
	}

	/** One tick of the player. */
	private void player() {
		Vec3 here = new Vec3(px, 0, pz);
		double[] last = null;
		while (!sent.isEmpty() && sent.getFirst()[0] <= ticks) {
			last = sent.removeFirst();
			if (pings) step((int) last[1], here, last);
		}
		if (!pings) {
			if (last != null) before = last;
			if (before != null) step(ticks, here, before);
		}
		BallFlight.Landing l = track.down(0);
		if (l != null && (int) l.tick() - tick == 10 && track.flight().size() > 4) said = l;
		int keys = 0;
		if (lazy > 0 && random.nextDouble() < 0.1) resting = random.nextDouble() < lazy;
		Vec3 to = l != null ? track.spot(l) : track.under(tick);
		if (walks && !resting && to == null) { // the ball is not there yet, and somebody who holds a key runs
			keys = BallSteps.FORWARD;
		} else if (walks && !resting) {
			BallSteps.Body b = new BallSteps.Body(px, pz, vx, vz, yaw, speed * 0.98, 1, 0.546);
			double near = BallSteps.near(speed * 0.98, stands);
			keys = l == null ? BallSteps.keys(b, to.x, to.z, 10, Math.max(0.3, near)) : BallSteps.keys(b, to.x, to.z, (int) l.tick() - tick - 2 * line, near);
			stands = keys == 0;
		}
		double[] push = new BallSteps.Body(px, pz, vx, vz, yaw, speed * 0.98, 1, 0.546).push(keys);
		vx += push[0];
		vz += push[1];
		px += vx;
		pz += vz;
		vx *= 0.546;
		vz *= 0.546;
		if (Math.hypot(vx, vz) < 0.003) vx = vz = 0;
	}
}
