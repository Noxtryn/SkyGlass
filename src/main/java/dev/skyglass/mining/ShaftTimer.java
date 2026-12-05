package dev.skyglass.mining;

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

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			String t = message.getString();
			if (!t.contains("ineshaft")) return;
			String plain = Rx.noCodes(t).strip();
			if (plain.equals(SENT)) sentAt = System.currentTimeMillis();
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
