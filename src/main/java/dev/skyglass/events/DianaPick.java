package dev.skyglass.events;

import java.util.Comparator;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Limit visible targets and prefer existing chains once the configured chain budget is reached. */
final class DianaPick {
	private DianaPick() {}

	static final class Spot {
		double x, y, z;
		/** 0 unknown, 1 plain, 2 mob, 3 treasure. */
		int kind;
		boolean closing, mobOpened, start, sure;
		long key;
		double dist;
	}

	/** A burrow seen within this many blocks of a guess is the guess's burrow: the end of the spade's trail can be a block or two off. */
	static final double SAME_SPOT = 3;
	/** The same for the other blocks on an arrow's line: those are exact blocks. */
	static final double SAME_BLOCK = 1.5;

	/**
	 * Whether a burrow seen by its own particles ({@code seen}: its top centre) is the one a guess stands for (11.12.2026, asked for: a
	 * box stayed at the wrong place, without its kind): near the guess, or on another block of the guess's arrow line - an arrow can
	 * point past the first block on it. The burrow's own box, with its kind, then takes the guess's place.
	 */
	static boolean guessed(Vec3 seen, Vec3 guess, List<Vec3> line) {
		if (seen.distanceToSqr(guess) < SAME_SPOT * SAME_SPOT) return true;
		for (Vec3 c : line) if (seen.distanceToSqr(c) < SAME_BLOCK * SAME_BLOCK) return true;
		return false;
	}

	/** Asked for (1.12.2026): up to eight chains open at once and up to ten places marked - each as the settings say, never more. */
	static final int MAX_CHAINS = 8, MAX_MARKERS = 10;

	static int chainLimit(int configured) { return Math.max(1, Math.min(MAX_CHAINS, configured)); }
	static int markerLimit(int configured) { return Math.max(1, Math.min(MAX_MARKERS, configured)); }

	/**
	 * The same with a kind you leave lying (3.4, asked for: "mehr Treasure, weniger Mobs" or the other way round): {@code prefer} 1 =
	 * treasure - mob burrows are not marked and not led to; 2 = mobs - treasure burrows are not. A burrow you opened already (a mob is
	 * out, it waits to be closed) stays. A chain whose next burrow is left lying does not count as open, so a new start burrow takes
	 * its place. Whether Hypixel lets burrows lie for long is not known.
	 */
	static void select(List<Spot> spots, double mx, double my, double mz, int open, int maxChains, int maxShown, int prefer) {
		if (prefer == 1 || prefer == 2) {
			int unwanted = prefer == 1 ? 2 : 3, before = spots.size();
			spots.removeIf(s -> s.kind == unwanted && !s.closing && !s.mobOpened);
			open = Math.max(0, open - (before - spots.size()));
		}
		select(spots, mx, my, mz, open, maxChains, maxShown);
	}

	/** Keep the nearest eligible targets; never route to a new start when the budget is full. */
	static void select(List<Spot> spots, double mx, double my, double mz, int open, int maxChains, int maxShown) {
		if (open >= chainLimit(maxChains)) spots.removeIf(s -> s.start && !s.closing);
		nearestFirst(spots, mx, my, mz);
		if (spots.size() > markerLimit(maxShown)) spots.subList(markerLimit(maxShown), spots.size()).clear();
	}

	/** Sort without dropping any targets; resolve an exact tie by block key. */
	static void nearestFirst(List<Spot> spots, double mx, double my, double mz) {
		for (Spot s : spots) {
			double dx = s.x - mx, dy = s.y - my, dz = s.z - mz;
			s.dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
		spots.sort(Comparator.comparingDouble((Spot s) -> s.dist).thenComparingLong(s -> s.key));
	}
}
