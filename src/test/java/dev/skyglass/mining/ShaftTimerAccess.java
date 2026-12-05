package dev.skyglass.mining;

/** Lets a test in another package reach {@link ShaftTimer#left(long)}. */
public final class ShaftTimerAccess {
	private ShaftTimerAccess() {
	}

	public static String left(long ms) {
		return ShaftTimer.left(ms);
	}
}
