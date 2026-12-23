package dev.skyglass.events;

import java.util.Locale;

/**
 * What stands at a marked burrow (23.12.2026, asked for: more precise): what it is, which burrow of its chain, how far, how much higher or
 * lower than you - and, when the place is not certain, that it is not: "Burrow?", and how many places an arrow's line leaves open. Pure.
 */
final class DianaLabel {
	private DianaLabel() {
	}

	/** From this difference in height on it is said (a burrow a step up is seen anyway). */
	static final double HEIGHT = 3;

	/** "Close", "Mob", "Treasure", "Start" or "Burrow" (not known yet). */
	static String what(DianaPick.Spot s) {
		return s.closing ? "Close" : s.kind == 2 ? "Mob" : s.kind == 3 ? "Treasure" : s.start ? "Start" : "Burrow";
	}

	/**
	 * @param first whether the way leads here; {@code loaded}: whether the block is in sight of the game at all; {@code up}: how much higher
	 *              than you it lies; {@code warp}: "warp castle [Z]" or null
	 */
	static String text(DianaPick.Spot s, boolean first, boolean loaded, double up, String warp) {
		StringBuilder b = new StringBuilder(48);
		if (first) b.append("Next: ");
		b.append(what(s));
		if (!s.sure || !loaded) b.append('?');
		if (s.of > 0) b.append(' ').append(s.step).append('/').append(s.of);
		b.append("  ").append(far(s.dist));
		if (Math.abs(up) >= HEIGHT) b.append(up > 0 ? " ↑" : " ↓").append(Math.round(Math.abs(up)));
		if (s.more.size() > 0 && !s.sure) b.append("  ·  1 of ").append(s.more.size() + 1).append(" spots");
		if (warp != null) b.append("  ·  ").append(warp);
		return b.toString();
	}

	/** Blocks; close by with a tenth. */
	static String far(double blocks) {
		return blocks < 9.95 ? String.format(Locale.ROOT, "%.1fm", blocks) : Math.round(blocks) + "m";
	}
}
