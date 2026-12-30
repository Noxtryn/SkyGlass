package dev.skyglass.race;

/**
 * A course of your own: from one spot to another on an island (a row of farms, a mining round, a way you run every day). It begins when you leave the
 * start and ends when you come to the finish; both may be the same place. Without Minecraft types, so it can be tested.
 */
final class Course {
	static final double START = 1.6, FINISH = 2.4;
	/** The finish counts only after you were this far away from it: start and finish may be one spot. */
	static final double AWAY = 8;

	final String island;
	final double[] from;
	double[] to;
	private transient boolean on, away, running;

	Course(String island, double x, double y, double z) {
		this.island = island;
		from = new double[] {x, y, z};
	}

	enum Step {
		NONE, BEGIN, END
	}

	private static boolean near(double[] p, double x, double y, double z, double r) {
		return Math.abs(y - p[1]) < 2.5 && (x - p[0]) * (x - p[0]) + (z - p[2]) * (z - p[2]) <= r * r;
	}

	Step step(double x, double y, double z) {
		if (to == null) return Step.NONE;
		if (running) {
			if (!away && !near(to, x, y, z, AWAY)) away = true;
			if (away && near(to, x, y, z, FINISH)) {
				running = false;
				on = near(from, x, y, z, START); // a round: the next one begins as soon as you leave
				return Step.END;
			}
		}
		if (near(from, x, y, z, START)) on = true;
		else if (on) {
			on = false;
			running = true;
			away = !near(to, x, y, z, AWAY);
			return Step.BEGIN;
		}
		return Step.NONE;
	}

	void rest() {
		on = running = away = false;
	}

	String key() {
		return "own:" + island + ':' + Math.round(from[0]) + ',' + Math.round(from[1]) + ',' + Math.round(from[2]) + ':' + Math.round(to[0]) + ',' + Math.round(to[1]) + ',' + Math.round(to[2]);
	}
}
