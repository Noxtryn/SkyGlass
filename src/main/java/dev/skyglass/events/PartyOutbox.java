package dev.skyglass.events;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntFunction;

/**
 * The lines SkyGlass has for your party or co-op, one after the other (6.4): a new mob first, then that one is down, then its health,
 * then the answers to commands. Before, a line that met another within the same second was simply lost.
 *
 * <p>Hypixel refuses a line it has just seen ("You cannot say the same message twice!"), and coordinates a few blocks apart count as the
 * same: that line goes again with a short tag behind it (" ~k3wq"), the way SBO does it - SBO and SkyGlass read over it. Pure, tested.
 */
final class PartyOutbox {
	/** What a line is for, the most urgent first. */
	enum Kind {
		SHARE, DOWN, HEALTH, ANSWER
	}

	record Out(Kind kind, int channel, String text, int tries, long at) {
		String tagged(IntFunction<String> tag) {
			return tries == 0 ? text : text + " ~" + tag.apply(2 + 2 * tries);
		}
	}

	static final long GAP_MS = 1000, KEEP_MS = 10_000;
	private static final int TRIES = 3, ANSWERS = 6;

	private final List<Out> waiting = new ArrayList<>();
	private final IntFunction<String> tag;
	private Out last;
	private long sentAt = Long.MIN_VALUE / 2;

	PartyOutbox() {
		this(PartyOutbox::random);
	}

	PartyOutbox(IntFunction<String> tag) {
		this.tag = tag;
	}

	private static final String CHARS = "abcdefghijkmnpqrstuvwxyz23456789";

	private static String random(int length) {
		StringBuilder b = new StringBuilder(length);
		for (int i = 0; i < length; i++) b.append(CHARS.charAt(ThreadLocalRandom.current().nextInt(CHARS.length())));
		return b.toString();
	}

	/** Puts a line in the row. False when it waits there already, or when too many answers do. */
	boolean offer(Kind kind, int channel, String text, long now) {
		if (kind == Kind.HEALTH) waiting.removeIf(o -> o.kind() == Kind.HEALTH); // only the newest is worth telling
		int answers = 0;
		for (Out o : waiting) {
			if (o.channel() == channel && o.text().equals(text)) return false;
			if (o.kind() == Kind.ANSWER) answers++;
		}
		if (kind == Kind.ANSWER && answers >= ANSWERS) return false;
		// the very line that just went out (the same mob on the same block again): Hypixel would refuse it, so it has its tag at once
		boolean again = last != null && last.channel() == channel && last.text().equals(text) && now - sentAt < 30_000;
		waiting.add(new Out(kind, channel, text, again ? 1 : 0, now));
		return true;
	}

	/** The line to write now, or null: one a second, the most urgent first. A line that waited ten seconds is old news and goes. */
	Out next(long now) {
		waiting.removeIf(o -> now - o.at() > KEEP_MS);
		if (waiting.isEmpty() || now - sentAt < GAP_MS) return null;
		Out best = waiting.get(0);
		for (Out o : waiting) if (o.kind().compareTo(best.kind()) < 0) best = o;
		waiting.remove(best);
		last = best;
		sentAt = now;
		return new Out(best.kind(), best.channel(), best.tagged(tag), best.tries(), best.at());
	}

	/** Hypixel refused the last line: it goes again with a (longer) tag. False when it was not ours, or refused too often. */
	boolean refused(long now) {
		if (last == null || now - sentAt > 2500 || last.tries() >= TRIES) return false;
		waiting.add(new Out(last.kind(), last.channel(), last.text(), last.tries() + 1, now));
		return true;
	}

	/** Whether the last line went out just now - Hypixel's answer to it is not the player's business. */
	boolean justSent(long now) {
		return now - sentAt < 3000;
	}

	/** Lines of these kinds are no longer true (the mob is down: no health any more). */
	void drop(Kind kind) {
		waiting.removeIf(o -> o.kind() == kind);
	}

	void clear() {
		waiting.clear();
		last = null;
	}
}
