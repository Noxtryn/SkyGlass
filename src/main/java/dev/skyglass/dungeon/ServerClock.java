package dev.skyglass.dungeon;

/**
 * The server's own clock, in ticks (26.12.2026, for the timers of the dungeon bosses). Hypixel sends a ping packet in every one of its ticks, so counting them says
 * how far the server really is - also while it lags, which a clock on the wall does not notice. The count is only believed while it fits the world time (20 of
 * them from one time packet to the next, which is 20 ticks); until then, and on servers without them, 50 ms are a tick.
 * <p>
 * It only listens: the game answers these packets as always.
 */
final class ServerClock {
	private static final ServerClock LIVE = new ServerClock();
	private static final double TICK = 50_000_000;

	private long pings, lastPing, before;
	private int fits;
	private boolean counted;
	/** The clock where the way of counting changed last, and what the new way showed there: it goes on without a jump. */
	private double base, from;

	/** A ping packet arrived (network thread). */
	static void pinged() {
		LIVE.ping(System.nanoTime());
	}

	/** The world time arrived (network thread). */
	static void timed() {
		LIVE.time(System.nanoTime());
	}

	/** Now, in ticks since some moment: only the way from one value to another means something. */
	static double now() {
		return LIVE.at(System.nanoTime());
	}

	/** Whether the pings are counted: one of them is one tick of the server. */
	static boolean counted() {
		return LIVE.counts();
	}

	synchronized void ping(long nanos) {
		pings++;
		lastPing = nanos;
	}

	synchronized void time(long nanos) {
		long n = pings - before;
		before = pings;
		fits = n >= 19 && n <= 21 ? fits + 1 : 0;
		boolean good = fits >= 2;
		if (good == counted) return;
		double v = at(nanos);
		counted = good;
		base = v;
		from = raw(nanos);
	}

	synchronized double at(long nanos) {
		return base + raw(nanos) - from;
	}

	synchronized boolean counts() {
		return counted;
	}

	/** Between two packets it runs on, but never past the next tick: a server that stands still stops it. */
	private double raw(long nanos) {
		return counted ? pings + Math.clamp((nanos - lastPing) / TICK, 0, 1) : nanos / TICK;
	}
}
