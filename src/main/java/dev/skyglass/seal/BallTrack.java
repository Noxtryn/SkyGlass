package dev.skyglass.seal;

import net.minecraft.world.phys.Vec3;

/**
 * One beach ball in the air (27.12.2026): it takes in where the server puts the ball in each of its ticks, notices every bounce, and says where and when it comes down
 * next. What it learns on the way goes to {@link BallMemory}.
 */
final class BallTrack {
	private static final int PAST = 64;

	final BallMemory memory;
	final BallMemory.Touch touch;
	private BallFlight flight, before;
	/** Where your feet were in the last ticks, by the tick. */
	private final Vec3[] mine = new Vec3[PAST];
	private int bounces, bouncedAt = Integer.MIN_VALUE, lateThen;
	private boolean broken;
	/** Whether each place comes with its tick of the server; else one that is late looks like a jump. */
	boolean exact = true;

	BallTrack(BallMemory memory, BallMemory.Touch touch) {
		this.memory = memory;
		this.touch = touch;
		memory.pull = touch.pull; // a new ball starts as slow as the first ones did
		flight = new BallFlight(memory);
	}

	/** Where you stand in this tick. */
	void me(int tick, Vec3 feet) {
		mine[Math.floorMod(tick, PAST)] = feet;
	}

	private Vec3 me(int tick) {
		return mine[Math.floorMod(tick, PAST)];
	}

	BallFlight flight() {
		return flight;
	}

	/** The bounces seen; the game's own number is better where it is known. */
	int bounces() {
		return bounces;
	}

	int bouncedAt() {
		return bouncedAt;
	}

	/**
	 * The server's place of the ball in this tick.
	 *
	 * @param late how many ticks ago the server knew your place that decided what you see now (your ping)
	 * @return whether it has bounced off somebody just now
	 */
	boolean add(int tick, Vec3 p, int late) {
		int n = flight.size();
		if (n > 0) {
			if (tick <= flight.lastTick()) return false;
			Vec3 last = flight.last();
			if (last.distanceToSqr(p) < 1e-8) return false; // no news in this tick (the game's own rounding is none)
			int ticks = tick - flight.lastTick();
			double rise = (p.y - last.y) / ticks, was = flight.rise();
			boolean up = was < -0.08 && rise > 0.04;
			if (up || jumped(tick, p, ticks)) {
				boolean falling = was < -0.02;
				turn(tick, late, falling);
				flight.add(tick, p);
				if (falling && rise > 0.04) return bounced(tick);
				broken = falling;
				return false;
			}
		}
		flight.add(tick, p);
		if (broken && flight.size() == 2) { // it went on falling for a moment after it had turned: the second place decides
			broken = false;
			if (flight.rise() > 0.04) return bounced(tick);
		}
		look();
		return false;
	}

	/** Off what this flight can explain: something was in its way. */
	private boolean jumped(int tick, Vec3 p, int ticks) {
		Vec3 last = flight.last();
		boolean sure = flight.known() && flight.size() >= 6;
		// on its way down it only gets quicker: one that is slower has touched something. Counted a tick short, because a place may come a tick late
		if (exact && !(sure && memory.pull > 0) && flight.rise() < -0.2 && p.y - last.y > flight.rise() * (ticks - 1) + 0.1) return true;
		if (!sure) return p.distanceToSqr(last) > 9 * ticks * ticks;
		Vec3 w = flight.where(tick);
		double room = memory.pull > 0 ? 0.25 : 1.2; // in the very first flight nobody knows yet how it is slowed
		return Math.abs(p.y - w.y) > room + Math.abs(flight.rise()) || Math.hypot(p.x - w.x, p.z - w.z) > 0.35 + flight.side(tick).length();
	}

	private boolean bounced(int tick) {
		bounces++;
		bouncedAt = tick;
		broken = false;
		return true;
	}

	/** One flight ends and the next begins. */
	private void turn(int tick, int late, boolean falling) {
		before = falling && flight.known() ? flight : null;
		lateThen = late;
		if (before != null) {
			memory.learn(before);
			if (bounces == 0) touch.pull = memory.pull;
		}
		flight = new BallFlight(memory);
	}

	/**
	 * As soon as the new flight is clear: when and where the ball turned - where both flights meet - and what that says about how high it bounces and how you push it.
	 * The server may only have told every third place, so none of this is read off a single one.
	 */
	private void look() {
		if (before == null || flight.size() != 7) return;
		BallFlight old = before;
		before = null;
		int hit = old.lastTick();
		double least = Double.MAX_VALUE;
		for (int t = old.lastTick(); t <= flight.firstTick(); t++) {
			double d = Math.abs(old.where(t).y - flight.where(t).y);
			if (d < least) {
				least = d;
				hit = t;
			}
		}
		Vec3 me = me(hit - lateThen), ball = old.where(hit);
		if (me == null || Math.hypot(ball.x - me.x, ball.z - me.z) > 1.6 || Math.abs(ball.y - me.y) > 6) return; // off somebody else
		memory.high = Math.max(memory.high, Math.min(60, old.top() - me.y));
		touch.saw(ball.y - me.y, old.where(hit - 1).y - me.y);
		touch.push.learn(new Vec3(ball.x - me.x, 0, ball.z - me.z), old.side(hit), flight.side(hit));
	}

	/** Where it comes down next to somebody who stands at {@code feet}, or null while that is not known. */
	BallFlight.Landing down(double feet) {
		return flight.down(feet + touch.height());
	}

	/** Until it is known where it comes down: under it, and a little ahead once its way is clear. Null before it was seen. */
	Vec3 under(double now) {
		int n = flight.size();
		return n == 0 ? null : n < 4 ? flight.last() : flight.where(now + 12);
	}

	/** Where to stand so that it goes up again as straight as it can: under it, or a little beside when your own bounces say so. */
	Vec3 spot(BallFlight.Landing l) {
		Vec3 aim = touch.push.aim(flight.side(l.tick()), Vec3.ZERO);
		return new Vec3(l.at().x - aim.x, l.at().y, l.at().z - aim.z);
	}
}
