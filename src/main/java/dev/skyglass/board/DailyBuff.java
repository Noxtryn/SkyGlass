package dev.skyglass.board;

import java.util.HashMap;
import java.util.Map;

/**
 * The buff of the SkyBlock day (1.56.13): Sky Mall (Heart of the Mountain), Lottery (Heart of the Forest), Beekeeper. Hypixel says it
 * in two chat lines - "New day! Your Sky Mall buff changed!" and "New buff: Gain +100 Mining Speed." - which SkyGlass hides
 * (chat/ChatFilter); the buff itself stands on the board instead, where you look while you mine. Kept for one SkyBlock day.
 */
public final class DailyBuff {
	private DailyBuff() {
	}

	/** A SkyBlock day is 20 minutes; a little more, so the row does not blink away before the next one is said. */
	private static final long DAY_MS = 21 * 60_000L;
	private static final Map<String, Object[]> BUFFS = new HashMap<>(); // kind -> {text, when}
	private static String announced = "";
	private static long announcedAt;

	/** A chat line (plain text). */
	public static void onChat(String t) {
		long now = System.currentTimeMillis();
		if (t.startsWith("New day! Your ") && t.endsWith(" buff changed!")) {
			announced = t.substring("New day! Your ".length(), t.length() - " buff changed!".length());
			announcedAt = now;
		} else if (t.startsWith("New buff: ") && now - announcedAt < 3000 && !announced.isEmpty()) {
			BUFFS.put(announced, new Object[] {shorten(t.substring("New buff: ".length())), now});
		}
	}

	/** Today's buff of this kind ("Sky Mall", "Lottery"), short - or null when none was said in the last SkyBlock day. */
	public static String of(String kind) {
		Object[] b = BUFFS.get(kind);
		return b == null || System.currentTimeMillis() - (Long) b[1] > DAY_MS ? null : (String) b[0];
	}

	/** "Gain +100 Mining Speed." -> "+100 Mining Speed"; the stat's sign, which stands behind the number now, goes. */
	private static String shorten(String s) {
		String t = dev.skyglass.util.Glyphs.none(s).strip();
		if (t.endsWith(".") || t.endsWith("!")) t = t.substring(0, t.length() - 1);
		if (t.startsWith("Gain ")) t = t.substring(5);
		return t;
	}
}
