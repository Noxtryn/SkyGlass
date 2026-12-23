package dev.skyglass.events;

import java.util.ArrayList;
import java.util.List;

/**
 * The burrow chains you have open, counted honestly (23.12.2026: every marked burrow was gone until {@code /sg diana reset}). Before, a
 * chain was only taken out when a last burrow was dug - every chain you left lying stayed in the count for half an hour, also after you
 * had gone to another Hub. Eight of those, and all start burrows were hidden. Now each chain knows how far it is: a burrow moves its own
 * chain on, and one that nobody went on with is forgotten. Pure logic (tested).
 */
final class DianaChains {
	/** A chain without a burrow for this long was left lying: with eight chains open one waits three or four minutes at most. */
	static final long FORGET_MS = 10 * 60_000L;

	private static final class Chain {
		int step;
		final int of;
		long at;

		Chain(int step, int of, long at) {
			this.step = step;
			this.of = of;
			this.at = at;
		}
	}

	private final List<Chain> open = new ArrayList<>();

	/** The game said "({@code step}/{@code of})": a first burrow opens a chain, the last one closes it, one between moves its chain on. */
	void dug(int step, int of, long now) {
		forget(now);
		if (step <= 1 && of > 1) {
			open.add(new Chain(1, of, now));
			return;
		}
		Chain mine = null; // the one waiting for exactly this burrow, the oldest first
		for (Chain c : open) if (c.of == of && c.step == step - 1 && (mine == null || c.at < mine.at)) mine = c;
		if (step >= of) {
			if (mine == null) for (Chain c : open) if (c.of == of && (mine == null || c.step > mine.step)) mine = c; // a line of it was missed
			open.remove(mine);
			return;
		}
		if (mine == null) open.add(new Chain(step, of, now)); // one from before SkyGlass counted, or one that was forgotten
		else {
			mine.step = step;
			mine.at = now;
		}
	}

	/** How many are open. */
	int open(long now) {
		forget(now);
		return open.size();
	}

	void clear() {
		open.clear();
	}

	private void forget(long now) {
		open.removeIf(c -> now - c.at > FORGET_MS || now < c.at);
	}
}
