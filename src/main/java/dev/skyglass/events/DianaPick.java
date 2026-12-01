package dev.skyglass.events;

import java.util.Comparator;
import java.util.List;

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

	static int chainLimit(int configured) { return Math.max(1, Math.min(4, configured)); }
	static int markerLimit(int configured) { return Math.max(1, Math.min(5, configured)); }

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
