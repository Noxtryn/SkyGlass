package dev.skyglass.nav;

import java.util.ArrayList;
import java.util.List;

/**
 * Where you are on Guildford's races in the Dungeon Hub (5.6), without Minecraft types so it can be tested. All three races start on
 * the same plate, so standing on it arms every race; as you run, a race whose way you leave is dropped, and the one you follow stays.
 * Progress is the furthest point reached; only a few points ahead are looked at, so a tick costs almost nothing. The start and the way
 * come from where you stand; which race it is, once the action bar names it ({@link #only}).
 */
final class RaceTracker {
	/** Within this many blocks of the start (and 3 up or down) a race is armed. */
	static final double START = 2.5;
	/** A point counts as reached within this many blocks. */
	static final double REACH = 4.0;
	/** How many points ahead a reached point is looked for. */
	static final int AHEAD = 6;
	/** Further than this from the next points: you left the way, the race is dropped. */
	static final double LOST = 24.0;
	/** No point reached for this long: the race is over (given up, or another way). */
	static final long IDLE_MS = 90_000;

	record Route(String name, double[][] pts) {
	}

	private final List<Route> routes;
	private final int[] at;
	private final boolean[] live;
	private long lastProgress;

	RaceTracker(List<Route> routes) {
		this.routes = routes;
		this.at = new int[routes.size()];
		this.live = new boolean[routes.size()];
	}

	/** One step with where you stand now. */
	void update(double x, double y, double z, long now) {
		boolean onStart = false;
		for (int i = 0; i < routes.size(); i++) {
			double[] s = routes.get(i).pts()[0];
			if (Math.abs(y - s[1]) <= 3 && dist2(x, z, s[0], s[2]) <= START * START) {
				onStart = true;
				live[i] = true;
				at[i] = 0;
			}
		}
		if (onStart) {
			lastProgress = now;
			return;
		}
		for (int i = 0; i < routes.size(); i++) {
			if (!live[i]) continue;
			double[][] p = routes.get(i).pts();
			int end = Math.min(p.length - 1, at[i] + AHEAD);
			double near = Double.MAX_VALUE;
			for (int k = at[i]; k <= end; k++) {
				double d = dist3(x, y, z, p[k]);
				near = Math.min(near, d);
				if (k > at[i] && d <= REACH) {
					at[i] = k;
					lastProgress = now;
				}
			}
			if (at[i] >= p.length - 1 || near > LOST) live[i] = false; // finished, or left this way
		}
		if (now - lastProgress > IDLE_MS) java.util.Arrays.fill(live, false);
	}

	/**
	 * The game names the race you run (the action bar during a race: "PRECURSOR RUINS RACE 00:05.443"): every other way is dropped,
	 * also where the ways still run side by side (Giant Mushroom and Crystal Core share their first stretch). A name no route has
	 * changes nothing.
	 */
	void only(String name) {
		int pick = -1;
		for (int i = 0; i < routes.size(); i++) if (routes.get(i).name().equalsIgnoreCase(name)) pick = i;
		if (pick < 0) return;
		for (int i = 0; i < routes.size(); i++) if (i != pick) live[i] = false;
	}

	/** The races still followed, each with the index of the furthest point reached. */
	List<int[]> live() {
		List<int[]> out = new ArrayList<>();
		for (int i = 0; i < routes.size(); i++) if (live[i]) out.add(new int[]{i, at[i]});
		return out;
	}

	List<Route> routes() {
		return routes;
	}

	Route route(int i) {
		return routes.get(i);
	}

	void clear() {
		java.util.Arrays.fill(live, false);
	}

	private static double dist2(double x, double z, double px, double pz) {
		return (x - px) * (x - px) + (z - pz) * (z - pz);
	}

	private static double dist3(double x, double y, double z, double[] p) {
		return Math.sqrt((x - p[0]) * (x - p[0]) + (y - p[1]) * (y - p[1]) + (z - p[2]) * (z - p[2]));
	}
}
