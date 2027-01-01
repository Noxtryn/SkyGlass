package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Rx;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/**
 * When a Glacite Mineshaft's entrance caves in (5.2, phase 12): measured in the owner's logs, "The mineshaft entrance has caved in..."
 * comes 62 seconds after "Sending to Mineshaft..." (116 shafts: 61 to 64 s). Until then the scoreboard counts down - while others can
 * still come in. When you join a shaft someone else opened, it closes a little sooner than this says.
 */
public final class ShaftTimer {
	private ShaftTimer() {
	}

	static final long CAVE_MS = 62_000;
	static final String SENT = "Sending to Mineshaft...", CAVED = "The mineshaft entrance has caved in";
	private static long sentAt;
	/** 15.12.2026: when you came into the mineshaft you are in, how often it got colder since, and when last (wiki: every 150 seconds). */
	private static long enteredAt, colderAt;
	private static int colder;
	static final String COLDER = "BRRR! It's getting colder in here";

	private static void entered(long now) {
		enteredAt = now;
		colderAt = now;
		colder = 0;
	}

	/** You are in a mineshaft: when the "Sending" line was not seen (someone took you along), its time starts now. */
	static void arrived() {
		long now = System.currentTimeMillis();
		if (now - enteredAt > 20_000) entered(now);
	}

	/** How much faster than outside the cold falls in this mineshaft (0, 0.25, 0.5 ...). */
	static double colder() {
		return colder * ColdClock.MORE;
	}

	/** Seconds until it gets colder again. */
	static double untilColder(long now) {
		return Math.max(0, ColdClock.STRETCH - (now - colderAt) / 1000.0);
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			String t = message.getString();
			if (t.contains("colder in here")) {
				if (Rx.noCodes(t).strip().startsWith(COLDER)) {
					colder++;
					colderAt = System.currentTimeMillis();
				}
				return;
			}
			if (!t.contains("ineshaft")) return;
			String plain = Rx.noCodes(t).strip();
			if (plain.equals(SENT)) {
				sentAt = System.currentTimeMillis();
				entered(sentAt);
				if (GlassConfig.get().shaftTitle) dev.skyglass.gui.Titles.arriving(); // nothing but the mineshaft's own title as you come in
			}
			else if (plain.startsWith(CAVED)) sentAt = 0;
		});
	}

	/** "0:42" - how long the entrance stays open, from {@code ms} since you were sent; null when it is closed by now. */
	static String left(long ms) {
		long l = CAVE_MS - ms;
		if (ms < 0 || l <= 0) return null;
		long s = (l + 999) / 1000;
		return s / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", s % 60);
	}

	/** The entrance's time for the scoreboard, null when there is none. */
	public static String left() {
		if (sentAt == 0) return null;
		long ms = System.currentTimeMillis() - sentAt;
		String l = left(ms);
		if (l == null && ms > CAVE_MS + 5000) sentAt = 0;
		return l;
	}
}
