package dev.skyglass.util;

/**
 * One click of the mouse wheel is one step (25.12.2026). A fine wheel reports a click in eight or more small parts, and it rests a little before or behind the click. The
 * game adds the parts up and goes on at every whole one, so the edge lies just where the wheel comes to rest: one click counts not at all, the next one twice. Here a click
 * counts as soon as the wheel is past its middle, and the place where it rests or turns around is the new zero.
 * <p>
 * This only makes whole clicks out of the parts, the game does all the rest. A wheel that knows nothing but whole clicks feels no difference.
 */
public final class WheelClicks {
	/** Past the middle. Exactly half a click is too early: a wheel that stands between two clicks falls back into the old one. */
	static final double PAST = 0.55;
	/** After this long without a part the wheel stands still. */
	static final long REST_MS = 1000;

	private double open;
	private int side;
	private long last;

	/** @return the whole clicks that end with this part: 0 for most parts of a fine wheel, below 0 downwards */
	public int add(double clicks, long now) {
		if (clicks == 0) return 0;
		int to = clicks > 0 ? 1 : -1;
		if (to != side || now - last > REST_MS) open = 0;
		side = to;
		last = now;
		open += clicks;
		int whole = (int) (open + to * (1 - PAST) + to * 1e-6);
		open -= whole;
		return whole;
	}
}
