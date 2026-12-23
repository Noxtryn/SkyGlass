package dev.skyglass.events;

/**
 * Whether a told-of mob is still there (6.4): its name tag is in sight - it is; the tag reads zero, or it is missing while you stand close
 * enough to see it - it is down; you are too far away, or it may stand there without a tag - nobody can tell. Pure, tested.
 */
final class MobWatch {
	/** So close that a name tag would be there, and how far around the place the mob is looked for. */
	static final double NEAR = 24, AROUND = 32;
	/** How long a tag has to be missing: one that just was in sight, and one that was not since you came (it may still be loading). */
	static final long GONE_MS = 600, NEVER_MS = 1500;

	enum Verdict {
		ALIVE, DOWN, UNKNOWN
	}

	private boolean seen, fresh;
	private long missingSince = -1;

	/** @param hidden it may be there without a name tag (a Sphinx that still asks its riddle): a tag never seen says nothing then */
	Verdict look(boolean found, boolean dead, boolean near, boolean hidden, long now) {
		if (found) {
			seen = fresh = true;
			missingSince = -1;
			return dead ? Verdict.DOWN : Verdict.ALIVE;
		}
		if (!near || hidden && !seen) {
			fresh = false;
			missingSince = -1;
			return Verdict.UNKNOWN;
		}
		if (missingSince < 0) missingSince = now;
		return now - missingSince >= (fresh ? GONE_MS : NEVER_MS) ? Verdict.DOWN : Verdict.UNKNOWN;
	}

	/** Whether its name tag was ever in sight (then its death was seen, not guessed). */
	boolean seen() {
		return seen;
	}

	/** Another world: what was seen there says nothing here. */
	void reset() {
		seen = fresh = false;
		missingSince = -1;
	}
}
