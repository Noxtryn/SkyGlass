package dev.skyglass.events;

/** Visibility policy for the two independent burrow lines. No Minecraft dependencies. */
final class DianaLines {
	private DianaLines() {}

	static final long CLICK_MS = 2500;

	static boolean pending(long targetKey, long clickedKey, long elapsedMs) {
		return targetKey == clickedKey && elapsedMs >= 0 && elapsedMs <= CLICK_MS;
	}

	static boolean beam(boolean closing, boolean mobOpened, boolean pending, double distanceSquared) {
		return !closing && !mobOpened && !pending && distanceSquared > 25;
	}

	static boolean path(boolean mobOpened, boolean pending) {
		return !mobOpened && !pending;
	}

	private static final double ARC_DISTANCE = 40.0;

	static double arcScale(double distanceSquared) {
		return -Math.expm1(-distanceSquared / 1600.0);
	}
}
