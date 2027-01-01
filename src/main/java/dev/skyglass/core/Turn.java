package dev.skyglass.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * One title at a time, and the most important one wins (SkyGlass 7, phase 2). Everything that wants to say something - the titles, the short
 * lines over the crosshair, the shows of luck - asks here first. What is more important takes the place at once, and what it cut off before
 * it could be read comes back after it; the rest waits its turn, and is dropped once it is old news.
 * <p>
 * Pure: the time comes from outside, so it can be tested without the game.
 */
public final class Turn {
	/** How much it matters: news (done, ready, a level), something that happens, something the player must act on. */
	public enum Rank {
		NEWS(4_000), EVENT(6_000), ACT(10_000);

		/** How long it may wait for its turn. */
		final long patience;

		Rank(long patience) {
			this.patience = patience;
		}
	}

	/** One title: {@code begin} puts it on the screen, {@code end} takes it away before its time. */
	public static final class Call {
		public final String title;
		public String sub;
		public final int rgb;
		public final Rank rank;
		public final long life;
		final Runnable begin, end;
		/** An item in the place of the symbol, or null. */
		public Object icon;
		/** It answers to this very moment ("attack now"): one of its own rank does not hold it up. */
		public boolean now;
		/** It waits as long as it has to (levels that came together). */
		public boolean patient;
		long asked, from;

		public Call(String title, String sub, int rgb, Rank rank, long life, Runnable begin, Runnable end) {
			this.title = title == null ? "" : title;
			this.sub = sub == null ? "" : sub;
			this.rgb = rgb & 0xFFFFFF;
			this.rank = rank;
			this.life = life;
			this.begin = begin;
			this.end = end;
		}

		public long age(long now) {
			return now - from;
		}
	}

	/** How long a title stands at least before another one of its rank may follow: long enough to be read. */
	static final long READ = 900;
	private static final int MOST = 8;

	private Call cur;
	private final List<Call> waiting = new ArrayList<>();
	private long pausedAt;
	/** (1.1.2027) Until then only what fits is let in: the title of a mineshaft stands alone. */
	private Predicate<Call> only;
	private long onlyUntil;

	/**
	 * From now until {@code until} only these titles. What stands or waits and is not one of them goes; a show of luck (patient news) waits
	 * until it is over, everything else that comes meanwhile is never shown.
	 */
	public void only(Predicate<Call> which, long until, long now) {
		only = which;
		onlyUntil = until;
		drop(c -> !which.test(c) && !keeps(c));
		if (cur != null && !which.test(cur)) {
			cur.end.run();
			waiting.add(0, cur);
			cur = null;
		}
	}

	private static boolean keeps(Call c) {
		return c.patient && c.rank == Rank.NEWS;
	}

	private boolean shut(Call c, long now) {
		if (only == null) return false;
		if (now >= onlyUntil) {
			only = null;
			return false;
		}
		return !only.test(c);
	}

	/** The title that stands, or null. */
	public Call current(long now) {
		step(now);
		return cur;
	}

	/** How many wait. */
	public int waiting() {
		return waiting.size();
	}

	public void ask(Call c, long now) {
		step(now);
		c.asked = now;
		if (shut(c, now)) {
			if (keeps(c)) waiting.add(c);
			return;
		}
		waiting.removeIf(w -> w.title.equals(c.title)); // the newer one says it better
		if (cur != null && cur.title.equals(c.title) && c.rank.compareTo(cur.rank) >= 0) {
			start(c, now); // the same title again: it goes on with what it says now
			return;
		}
		boolean free = cur == null || c.rank.compareTo(cur.rank) > 0 || c.rank == cur.rank && (c.now || cur.age(now) >= READ);
		if (pausedAt == 0 && free) {
			Call cut = cur;
			if (cut != null) {
				cut.end.run();
				if (cut.age(now) < READ && !cut.now) waiting.add(0, cut);
			}
			start(c, now);
		} else {
			waiting.add(c);
		}
		while (waiting.size() > MOST) waiting.remove(least());
	}

	/** The place in the list of the one that matters least and has waited longest. */
	private int least() {
		int at = 0;
		for (int i = 1; i < waiting.size(); i++) if (waiting.get(i).rank.compareTo(waiting.get(at).rank) < 0) at = i;
		return at;
	}

	private void start(Call c, long now) {
		cur = c;
		c.from = now;
		c.begin.run();
	}

	/** Goes on in time: what has stood its time leaves, the next one comes. */
	void step(long now) {
		if (pausedAt != 0) return;
		if (cur != null && cur.age(now) > cur.life) cur = null;
		waiting.removeIf(w -> !w.patient && now - w.asked > w.rank.patience);
		Call next = null;
		for (Call w : waiting) if (!shut(w, now) && (next == null || w.rank.compareTo(next.rank) > 0)) next = w;
		if (next == null) return;
		if (cur != null && (cur.age(now) < READ || next.rank.compareTo(cur.rank) < 0)) return;
		waiting.remove(next);
		if (cur != null) cur.end.run();
		start(next, now);
	}

	/** While something else has the place (a warning that stands as long as its cause): nothing begins and nothing grows old. */
	public void pause(boolean on, long now) {
		if (on == (pausedAt != 0)) return;
		if (on) {
			step(now);
			pausedAt = now;
			return;
		}
		long away = now - pausedAt;
		pausedAt = 0;
		if (cur != null) {
			cur.from = now; // it was covered: it starts once more
			cur.begin.run();
		}
		for (Call w : waiting) w.asked += away;
	}

	/** The small line of a title that stands or waits; false when there is none of that name. */
	public boolean sub(String title, String sub, long now) {
		step(now);
		if (cur != null && cur.title.equals(title)) {
			cur.sub = sub;
			return true;
		}
		for (Call w : waiting) if (w.title.equals(title)) {
			w.sub = sub;
			return true;
		}
		return false;
	}

	/** Takes back what no longer holds. */
	public void drop(Predicate<Call> which) {
		waiting.removeIf(which);
		if (cur != null && which.test(cur)) {
			cur.end.run();
			cur = null;
		}
	}
}
